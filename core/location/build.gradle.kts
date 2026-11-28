plugins {
    alias(libs.plugins.mabigo.android.library.compose)
    alias(libs.plugins.mabigo.android.hilt)
}

android {
    namespace = "ph.mabinay.mabigo.core.location"
}

dependencies {
    api(projects.core.model)
    api(libs.play.services.location)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
}
