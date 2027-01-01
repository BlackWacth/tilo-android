plugins {
    id("tilo.android.library")
    id("tilo.compose")
}

android {
    namespace = "vip.sowhat.tilo.feature.review"
}

dependencies {
    implementation(project(":core:design"))
    implementation(platform(libs.composeBom))
    implementation(libs.material3)
}
