/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis

import org.gradle.testkit.runner.GradleRunner
import java.io.File

/** Values passed by the build, see `buildlogic.FunctionalTestProperties`. */
object TestEnvironment {
    /** flatDir repository holding the forbiddenapis jars. */
    val forbiddenApisRepository: String = File(System.getProperty("forbiddenapis.test.repository")).invariantSeparatorsPath

    /** forbiddenapis version, other than the default one, available in [forbiddenApisRepository]. */
    val overrideForbiddenApisVersion: String = System.getProperty("forbiddenapis.test.overrideVersion")

    /** Gradle versions to run the cross-version tests on. */
    val gradleVersions: List<String> = System.getProperty("forbiddenapis.test.gradleVersions").split(",")

    /** Optional Java 8 home, for the tests running the checks on a Java 8 launcher. */
    val java8Home: String? = System.getProperty("forbiddenapis.test.java8Home")
}

/** A TestKit build in [projectDir]. */
class TestBuild(val projectDir: File) {
    fun file(path: String, content: String): File =
        projectDir.resolve(path).apply {
            parentFile.mkdirs()
            writeText(content.trimIndent())
        }

    fun runner(vararg arguments: String, gradleVersion: String? = null): GradleRunner =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments, "--warning-mode=fail", "--stacktrace")
            .apply { if (gradleVersion != null) withGradleVersion(gradleVersion) }

    /** A Java project applying the plugin, [configuration] goes at the end of the build script. */
    fun javaProject(configuration: String = "") {
        file("settings.gradle.kts", """rootProject.name = "fixture"""")
        file(
            "build.gradle.kts",
            """
            |plugins {
            |    java
            |    id("io.github.bric3.gradle.forbidden-apis")
            |}
            |
            |repositories {
            |    flatDir { dirs("${TestEnvironment.forbiddenApisRepository}") }
            |}
            |
            |$configuration
            """.trimMargin()
        )
    }
}
