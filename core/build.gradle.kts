import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Android ships org.json in the platform, so core compiles against it but does not
    // bundle it; JVM tests get a real copy.
    compileOnly(libs.json)
    testImplementation(libs.json)
    testImplementation(libs.junit)
}
