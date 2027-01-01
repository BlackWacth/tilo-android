plugins {
    id("tilo.pure.kotlin")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(libs.kotlinxSerializationJson)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinTest)
}
