import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import ph.mabinay.mabigo.buildlogic.JAVA_VERSION
import ph.mabinay.mabigo.buildlogic.configureKotlinCompiler
import ph.mabinay.mabigo.buildlogic.configureMabiGoLint
import ph.mabinay.mabigo.buildlogic.configureUnitTests
import ph.mabinay.mabigo.buildlogic.intVersion
import ph.mabinay.mabigo.buildlogic.lib
import ph.mabinay.mabigo.buildlogic.libs

/** Shared Android library setup for the core/ modules. */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")

        extensions.configure<LibraryExtension> {
            compileSdk {
                version = release(libs.intVersion("compileSdk")) {
                    minorApiLevel = libs.intVersion("compileSdkMinor")
                }
            }
            defaultConfig {
                minSdk = libs.intVersion("minSdk")
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                consumerProguardFiles("consumer-rules.pro")
            }
            compileOptions {
                sourceCompatibility = JAVA_VERSION
                targetCompatibility = JAVA_VERSION
                isCoreLibraryDesugaringEnabled = true
            }
            testOptions {
                targetSdk = libs.intVersion("targetSdk")
                unitTests.isReturnDefaultValues = true
                unitTests.isIncludeAndroidResources = true
            }
            lint {
                targetSdk = libs.intVersion("targetSdk")
                configureMabiGoLint()
            }
        }
        configureKotlinCompiler()
        configureUnitTests()

        dependencies {
            add("coreLibraryDesugaring", libs.lib("desugar-jdk-libs"))
            add("testImplementation", libs.lib("junit"))
            add("testImplementation", libs.lib("kotlinx-coroutines-test"))
        }
    }
}
