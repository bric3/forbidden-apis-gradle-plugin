plugins {
    id("org.gradle.kotlin.kotlin-dsl")
    id("buildlogic.gradle-plugin")
}

description = "Gradle plugin running forbiddenapis checks"

dependencies {
    implementation(project(":forbidden-apis-worker"))
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
    }
}

gradlePlugin {
    plugins {
        register("forbiddenApis") {
            id = "io.github.bric3.gradle.forbidden-apis"
            implementationClass = "io.github.bric3.gradle.forbiddenapis.ForbiddenApisPlugin"
            displayName = "forbidden-apis"
            description = "Checks bytecode for invocations of forbidden API signatures, using forbiddenapis."
        }
    }
}

tasks.processResources {
    val forbiddenApisVersion = libs.versions.forbiddenapis
    inputs.property("forbiddenApisVersion", forbiddenApisVersion)
    filesMatching("**/forbidden-apis-plugin.properties") {
        expand(mapOf("forbiddenApisVersion" to forbiddenApisVersion.get()))
    }
}
