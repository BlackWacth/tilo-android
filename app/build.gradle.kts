plugins {
    id("tilo.android.app")
    id("tilo.compose")
}

android {
    namespace = "vip.sowhat.tilo.app"

    defaultConfig {
        applicationId = "vip.sowhat.tilo"
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:design"))
    implementation(project(":feature:auth"))
    implementation(project(":feature:flow"))
    implementation(project(":feature:wordcard"))
    implementation(project(":feature:readaloud"))
    implementation(project(":feature:review"))
    implementation(project(":feature:profile"))

    implementation(platform(libs.composeBom))
    implementation(libs.activityCompose)
    implementation(libs.material3)
    implementation(libs.coreKtx)
}
