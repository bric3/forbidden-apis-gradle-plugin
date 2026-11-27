plugins {
    id("org.gradle.kotlin.kotlin-dsl")
    id("buildlogic.gradle-plugin")
}

description = "Gradle plugin exposing the upstream forbidden-apis plugin API, running on the forbidden-apis plugin"

dependencies {
    implementation(project(":forbidden-apis-plugin"))
    implementation(project(":forbidden-apis-worker"))
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
    }
}

gradlePlugin {
    plugins {
        register("forbiddenApisCompat") {
            id = "io.github.bric3.gradle.forbidden-apis-compat"
            implementationClass = "de.thetaphi.forbiddenapis.gradle.ForbiddenApisPlugin"
            displayName = "forbidden-apis (upstream compatible)"
            description = "The upstream forbidden-apis plugin API, running on the io.github.bric3.gradle.forbidden-apis plugin."
        }
    }
}
