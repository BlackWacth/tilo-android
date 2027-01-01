package vip.sowhat.tilo.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

internal const val TILO_COMPILE_SDK = 37
internal const val TILO_COMPILE_SDK_MINOR = 2
internal const val TILO_MIN_SDK = 26
internal const val TILO_TARGET_SDK = 37
internal const val TILO_BUILD_TOOLS = "37.0.0"

private val java17 = JavaVersion.VERSION_17

/** 应用模块公共约定（AGP 9 新 DSL）。 */
internal fun ApplicationExtension.applyTiloCommon() {
    compileSdk = TILO_COMPILE_SDK
    compileSdkMinor = TILO_COMPILE_SDK_MINOR
    buildToolsVersion = TILO_BUILD_TOOLS
    defaultConfig {
        minSdk = TILO_MIN_SDK
        targetSdk = TILO_TARGET_SDK
    }
    compileOptions {
        sourceCompatibility = java17
        targetCompatibility = java17
    }
}

/** Library 模块公共约定（AGP 9 新 DSL；library 无 targetSdk）。 */
internal fun LibraryExtension.applyTiloCommon() {
    compileSdk = TILO_COMPILE_SDK
    compileSdkMinor = TILO_COMPILE_SDK_MINOR
    buildToolsVersion = TILO_BUILD_TOOLS
    defaultConfig {
        minSdk = TILO_MIN_SDK
    }
    compileOptions {
        sourceCompatibility = java17
        targetCompatibility = java17
    }
}

internal fun Project.configureTiloKotlinJvmTarget() {
    tasks.withType(KotlinCompile::class.java).configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            // Kotlin 2.5.0 产出的 metadata 2.5.0 超出 Hilt 2.61 聚合任务所带 kotlin-metadata-jvm 2.3.21 的可读上限（2.4.0）；
            // 输出 2.4.0 让 Hilt 注解处理可用，编译/运行不受影响（待 Hilt 升级后移除）。
            freeCompilerArgs.add("-Xmetadata-version=2.4.0")
        }
    }
}
