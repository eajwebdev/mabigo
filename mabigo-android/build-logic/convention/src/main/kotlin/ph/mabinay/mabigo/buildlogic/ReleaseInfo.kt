package ph.mabinay.mabigo.buildlogic

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

/**
 * Writes assets/mabigo-release.json into every APK:
 *   {"application_id":"ph.mabinay.mabigo","version_code":4,"version_name":"0.9.1"}
 * The server reads it when an admin uploads the APK (Admin > App Updates), so nobody has to
 * type the version by hand and a wrong app or an old build is refused.
 */
abstract class ReleaseInfoTask : DefaultTask() {
    @get:Input abstract val applicationId: Property<String>
    @get:Input abstract val versionCode: Property<Int>
    @get:Input abstract val versionName: Property<String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun write() {
        val dir = outputDir.get().asFile.apply { deleteRecursively(); mkdirs() }
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
        dir.resolve("mabigo-release.json").writeText(
            """{"application_id":"${esc(applicationId.get())}","version_code":${versionCode.get()},"version_name":"${esc(versionName.get())}"}""",
        )
    }
}

internal fun Project.configureReleaseInfo() {
    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants { variant ->
            val output = variant.outputs.single()
            val task = tasks.register<ReleaseInfoTask>("generate${variant.name.replaceFirstChar(Char::uppercase)}ReleaseInfo") {
                applicationId.set(variant.applicationId)
                versionCode.set(output.versionCode.orElse(1))
                versionName.set(output.versionName.orElse("0"))
            }
            variant.sources.assets?.addGeneratedSourceDirectory(task, ReleaseInfoTask::outputDir)
        }
    }
}
