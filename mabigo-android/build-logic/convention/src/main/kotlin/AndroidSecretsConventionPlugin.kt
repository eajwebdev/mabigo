import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuildConfigField
import com.google.android.libraries.mapsplatform.secrets_gradle_plugin.SecretsPluginExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import java.util.Properties

/**
 * Secrets Gradle Plugin: every key of local.properties (falling back to the committed
 * local.defaults.properties) becomes a BuildConfig String field and a manifest placeholder.
 *
 * The plugin writes an empty value as `String KEY = ;` (invalid Java), so keys whose value is
 * blank are re-declared as `""` here. That keeps the build green while MAPS_API_KEY etc. are unset.
 */
class AndroidSecretsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.google.android.libraries.mapsplatform.secrets-gradle-plugin")

        extensions.configure<SecretsPluginExtension> {
            propertiesFileName = LOCAL
            defaultPropertiesFileName = DEFAULTS
            ignoreList.add("sdk.*")
        }

        val merged = Properties().apply {
            listOf(DEFAULTS, LOCAL).forEach { name ->
                val file = rootProject.file(name)
                if (file.exists()) file.reader().use { load(it) }
            }
        }
        val blankKeys = merged.stringPropertyNames()
            .filter { !it.startsWith("sdk.") && merged.getProperty(it).isNullOrBlank() }

        // Also as defaultConfig placeholders, so unit-test (Robolectric) manifests also resolve the MAPS_API_KEY placeholder.
        extensions.configure<ApplicationExtension> {
            merged.stringPropertyNames().filterNot { it.startsWith("sdk.") }.forEach { key ->
                defaultConfig.manifestPlaceholders[key] = merged.getProperty(key).orEmpty()
            }
        }

        extensions.configure<ApplicationAndroidComponentsExtension> {
            onVariants { variant ->
                blankKeys.forEach { key ->
                    variant.buildConfigFields?.put(key, BuildConfigField("String", "\"\"", null))
                }
            }
        }
    }

    private companion object {
        const val LOCAL = "local.properties"
        const val DEFAULTS = "local.defaults.properties"
    }
}
