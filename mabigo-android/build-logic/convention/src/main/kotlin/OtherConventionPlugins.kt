import androidx.room.gradle.RoomExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import ph.mabinay.mabigo.buildlogic.JAVA_VERSION
import ph.mabinay.mabigo.buildlogic.configureKotlinCompiler
import ph.mabinay.mabigo.buildlogic.lib
import ph.mabinay.mabigo.buildlogic.libs

/** Hilt via KSP. The Hilt Gradle plugin (bytecode transform) is only needed in app modules. */
class AndroidHiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.withPlugin("com.android.application") {
            pluginManager.apply("com.google.dagger.hilt.android")
        }
        dependencies {
            add("implementation", libs.lib("hilt-android"))
            add("ksp", libs.lib("hilt-compiler"))
        }
    }
}

/** Room with KSP; schemas are exported to <module>/schemas for migration tests. */
class AndroidRoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("androidx.room")
        pluginManager.apply("com.google.devtools.ksp")
        extensions.configure<RoomExtension> {
            schemaDirectory("$projectDir/schemas")
        }
        dependencies {
            add("implementation", libs.lib("androidx-room-runtime"))
            add("implementation", libs.lib("androidx-room-ktx"))
            add("ksp", libs.lib("androidx-room-compiler"))
        }
    }
}

/** Pure Kotlin/JVM module (core:model). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JAVA_VERSION
            targetCompatibility = JAVA_VERSION
        }
        configureKotlinCompiler()
        dependencies {
            add("testImplementation", libs.lib("junit"))
        }
    }
}
