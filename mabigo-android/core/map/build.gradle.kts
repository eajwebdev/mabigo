plugins {
    alias(libs.plugins.mabigo.android.library.compose)
    alias(libs.plugins.mabigo.android.hilt)
}

android {
    namespace = "ph.mabinay.mabigo.core.map"
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.designsystem)
    implementation(projects.core.location)

    api(libs.maps.compose)
    api(libs.play.services.maps)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    // Debug diagnostics screen (Map preview)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
}
