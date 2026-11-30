import org.gradle.plugin.compatibility.compatibility

plugins {
    id("org.gradle.kotlin.kotlin-dsl")
    id("buildlogic.gradle-plugin")
}

description = "Gradle plugin running forbiddenapis checks"

val bundled = configurations.dependencyScope("bundled") {
    description = "Projects bundled into the plugin jar"
}

val bundledClasspath = configurations.resolvable("bundledClasspath") {
    extendsFrom(bundled.get())
    isTransitive = false
}

configurations {
    compileOnly { extendsFrom(bundled) }
    testRuntimeOnly { extendsFrom(bundled) }
}

dependencies {
    bundled(project(":forbidden-apis-worker"))
}

tasks {
    jar {
        from(bundledClasspath.map { classpath -> classpath.map(::zipTree) }) {
            exclude("META-INF/MANIFEST.MF")
        }
    }

    // TestKit loads the plugin from the source set output, which does not contain the bundled classes.
    pluginUnderTestMetadata {
        pluginClasspath.from(bundledClasspath)
    }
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
            tags = listOf("forbidden-apis", "forbiddenapis", "static-analysis", "bytecode", "code-quality")
            compatibility {
                features {
                    configurationCache = true
                }
            }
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
