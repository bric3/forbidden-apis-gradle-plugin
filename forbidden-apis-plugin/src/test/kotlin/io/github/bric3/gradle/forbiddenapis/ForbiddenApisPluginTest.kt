/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis

import org.assertj.core.api.Assertions.assertThat
import org.gradle.api.JavaVersion
import org.gradle.api.Task
import org.gradle.api.file.RegularFile
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaInstallationMetadata
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.kotlin.dsl.assign
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test

class ForbiddenApisPluginTest {
    private val project = ProjectBuilder.builder().build().also {
        it.pluginManager.apply("java")
        it.pluginManager.apply(ForbiddenApisPlugin::class.java)
    }
    private val extension = project.extensions.getByType(CheckForbiddenApisExtension::class.java)
    private val java = project.extensions.getByType(JavaPluginExtension::class.java)

    private fun task(name: String) = project.tasks.named(name, CheckForbiddenApis::class.java).get()

    private fun Task.dependencyNames() = taskDependencies.getDependencies(this).map { it.name }

    @Test
    fun `registers a task per source set, run by check`() {
        java.sourceSets.create("integration")

        assertThat(project.tasks.getByName("forbiddenApis").dependencyNames())
            .containsExactlyInAnyOrder("forbiddenApisMain", "forbiddenApisTest", "forbiddenApisIntegration")
        assertThat(project.tasks.getByName("check").dependencyNames()).contains("forbiddenApis")
    }

    @Test
    fun `tasks take the extension defaults`() {
        val main = task("forbiddenApisMain")

        assertThat(main.failOnMissingClasses.get()).isTrue()
        assertThat(main.failOnUnsupportedJava.get()).isFalse()
        assertThat(main.ignoreFailures).isFalse()
        assertThat(main.disableClassloadingCache.get()).isTrue()
        assertThat(main.javaLauncher.isPresent).isFalse()
        assertThat(main.reportFile.get().asFile)
            .isEqualTo(project.layout.buildDirectory.file("reports/forbiddenApis/forbiddenApisMain.txt").get().asFile)

        extension.ignoreFailures = true
        assertThat(main.ignoreFailures).isTrue()

        main.ignoreFailures = false
        assertThat(main.ignoreFailures).isFalse()
    }

    @Test
    fun `task collections extend or replace the extension defaults`() {
        extension.bundledSignatures.add("jdk-unsafe")
        val main = task("forbiddenApisMain").apply { bundledSignatures.add("jdk-system-out") }
        val test = task("forbiddenApisTest").apply { bundledSignatures = setOf("jdk-deprecated") }
        extension.bundledSignatures.add("jdk-internal")

        assertThat(main.bundledSignatures.get()).containsExactlyInAnyOrder("jdk-unsafe", "jdk-internal", "jdk-system-out")
        assertThat(test.bundledSignatures.get()).containsExactly("jdk-deprecated")
    }

    @Test
    fun `tasks use the extension java launcher`() {
        val launcher = object : JavaLauncher {
            override fun getMetadata(): JavaInstallationMetadata = throw UnsupportedOperationException()
            override fun getExecutablePath(): RegularFile = throw UnsupportedOperationException()
        }
        extension.javaLauncher = launcher

        assertThat(task("forbiddenApisMain").javaLauncher.get()).isSameAs(launcher)
    }

    @Test
    fun `target compatibility follows the compile release, else the java target`() {
        java.targetCompatibility = JavaVersion.VERSION_1_8
        assertThat(task("forbiddenApisMain").targetCompatibility.get()).isEqualTo("8")

        project.tasks.named("compileJava", JavaCompile::class.java) { options.release = 11 }
        assertThat(task("forbiddenApisMain").targetCompatibility.get()).isEqualTo("11")

        java.targetCompatibility = JavaVersion.VERSION_17
        assertThat(task("forbiddenApisTest").targetCompatibility.get()).isEqualTo("17")
    }
}
