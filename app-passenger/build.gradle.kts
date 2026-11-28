plugins {
    alias(libs.plugins.mabigo.android.application.compose)
    alias(libs.plugins.mabigo.android.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.mabigo.android.secrets)
    alias(libs.plugins.baselineprofile)
}

// Firebase (FCM) is optional until app-passenger/google-services.json is added (see README).
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

android {
    namespace = "ph.mabinay.mabigo"

    defaultConfig {
        applicationId = "ph.mabinay.mabigo"
        versionCode = 2
        versionName = "0.7.0"
    }
}

baselineProfile {
    // Generate on demand: ./gradlew :app-passenger:generateBaselineProfile (needs a device/emulator API 28+).
    automaticGenerationDuringBuild = false
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.designsystem)
    implementation(projects.core.network)
    implementation(projects.core.realtime)
    implementation(projects.core.location)
    implementation(projects.core.map)
    implementation(projects.core.database)
    implementation(projects.core.datastore)
    implementation(projects.core.ui)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.coil.compose)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    baselineProfile(projects.baselineprofile)

    // Live E2E test (LivePassengerFlowTest) builds the real data stack
    testImplementation(libs.androidx.room.runtime)
    testImplementation(libs.retrofit.kotlinx.serialization)

    // Robolectric + Compose UI tests + Roborazzi screenshots (JVM, no emulator needed)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
