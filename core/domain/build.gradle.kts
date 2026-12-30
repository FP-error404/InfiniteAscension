plugins {
    id("org.jetbrains.kotlin.jvm")
    id("java-library")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":core:common"))
    testImplementation("junit:junit:4.13.2")
}
