package com.mealplanner.app.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.AppUpdateUiState

@Composable
fun UpdateAvailableBanner(
    updateState: AppUpdateUiState,
    onStartUpdate: () -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (updateState is AppUpdateUiState.None ||
        updateState is AppUpdateUiState.Checking ||
        updateState is AppUpdateUiState.UpToDate
    ) return

    val isError = updateState is AppUpdateUiState.Error
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    when (updateState) {
                        is AppUpdateUiState.Available -> {
                            Text(
                                text = "Update auf v${updateState.info.versionName} verfügbar",
                                style = MaterialTheme.typography.titleSmall,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (updateState.info.releaseNotes.isNotBlank()) {
                                Text(
                                    text = updateState.info.releaseNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentColor.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        is AppUpdateUiState.Downloading -> {
                            val percentLabel = updateState.progress?.let { "${(it * 100).toInt()} %" }
                            Text(
                                text = if (percentLabel != null) {
                                    "Lade v${updateState.info.versionName} ($percentLabel)…"
                                } else {
                                    "Lade v${updateState.info.versionName}…"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = contentColor
                            )
                        }

                        is AppUpdateUiState.ReadyToInstall -> {
                            Text(
                                text = "v${updateState.info.versionName} heruntergeladen",
                                style = MaterialTheme.typography.titleSmall,
                                color = contentColor
                            )
                        }

                        is AppUpdateUiState.Error -> {
                            Text(
                                text = "Update fehlgeschlagen",
                                style = MaterialTheme.typography.titleSmall,
                                color = contentColor
                            )
                            Text(
                                text = updateState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        AppUpdateUiState.None,
                        AppUpdateUiState.Checking,
                        AppUpdateUiState.UpToDate -> Unit
                    }
                }

                when (updateState) {
                    is AppUpdateUiState.Available -> {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onStartUpdate,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Aktualisieren", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    is AppUpdateUiState.ReadyToInstall -> {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onStartUpdate,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Installieren", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    is AppUpdateUiState.Error -> {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onStartUpdate,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Erneut", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    is AppUpdateUiState.Downloading,
                    AppUpdateUiState.None,
                    AppUpdateUiState.Checking,
                    AppUpdateUiState.UpToDate -> Unit
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Banner schließen",
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (updateState is AppUpdateUiState.ReadyToInstall && updateState.needsInstallPermission) {
                Button(
                    onClick = onOpenUnknownSourcesSettings,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Einmalig ‚Unbekannte Apps installieren‘ erlauben")
                }
            }

            if (updateState is AppUpdateUiState.Downloading) {
                val progress = updateState.progress
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
