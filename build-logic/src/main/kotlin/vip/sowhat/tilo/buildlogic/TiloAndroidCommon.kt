package vip.sowhat.tilo.buildlogic

import com.android.build.gradle.BaseExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

internal const val TILO_COMPILE_SDK = 36
internal const val TILO_MIN_SDK = 26
internal const val TILO_TARGET_SDK = 36
internal const val TILO_BUILD_TOOLS = "36.1.0"

/** 统一 Android 模块约定：SDK 版本、JDK 17 字节码、Kotlin jvmTarget（Compose 由 tilo.compose 模块按需开启）。 */
internal fun Project.configureTiloAndroid() {
    extensions.configure(BaseExtension::class.java) {
        compileSdkVersion(TILO_COMPILE_SDK)
        buildToolsVersion(TILO_BUILD_TOOLS)
        defaultConfig {
            minSdk = TILO_MIN_SDK
            targetSdk = TILO_TARGET_SDK
        }
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
    }
    tasks.withType(KotlinCompile::class.java).configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
}
