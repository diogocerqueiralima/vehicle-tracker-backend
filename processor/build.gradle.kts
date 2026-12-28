plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "com.github.diogocerqueiralima"
version = "1.0.0"

subprojects {

    repositories {
        mavenCentral()
    }

}

kotlin {
    jvmToolchain(21)
}

tasks.test {
    useJUnitPlatform()
}