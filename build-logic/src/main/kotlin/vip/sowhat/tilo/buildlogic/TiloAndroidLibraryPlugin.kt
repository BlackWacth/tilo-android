package vip.sowhat.tilo.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project

/** Android Library 约定插件（AGP 9 内置 Kotlin）。 */
class TiloAndroidLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            extensions.configure(LibraryExtension::class.java) {
                applyTiloCommon()
            }
            configureTiloKotlinJvmTarget()
        }
    }
}
