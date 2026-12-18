package com.mealplanner.app.ui.update

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mealplanner.app.BuildConfig
import com.mealplanner.app.data.update.AppUpdateManager
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.AppUpdateUiState
import com.mealplanner.app.domain.repository.AuthRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

class AppUpdateViewModel(
    private val appUpdateManager: AppUpdateManager,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.None)
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private var downloadJob: Job? = null
    private var checkJob: Job? = null
    private var lastAutoCheckAtMs: Long = 0L
    private var dismissedVersionName: String? = null

    init {
        viewModelScope.launch {
            authRepository.currentUser
                .map { it?.uid }
                .distinctUntilChanged()
                .collect { uid ->
                    if (uid == null) {
                        lastAutoCheckAtMs = 0L
                        dismissedVersionName = null
                        downloadJob?.cancel()
                        checkJob?.cancel()
                        _uiState.value = AppUpdateUiState.None
                    } else {
                        checkForUpdatesOnAppStart(force = true)
                    }
                }
        }
    }

    fun checkForUpdatesOnAppStart(force: Boolean = false) {
        if (authRepository.getCurrentUserSnapshot() == null) return
        if (downloadJob?.isActive == true || checkJob?.isActive == true) return
        if (_uiState.value is AppUpdateUiState.ReadyToInstall) return

        val nowMs = System.currentTimeMillis()
        if (!force && (nowMs - lastAutoCheckAtMs) < AUTO_CHECK_COOLDOWN_MS) return

        checkJob = viewModelScope.launch {
            runCatching {
                appUpdateManager.checkForUpdateOrThrow(BuildConfig.VERSION_NAME)
            }.onSuccess { release ->
                lastAutoCheckAtMs = System.currentTimeMillis()
                if (release != null && release.versionName != dismissedVersionName) {
                    _uiState.value = AppUpdateUiState.Available(release)
                }
            }
        }
    }

    fun checkForUpdatesManually() {
        if (downloadJob?.isActive == true || checkJob?.isActive == true) return
        dismissedVersionName = null
        checkJob = viewModelScope.launch {
            _uiState.value = AppUpdateUiState.Checking
            try {
                val release = appUpdateManager.checkForUpdateOrThrow(BuildConfig.VERSION_NAME)
                lastAutoCheckAtMs = System.currentTimeMillis()
                _uiState.value = if (release != null) {
                    AppUpdateUiState.Available(release)
                } else {
                    AppUpdateUiState.UpToDate
                }
            } catch (e: Exception) {
                _uiState.value = AppUpdateUiState.Error(
                    info = null,
                    message = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Update-Prüfung fehlgeschlagen. Bitte Internetverbindung prüfen."
                )
            }
        }
    }

    fun startUpdate(context: Context) {
        val current = _uiState.value
        when (current) {
            is AppUpdateUiState.ReadyToInstall -> {
                val file = File(current.apkFilePath)
                if (file.exists()) {
                    if (!appUpdateManager.canRequestPackageInstalls(context)) {
                        _uiState.value = current.copy(needsInstallPermission = true)
                        return
                    }
                    _uiState.value = current.copy(needsInstallPermission = false)
                    runCatching { appUpdateManager.launchInstaller(context, file) }
                        .onFailure { err ->
                            _uiState.value = AppUpdateUiState.Error(
                                info = current.info,
                                message = err.localizedMessage ?: "Paketinstaller konnte nicht geöffnet werden."
                            )
                        }
                    return
                }
                startDownload(context, current.info)
            }

            is AppUpdateUiState.Available -> startDownload(context, current.info)
            is AppUpdateUiState.Error -> {
                if (current.info != null) {
                    startDownload(context, current.info)
                } else {
                    checkForUpdatesManually()
                }
            }
            is AppUpdateUiState.Checking,
            AppUpdateUiState.UpToDate,
            is AppUpdateUiState.Downloading,
            AppUpdateUiState.None -> Unit
        }
    }

    private fun startDownload(
        context: Context,
        info: com.mealplanner.app.domain.model.AppReleaseInfo
    ) {
        if (downloadJob?.isActive == true) return
        val appContext = context.applicationContext

        downloadJob = viewModelScope.launch {
            _uiState.value = AppUpdateUiState.Downloading(info = info, progress = null)
            try {
                val apkFile = appUpdateManager.downloadApk(
                    context = appContext,
                    apkUrl = info.apkUrl
                ) { progress ->
                    _uiState.value = AppUpdateUiState.Downloading(info = info, progress = progress)
                }
                val canInstall = appUpdateManager.canRequestPackageInstalls(appContext)
                _uiState.value = AppUpdateUiState.ReadyToInstall(
                    info = info,
                    apkFilePath = apkFile.absolutePath,
                    needsInstallPermission = !canInstall
                )
                if (canInstall) {
                    appUpdateManager.launchInstaller(appContext, apkFile)
                }
            } catch (e: Exception) {
                _uiState.value = AppUpdateUiState.Error(
                    info = info,
                    message = e.localizedMessage ?: "Download fehlgeschlagen. Bitte erneut versuchen."
                )
            }
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        runCatching {
            context.startActivity(AppUpdateManager.openUnknownSourcesSettingsIntent(context))
        }
    }

    fun dismissBanner() {
        val currentVersionName = when (val current = _uiState.value) {
            is AppUpdateUiState.Available -> current.info.versionName
            is AppUpdateUiState.Downloading -> current.info.versionName
            is AppUpdateUiState.ReadyToInstall -> current.info.versionName
            is AppUpdateUiState.Error -> current.info?.versionName
            AppUpdateUiState.None,
            AppUpdateUiState.Checking,
            AppUpdateUiState.UpToDate -> null
        }
        if (currentVersionName != null) {
            dismissedVersionName = currentVersionName
        }
        downloadJob?.cancel()
        _uiState.value = AppUpdateUiState.None
    }

    companion object {
        private const val AUTO_CHECK_COOLDOWN_MS = 15_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AppUpdateViewModel(
                        appUpdateManager = container.appUpdateManager,
                        authRepository = container.authRepository
                    ) as T
                }
            }
    }
}
