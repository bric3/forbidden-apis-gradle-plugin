import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("org.gradle.kotlin.embedded-kotlin")
    id("buildlogic.license")
}

description = "Worker API action running the forbiddenapis checker"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

// The work action runs in the daemon or in a worker process on the configured launcher, down to Java 8.
// The release of `compileJava` also sets the JVM version attribute of the published variants; tests stay on 17.
tasks.compileJava {
    options.release = 8
}
tasks.compileKotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_1_8
        // Restricts JDK API usage to Java 8.
        freeCompilerArgs.add("-Xjdk-release=1.8")
    }
}

kotlin {
    compilerOptions {
        // Gradle 9.0 ships Kotlin 2.2, the oldest standard library this code runs with.
        apiVersion = KotlinVersion.KOTLIN_2_2
        languageVersion = KotlinVersion.KOTLIN_2_2
        allWarningsAsErrors = true
    }
}

dependencies {
    compileOnly(gradleApi())
    compileOnly(libs.forbiddenapis)
}

testing {
    suites {
        named<JvmTestSuite>("test") {
            useJUnitJupiter(libs.versions.junit)
            dependencies {
                implementation(libs.assertj.core)
            }
        }
    }
}
