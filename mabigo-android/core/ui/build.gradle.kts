plugins {
    alias(libs.plugins.mabigo.android.library.compose)
}

android {
    namespace = "ph.mabinay.mabigo.core.ui"
}

// UI glue shared by both apps: UiText + API error texts, screen header, blocked notice,
// dial/share/url helpers, and the Coil-backed person avatar.
dependencies {
    api(projects.core.model)
    api(projects.core.network)
    api(projects.core.designsystem)
    implementation(libs.coil.compose)
    // BackHandler on the "Update required" screen
    implementation(libs.androidx.activity.compose)
    // Sign in with Google (Credential Manager)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.google.id)
    implementation(libs.coil.network.okhttp)
}
