plugins {
    id("tilo.android.library")
}

android {
    namespace = "vip.sowhat.tilo.core.data"
}

dependencies {
    implementation(project(":core:model"))
}
