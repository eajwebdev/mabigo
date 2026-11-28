plugins {
    alias(libs.plugins.mabigo.android.library)
    alias(libs.plugins.mabigo.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "ph.mabinay.mabigo.core.network"
}

dependencies {
    api(projects.core.model)
    api(projects.core.datastore)
    api(libs.retrofit)
    api(libs.okhttp)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.okhttp.mockwebserver)
}
