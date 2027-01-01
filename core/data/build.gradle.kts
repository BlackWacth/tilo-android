plugins {
    id("tilo.android.library")
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "vip.sowhat.tilo.core.data"
}

dependencies {
    implementation(project(":core:model"))

    implementation(libs.ktorCore)
    implementation(libs.ktorOkhttp)
    implementation(libs.ktorContentNegotiation)
    implementation(libs.ktorSerializationJson)
    implementation(libs.kotlinxSerializationJson)
    implementation(libs.coroutinesAndroid)
    implementation(libs.datastorePreferences)

    implementation(libs.hiltAndroid)
    ksp(libs.hiltCompiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinTest)
    testImplementation(libs.ktorClientMock)
    testImplementation(libs.coroutinesTest)
}
