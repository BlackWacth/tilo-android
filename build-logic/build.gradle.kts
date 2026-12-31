plugins {
    `kotlin-dsl`
}

group = "vip.sowhat.tilo.buildlogic"

dependencies {
    compileOnly(libs.androidGradlePlugin)
    compileOnly(libs.kotlinGradlePlugin)
    compileOnly(libs.kotlinComposePlugin)
}

gradlePlugin {
    plugins {
        register("androidApp") {
            id = "tilo.android.app"
            implementationClass = "vip.sowhat.tilo.buildlogic.TiloAndroidAppPlugin"
        }
        register("androidLibrary") {
            id = "tilo.android.library"
            implementationClass = "vip.sowhat.tilo.buildlogic.TiloAndroidLibraryPlugin"
        }
        register("pureKotlin") {
            id = "tilo.pure.kotlin"
            implementationClass = "vip.sowhat.tilo.buildlogic.TiloPureKotlinPlugin"
        }
        register("compose") {
            id = "tilo.compose"
            implementationClass = "vip.sowhat.tilo.buildlogic.TiloComposePlugin"
        }
    }
}
