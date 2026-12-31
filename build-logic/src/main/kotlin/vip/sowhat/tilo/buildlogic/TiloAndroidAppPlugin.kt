package vip.sowhat.tilo.buildlogic

import com.android.build.gradle.BaseExtension
import org.gradle.api.Plugin
import org.gradle.api.Project

class TiloAndroidAppPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("org.jetbrains.kotlin.android")
            configureTiloAndroid()

            val version = Versioning.read(rootDir)
            extensions.configure(BaseExtension::class.java) {
                defaultConfig {
                    versionName = version.name
                    versionCode = version.code
                }
            }
        }
    }
}
