// Shared setup of the Gradle plugin modules; they apply `org.gradle.kotlin.kotlin-dsl` themselves.
plugins {
    `java-gradle-plugin`
    `jvm-test-suite`
    id("com.gradle.plugin-publish")
    id("buildlogic.license")
    id("buildlogic.functional-test")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val junitVersion = libs.findVersion("junit").get().requiredVersion
val assertj = libs.findLibrary("assertj-core").get()

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

tasks.validatePlugins {
    enableStricterValidation = true
    failOnWarning = true
}

testing {
    suites {
        named<JvmTestSuite>("test") {
            useJUnitJupiter(junitVersion)
            dependencies {
                implementation(assertj)
            }
        }
    }
}

gradlePlugin {
    website = "https://github.com/bric3/forbidden-apis-gradle-plugin"
    vcsUrl = "https://github.com/bric3/forbidden-apis-gradle-plugin.git"
}
