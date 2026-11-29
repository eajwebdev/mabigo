plugins {
    alias(libs.plugins.mabigo.android.library)
    alias(libs.plugins.mabigo.android.hilt)
    alias(libs.plugins.mabigo.android.room)
}

android {
    namespace = "ph.mabinay.mabigo.core.database"
}

dependencies {
    api(projects.core.model)
    api(projects.core.network)
    implementation(libs.kotlinx.coroutines.android)
}
