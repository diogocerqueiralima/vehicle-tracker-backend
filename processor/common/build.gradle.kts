plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "com.github.diogocerqueiralima"
version = "1.0.0"

dependencies {
    api(platform(libs.spring.boot.dependencies))
    api(libs.kafka.streams)
    api(libs.protobuf.kotlin)

    implementation(project((":schema")))

    testImplementation(kotlin("test"))
    testImplementation(libs.kafka.streams.test.utils)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(21)
}

tasks.test {
    useJUnitPlatform()
}
