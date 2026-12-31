package vip.sowhat.tilo.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project

/** Android App 约定插件（AGP 9 内置 Kotlin，不再 apply org.jetbrains.kotlin.android）。 */
class TiloAndroidAppPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            val version = Versioning.read(rootDir)
            extensions.configure(ApplicationExtension::class.java) {
                applyTiloCommon()
                defaultConfig {
                    versionName = version.name
                    versionCode = version.code
                }
            }
            configureTiloKotlinJvmTarget()
        }
    }
}
