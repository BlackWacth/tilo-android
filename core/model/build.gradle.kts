plugins {
    id("tilo.pure.kotlin")
}

dependencies {
    implementation(libs.kotlinxSerializationJson)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinTest)
}
