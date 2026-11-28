plugins {
    alias(libs.plugins.mabigo.android.library)
    alias(libs.plugins.mabigo.android.hilt)
}

android {
    namespace = "ph.mabinay.mabigo.core.datastore"
}

dependencies {
    api(projects.core.model)
    api(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
}
