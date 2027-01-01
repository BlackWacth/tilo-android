plugins {
    id("tilo.android.library")
    id("tilo.compose")
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "vip.sowhat.tilo.feature.auth"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:design"))

    implementation(platform(libs.composeBom))
    implementation(libs.material3)
    implementation(libs.materialIconsCore)
    implementation(libs.lifecycleRuntimeCompose)
    implementation(libs.lifecycleViewModelCompose)
    implementation(libs.hiltNavigationCompose)
    implementation(libs.hiltAndroid)
    ksp(libs.hiltCompiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinTest)
    testImplementation(libs.coroutinesTest)
}
