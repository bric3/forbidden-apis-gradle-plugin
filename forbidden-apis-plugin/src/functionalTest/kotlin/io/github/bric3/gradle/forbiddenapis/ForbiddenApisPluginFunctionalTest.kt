/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.File

class ForbiddenApisPluginFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private val build by lazy { TestBuild(projectDir) }

    private fun TestBuild.lowerCaseClass() = file(
        "src/main/java/demo/Demo.java",
        """
        package demo;

        public class Demo {
            public String lower(String value) {
                return value.toLowerCase();
            }
        }
        """
    )

    @Test
    fun `fails on forbidden API invocations`() {
        build.javaProject("""forbiddenApis { bundledSignatures.add("jdk-unsafe") }""")
        build.lowerCaseClass()

        val result = build.runner("forbiddenApisMain").buildAndFail()

        assertThat(result.output)
            .contains("Forbidden method invocation: java.lang.String#toLowerCase() [Uses default locale]")
            .contains("Check for forbidden API calls failed, see log.")
    }

    @Test
    fun `reports violations without failing when verification tasks ignore failures`() {
        build.javaProject(
            """
            forbiddenApis { bundledSignatures.add("jdk-unsafe") }

            tasks.configureEach {
                if (this is VerificationTask) ignoreFailures = true
            }
            """
        )
        build.lowerCaseClass()

        val result = build.runner("check").build()

        assertThat(result.task(":forbiddenApisMain")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(projectDir.resolve("build/reports/forbiddenApis/forbiddenApisMain.txt").readText())
            .contains("Forbidden method invocation: java.lang.String#toLowerCase() [Uses default locale]")
    }

    @Test
    fun `task signatures extend the extension defaults`() {
        build.javaProject(
            """
            forbiddenApis { bundledSignatures.add("jdk-unsafe") }
            tasks.forbiddenApisMain { bundledSignatures.add("jdk-system-out") }
            """
        )
        build.file(
            "src/main/java/demo/Demo.java",
            """
            package demo;

            public class Demo {
                public void print(String value) {
                    System.out.println(value.toLowerCase());
                }
            }
            """
        )

        val result = build.runner("forbiddenApisMain").buildAndFail()

        assertThat(result.output)
            .contains("java.lang.String#toLowerCase() [Uses default locale]")
            .contains("Forbidden field access: java.lang.System#out")
    }

    @Test
    fun `reads file and inline signatures, honors suppress annotations`() {
        build.javaProject(
            """
            forbiddenApis {
                signaturesFiles.from("signatures.txt")
                signatures.add("java.lang.StringBuilder#reverse() @ No reversing")
                suppressAnnotations.add("**.Suppressed")
            }
            """
        )
        build.file("signatures.txt", "java.lang.String#trim() @ No trimming")
        build.file(
            "src/main/java/demo/Demo.java",
            """
            package demo;

            public class Demo {
                public String trim(String value) {
                    return value.trim();
                }

                public StringBuilder reverse(StringBuilder value) {
                    return value.reverse();
                }
            }
            """
        )
        build.file(
            "src/main/java/demo/Quiet.java",
            """
            package demo;

            @Suppressed
            public class Quiet {
                public String trim(String value) {
                    return value.trim();
                }
            }
            """
        )
        build.file(
            "src/main/java/demo/Suppressed.java",
            """
            package demo;

            import java.lang.annotation.Retention;
            import java.lang.annotation.RetentionPolicy;

            @Retention(RetentionPolicy.CLASS)
            public @interface Suppressed {}
            """
        )

        val result = build.runner("forbiddenApisMain").buildAndFail()

        assertThat(result.output)
            .contains("Forbidden method invocation: java.lang.String#trim() [No trimming]")
            .contains("Forbidden method invocation: java.lang.StringBuilder#reverse() [No reversing]")
            .doesNotContain("demo.Quiet")
    }

    @Test
    fun `is up-to-date and reuses the configuration cache`() {
        build.javaProject("""forbiddenApis { bundledSignatures.add("jdk-unsafe") }""")
        build.file("src/main/java/demo/Demo.java", "package demo; public class Demo {}")

        val first = build.runner("forbiddenApisMain", "--configuration-cache").build()
        val second = build.runner("forbiddenApisMain", "--configuration-cache").build()

        assertThat(first.output).contains("Configuration cache entry stored.")
        assertThat(first.task(":forbiddenApisMain")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(second.output).contains("Configuration cache entry reused.")
        assertThat(second.task(":forbiddenApisMain")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
    }

    @Test
    fun `is loaded from the build cache in a relocated project`(@TempDir otherDir: File, @TempDir cacheDir: File) {
        val builds = listOf(build, TestBuild(otherDir))
        builds.forEach {
            it.javaProject("""forbiddenApis { bundledSignatures.add("jdk-unsafe") }""")
            it.file("settings.gradle.kts", """
                rootProject.name = "fixture"
                buildCache { local { directory = file("${cacheDir.invariantSeparatorsPath}") } }
                """)
            it.file("src/main/java/demo/Demo.java", "package demo; public class Demo {}")
        }

        val first = builds[0].runner("forbiddenApisMain", "--build-cache").build()
        val relocated = builds[1].runner("forbiddenApisMain", "--build-cache").build()

        assertThat(first.task(":forbiddenApisMain")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(relocated.task(":forbiddenApisMain")?.outcome).isEqualTo(TaskOutcome.FROM_CACHE)
    }

    @Test
    fun `runs the declared forbiddenapis version`() {
        val version = TestEnvironment.overrideForbiddenApisVersion
        build.javaProject(
            """
            forbiddenApis { bundledSignatures.add("jdk-unsafe") }

            dependencies {
                forbiddenApis("de.thetaphi:forbiddenapis:$version")
            }
            """
        )
        build.lowerCaseClass()

        val dependencies = build.runner("dependencies", "--configuration", "forbiddenApisClasspath").build()
        val check = build.runner("forbiddenApisMain").buildAndFail()

        // The default dependency would upgrade the declared version, shown as `<version> -> <default>`.
        assertThat(dependencies.output)
            .contains("de.thetaphi:forbiddenapis:$version")
            .doesNotContain("de.thetaphi:forbiddenapis:$version ->")
        assertThat(check.output).contains("Forbidden method invocation: java.lang.String#toLowerCase() [Uses default locale]")
    }

    @ParameterizedTest
    @MethodSource("gradleVersions")
    fun `runs on the supported Gradle versions`(gradleVersion: String) {
        build.javaProject("""forbiddenApis { bundledSignatures.add("jdk-unsafe") }""")
        build.lowerCaseClass()

        val result = build.runner("check", "--configuration-cache", gradleVersion = gradleVersion).buildAndFail()

        assertThat(result.output).contains("Forbidden method invocation: java.lang.String#toLowerCase() [Uses default locale]")
    }

    @Test
    fun `runs the checks on the configured java launcher`() {
        val java8Home = TestEnvironment.java8Home
        assumeTrue(java8Home != null, "forbiddenapis.test.java8Home is not set")
        build.file("gradle.properties", "org.gradle.java.installations.paths=${File(java8Home!!).invariantSeparatorsPath}")
        build.javaProject(
            """
            java {
                toolchain { languageVersion = JavaLanguageVersion.of(8) }
            }

            forbiddenApis {
                bundledSignatures.add("jdk-unsafe")
                if (!providers.gradleProperty("daemonJvm").isPresent) {
                    javaLauncher = javaToolchains.launcherFor(java.toolchain)
                }
            }
            """
        )
        // javax.xml.bind is part of Java 8 and was removed in Java 11.
        build.file(
            "src/main/java/demo/Demo.java",
            """
            package demo;

            public class Demo {
                public String hex(byte[] value) {
                    return javax.xml.bind.DatatypeConverter.printHexBinary(value);
                }
            }
            """
        )

        val onLauncher = build.runner("forbiddenApisMain").build()
        val onDaemon = build.runner("forbiddenApisMain", "--rerun-tasks", "-PdaemonJvm").buildAndFail()

        assertThat(onLauncher.task(":forbiddenApisMain")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(onDaemon.output).contains("javax.xml.bind.DatatypeConverter")
    }

    companion object {
        @JvmStatic
        fun gradleVersions() = TestEnvironment.gradleVersions
    }
}
