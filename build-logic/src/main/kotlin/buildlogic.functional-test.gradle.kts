import buildlogic.FunctionalTestProperties
import org.gradle.util.GradleVersion

plugins {
    `java-gradle-plugin`
    `jvm-test-suite`
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val junitVersion = libs.findVersion("junit").get().requiredVersion
val assertj = libs.findLibrary("assertj-core").get()

// Functional tests resolve forbiddenapis from a local flatDir repository. Version 3.8 predates
// the 3.9 severity API and lets the tests verify version overrides.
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

val java8ToolchainHome = javaToolchains.compilerFor {
    languageVersion = JavaLanguageVersion.of(8)
}.map { it.metadata.installationPath.asFile.absolutePath }
val testJava8Home = providers.gradleProperty("forbiddenapis.test.java8Home")
    .filter { it.isNotBlank() }
    .orElse(java8ToolchainHome)

val functionalTest = testing.suites.register<JvmTestSuite>("functionalTest") {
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
                java8Home.set(testJava8Home)
            })
        }
    }
}

gradlePlugin {
    testSourceSet(functionalTest.get().sources)
}

tasks.check {
    dependsOn(functionalTest)
}
