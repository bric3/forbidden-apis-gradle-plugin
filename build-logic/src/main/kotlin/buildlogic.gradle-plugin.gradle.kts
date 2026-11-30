import buildlogic.FunctionalTestProperties
import org.gradle.util.GradleVersion

// Shared setup of the Gradle plugin modules; they apply `org.gradle.kotlin.kotlin-dsl` themselves.
plugins {
    `java-gradle-plugin`
    `jvm-test-suite`
    id("com.gradle.plugin-publish")
    id("buildlogic.license")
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

// Functional tests resolve forbiddenapis from a local flatDir repository, so they run offline. Besides the
// default version, it holds an older release, before the 3.9 severity API, to test version overrides.
val forbiddenApisOverrideVersion = "3.8"
val forbiddenApisTestRepositoryFiles = listOf(libs.findVersion("forbiddenapis").get().requiredVersion, forbiddenApisOverrideVersion)
    .map { version ->
        val suffix = version.replace('.', '_')
        val scope = configurations.dependencyScope("forbiddenApisTestRepository$suffix") {
            dependencies.add(project.dependencies.create("de.thetaphi:forbiddenapis:$version"))
        }
        configurations.resolvable("forbiddenApisTestRepositoryFiles$suffix") {
            extendsFrom(scope.get())
            isTransitive = false
        }
    }
val syncForbiddenApisTestRepository = tasks.register<Sync>("syncForbiddenApisTestRepository") {
    from(forbiddenApisTestRepositoryFiles)
    into(layout.buildDirectory.dir("forbiddenapis-test-repository"))
}

testing {
    suites {
        named<JvmTestSuite>("test") {
            useJUnitJupiter(junitVersion)
            dependencies {
                implementation(assertj)
            }
        }
        register<JvmTestSuite>("functionalTest") {
            useJUnitJupiter(junitVersion)
            dependencies {
                implementation(gradleTestKit())
                implementation(assertj)
                implementation("org.jetbrains.kotlin:kotlin-stdlib:$embeddedKotlinVersion")
            }
            targets.configureEach {
                testTask.configure {
                    shouldRunAfter(tasks.test)
                    jvmArgumentProviders.add(objects.newInstance<FunctionalTestProperties>().apply {
                        forbiddenApisRepository.from(syncForbiddenApisTestRepository)
                        overrideForbiddenApisVersion.set(forbiddenApisOverrideVersion)
                        gradleVersions.set(listOf("9.0.0", GradleVersion.current().version))
                        java8Home.set(providers.gradleProperty("forbiddenapis.test.java8Home"))
                    })
                }
            }
        }
    }
}

val functionalTest = testing.suites.named<JvmTestSuite>("functionalTest")

gradlePlugin {
    website = "https://github.com/bric3/forbidden-apis-gradle-plugin"
    vcsUrl = "https://github.com/bric3/forbidden-apis-gradle-plugin.git"
    testSourceSet(functionalTest.get().sources)
}

tasks.check {
    dependsOn(functionalTest)
}
