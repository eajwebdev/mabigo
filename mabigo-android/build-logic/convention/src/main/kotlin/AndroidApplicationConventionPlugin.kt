import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import ph.mabinay.mabigo.buildlogic.JAVA_VERSION
import ph.mabinay.mabigo.buildlogic.configureKotlinCompiler
import ph.mabinay.mabigo.buildlogic.configureMabiGoLint
import ph.mabinay.mabigo.buildlogic.configureReleaseInfo
import ph.mabinay.mabigo.buildlogic.configureUnitTests
import ph.mabinay.mabigo.buildlogic.intVersion
import ph.mabinay.mabigo.buildlogic.lib
import ph.mabinay.mabigo.buildlogic.libs
import java.util.Properties

/**
 * MabiGo Android application: minSdk 23, current Play targetSdk, Java 17,
 * R8 + resource shrinking for release, core library desugaring (java.time on API 23).
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")

        extensions.configure<ApplicationExtension> {
            compileSdk {
                version = release(libs.intVersion("compileSdk")) {
                    minorApiLevel = libs.intVersion("compileSdkMinor")
                }
            }
            defaultConfig {
                minSdk = libs.intVersion("minSdk")
                targetSdk = libs.intVersion("targetSdk")
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JAVA_VERSION
                targetCompatibility = JAVA_VERSION
                isCoreLibraryDesugaringEnabled = true
            }
            buildFeatures {
                buildConfig = true
            }
            val keystore = Properties().apply {
                val file = rootProject.file("keystore.properties")
                if (file.exists()) file.inputStream().use { load(it) }
            }
            if (keystore.isNotEmpty()) {
                fun required(key: String): String = keystore.getProperty(key)?.takeIf { it.isNotBlank() }
                    ?: error("keystore.properties: $key is missing")
                signingConfigs.create("release") {
                    storeFile = rootProject.file(required("storeFile"))
                    storePassword = required("storePassword")
                    keyAlias = required("keyAlias")
                    keyPassword = required("keyPassword")
                }
            }
            buildTypes {
                getByName("release") {
                    isMinifyEnabled = true
                    isShrinkResources = true
                    // Real phones only (MapLibre has native code; x86 is for emulators).
                    ndk { abiFilters += setOf("arm64-v8a", "armeabi-v7a") }
                    proguardFiles(
                        getDefaultProguardFile("proguard-android-optimize.txt"),
                        "proguard-rules.pro",
                    )
                    // Real releases need keystore.properties (git-ignored, see README section 4).
                    // Without it the debug key only lets `assembleRelease` run locally, and the
                    // server refuses to publish that APK (`php artisan mabigo:publish-apk`).
                    signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
                }
            }
            // Play App Bundle (prompt 10, APK size): one download per ABI and screen density.
            // Language splits stay OFF so the Binisaya (values-ceb) strings are always installed,
            // even on phones whose system language is English or Filipino.
            bundle {
                abi { enableSplit = true }
                density { enableSplit = true }
                language { enableSplit = false }
            }
            packaging {
                // Compressed native code: much smaller download on mobile data.
                jniLibs.useLegacyPackaging = true
                resources {
                    excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/versions/9/OSGI-INF/MANIFEST.MF")
                }
            }
            testOptions {
                unitTests.isReturnDefaultValues = true
                unitTests.isIncludeAndroidResources = true
            }
            lint {
                configureMabiGoLint()
                // Lint the core modules too when linting an app.
                checkDependencies = true
            }
        }
        configureKotlinCompiler()
        configureUnitTests()
        // assets/mabigo-release.json: read by the server on upload (Admin > App Updates).
        configureReleaseInfo()

        dependencies {
            add("coreLibraryDesugaring", libs.lib("desugar-jdk-libs"))
            add("testImplementation", libs.lib("junit"))
        }
    }
}
