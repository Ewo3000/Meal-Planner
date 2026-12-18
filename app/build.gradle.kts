import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.google.services)
  alias(libs.plugins.kotlin.serialization)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
  if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { load(it) }
  }
}

val releaseStoreFilePath = keystoreProperties.getProperty("storeFile").orEmpty().trim()
val releaseStorePassword = keystoreProperties.getProperty("storePassword").orEmpty().trim()
val releaseKeyAlias = keystoreProperties.getProperty("keyAlias").orEmpty().trim()
val releaseKeyPassword = keystoreProperties.getProperty("keyPassword").orEmpty().trim()
val hasValidReleaseKeystore =
  releaseStoreFilePath.isNotEmpty() &&
    file(releaseStoreFilePath).exists() &&
    releaseStorePassword.isNotEmpty() &&
    releaseStorePassword != "DEIN_PASSWORT" &&
    releaseKeyAlias.isNotEmpty() &&
    releaseKeyPassword.isNotEmpty() &&
    releaseKeyPassword != "DEIN_PASSWORT"

val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties().apply {
  if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { load(it) }
  }
}
val geminiApiKey = localProperties.getProperty("GEMINI_API_KEY")
  .orEmpty()
  .trim()
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")
val pollinationsApiKey = localProperties.getProperty("POLLINATIONS_API_KEY")
  .orEmpty()
  .trim()
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")

android {
  namespace = "com.mealplanner.app"
  compileSdk = 37
  defaultConfig {
    applicationId = "com.mealplanner.app"
    minSdk = 26
    targetSdk = 37
    versionCode = 31
    versionName = "1.16.0"
    buildConfigField("String", "GEMINI_API_KEY", "\"$geminiApiKey\"")
    buildConfigField("String", "POLLINATIONS_API_KEY", "\"$pollinationsApiKey\"")
  }

  signingConfigs {
    create("release") {
      if (releaseStoreFilePath.isNotEmpty()) {
        storeFile = file(releaseStoreFilePath)
      }
      storePassword = releaseStorePassword
      keyAlias = releaseKeyAlias
      keyPassword = releaseKeyPassword
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (hasValidReleaseKeystore) {
        signingConfig = signingConfigs.getByName("release")
      } else {
        logger.lifecycle(
          "MealPlanner: keystore.properties enthält noch den Platzhalter 'DEIN_PASSWORT' – Release-APK wird mit R8/ProGuard unsigniert gebaut. Trage das echte Passwort in keystore.properties ein, um signiert zu bauen."
        )
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose & Material 3 Expressive
  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.palette.ktx)
  implementation(libs.haze)

  // Firebase & Credential Manager Google Sign-In
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.auth)
  implementation(libs.firebase.firestore)
  implementation(libs.kotlinx.coroutines.play.services)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services.auth)
  implementation(libs.googleid)

  // Local Persistence & Serialization (Offline Widget Cache)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.kotlinx.serialization.json)

  // Jetpack Glance Homescreen Widget & WorkManager
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)
  implementation(libs.androidx.work.runtime.ktx)

  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)

  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Local unit tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}
