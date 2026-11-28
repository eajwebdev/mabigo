plugins {
    alias(libs.plugins.mabigo.android.library.compose)
}

android {
    namespace = "ph.mabinay.mabigo.core.designsystem"
}

dependencies {
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui.tooling.preview)
    // Theme.MabiGo.Starting (system splash) lives in this module's themes.xml.
    api(libs.androidx.core.splashscreen)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.compose.animation)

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
