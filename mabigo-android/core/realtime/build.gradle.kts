plugins {
    alias(libs.plugins.mabigo.android.library.compose)
    alias(libs.plugins.mabigo.android.hilt)
}

android {
    namespace = "ph.mabinay.mabigo.core.realtime"
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.network)
    implementation(projects.core.datastore)
    implementation(projects.core.designsystem)

    implementation(libs.pusher.java.client)
    implementation(libs.kotlinx.coroutines.android)

    // Debug diagnostics screen (Realtime test)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(libs.turbine)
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
