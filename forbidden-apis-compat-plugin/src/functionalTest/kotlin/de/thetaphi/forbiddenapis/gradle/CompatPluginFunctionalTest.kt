/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package de.thetaphi.forbiddenapis.gradle

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class CompatPluginFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private val repository = File(System.getProperty("forbiddenapis.test.repository")).invariantSeparatorsPath

    private fun file(path: String, content: String) =
        projectDir.resolve(path).apply {
            parentFile.mkdirs()
            writeText(content.trimIndent())
        }

    private fun runner(vararg arguments: String): GradleRunner =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments, "--warning-mode=fail", "--stacktrace")

    /** Groovy build applying the compat plugin, [configuration] follows the upstream test build style. */
    private fun groovyProject(configuration: String) {
        file("settings.gradle", "rootProject.name = 'fixture'")
        file(
            "build.gradle",
            """
            |plugins {
            |    id 'java'
            |    id 'io.github.bric3.gradle.forbidden-apis-compat'
            |}
            |
            |repositories {
            |    flatDir { dirs '$repository' }
            |}
            |
            |$configuration
            """.trimMargin()
        )
    }

    private fun systemOutClass(path: String) = file(
        path,
        """
        package demo;

        public class ${path.substringAfterLast('/').removeSuffix(".java")} {
            public void print() {
                System.out.println("message");
            }
        }
        """
    )

    @Test
    fun `runs upstream style build scripts`() {
        groovyProject(
            """
            sourceSets {
                main2 {
                    java { srcDirs = ['src/main2/java'] }
                }
            }

            forbiddenApis {
                bundledSignatures = [ 'jdk-unsafe', 'jdk-deprecated' ]
                signaturesFiles += files('signatures.txt')
                failOnUnsupportedJava = false
            }

            forbiddenApisMain {
                bundledSignatures.add('jdk-system-out')
            }

            forbiddenApisMain2 {
                bundledSignatures += 'jdk-system-out'
            }
            """
        )
        file("signatures.txt", "java.lang.String#trim() @ No trimming")
        systemOutClass("src/main/java/demo/Main.java")
        systemOutClass("src/main2/java/demo/Main2.java")
        file(
            "src/test/java/demo/Checked.java",
            """
            package demo;

            public class Checked {
                public String trim(String value) {
                    return value.trim();
                }
            }
            """
        )

        val result = runner("forbiddenApis", "--continue").buildAndFail()

        assertThat(result.output)
            .contains("Execution failed for task ':forbiddenApisMain' ")
            .contains("Execution failed for task ':forbiddenApisMain2' ")
            .contains("Execution failed for task ':forbiddenApisTest' ")
            .contains("Forbidden field access: java.lang.System#out")
            .contains("Forbidden method invocation: java.lang.String#trim() [No trimming]")
    }

    @Test
    fun `configures tasks by type and reuses the configuration cache`() {
        groovyProject(
            """
            forbiddenApis {
                bundledSignatures = [ 'jdk-system-out' ]
            }

            tasks.withType(de.thetaphi.forbiddenapis.gradle.CheckForbiddenApis).configureEach {
                ignoreFailures = true
            }
            """
        )
        systemOutClass("src/main/java/demo/Main.java")

        val first = runner("forbiddenApisMain", "--configuration-cache").build()
        val second = runner("forbiddenApisMain", "--configuration-cache").build()

        assertThat(first.output)
            .contains("Configuration cache entry stored.")
            .contains("Forbidden field access: java.lang.System#out")
        assertThat(second.output)
            .contains("Configuration cache entry reused.")
            .contains("Forbidden field access: java.lang.System#out")
        assertThat(second.task(":forbiddenApisMain")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    }

    @Test
    fun `runs the declared forbiddenapis version`() {
        val version = System.getProperty("forbiddenapis.test.overrideVersion")
        groovyProject(
            """
            forbiddenApis {
                bundledSignatures = [ 'jdk-system-out' ]
            }

            dependencies {
                forbiddenApis 'de.thetaphi:forbiddenapis:$version'
            }
            """
        )
        systemOutClass("src/main/java/demo/Main.java")

        val dependencies = runner("dependencies", "--configuration", "forbiddenApisClasspath").build()
        val check = runner("forbiddenApisMain").buildAndFail()

        // The default dependency would upgrade the declared version, shown as `<version> -> <default>`.
        assertThat(dependencies.output)
            .contains("de.thetaphi:forbiddenapis:$version")
            .doesNotContain("de.thetaphi:forbiddenapis:$version ->")
        assertThat(check.output).contains("Forbidden field access: java.lang.System#out")
    }
}
