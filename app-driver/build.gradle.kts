plugins {
    alias(libs.plugins.mabigo.android.application.compose)
    alias(libs.plugins.mabigo.android.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.mabigo.android.secrets)
    alias(libs.plugins.baselineprofile)
}

// Firebase (FCM) is optional until app-driver/google-services.json is added (see README).
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

android {
    namespace = "ph.mabinay.mabigo.driver"

    defaultConfig {
        applicationId = "ph.mabinay.mabigo.driver"
        versionCode = 2
        versionName = "0.8.0"
    }
}

baselineProfile {
    // Generate on a real phone: ./gradlew :app-driver:generateBaselineProfile (API 28+ device).
    // Until then src/main/baseline-prof.txt (hand-written) is compiled into the release build.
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
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.play.services.auth.api.phone)
    implementation(libs.androidx.exifinterface)
    implementation(libs.retrofit)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.retrofit.kotlinx.serialization)
    testImplementation(libs.turbine)

    // Robolectric + Compose UI tests + Roborazzi screenshots (JVM, no emulator needed)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    baselineProfile(projects.baselineprofileDriver)
}
