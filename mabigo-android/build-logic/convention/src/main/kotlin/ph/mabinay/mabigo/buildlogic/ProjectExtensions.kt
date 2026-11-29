package ph.mabinay.mabigo.buildlogic

import com.android.build.api.dsl.Lint
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions

val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

fun VersionCatalog.lib(alias: String) = findLibrary(alias).orElseThrow {
    IllegalStateException("Library '$alias' missing from gradle/libs.versions.toml")
}

fun VersionCatalog.intVersion(alias: String): Int = findVersion(alias).get().requiredVersion.toInt()

/** Java 17 bytecode everywhere (the build itself runs on Android Studio's JBR 21). */
val JAVA_VERSION = JavaVersion.VERSION_17

internal fun Project.configureKotlinCompiler() {
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        val options = compilerOptions
        if (options is KotlinJvmCompilerOptions) {
            options.jvmTarget.set(JvmTarget.JVM_17)
        }
    }
}

/**
 * JVM unit tests (incl. Robolectric): Roborazzi screenshots are recorded to build/outputs/roborazzi,
 * opt-in integration tests read MABIGO_* environment variables.
 */
internal fun Project.configureUnitTests() {
    tasks.withType<Test>().configureEach {
        systemProperty("roborazzi.test.record", "true")
        maxHeapSize = "2g"
    }
}

/** Lint rules shared by every Android module. Android 6 (API 23) support is a hard rule. */
internal fun Lint.configureMabiGoLint() {
    error += "NewApi"
    error += "MissingPermission"
    abortOnError = true
    checkReleaseBuilds = true
    // Version-catalog freshness is checked manually at each phase; not a code problem.
    disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable", "OldTargetApi")
    // values-ceb translates the main screens only (draft for LGU review); the rest falls back to
    // English on purpose, so a missing Binisaya string is a warning, not a build error.
    warning += "MissingTranslation"
    // Every user-visible string must be in strings.xml (prompt 10).
    error += "HardcodedText"
}
