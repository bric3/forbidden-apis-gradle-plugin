/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

@file:Suppress("DEPRECATION")

package de.thetaphi.forbiddenapis.gradle

import org.assertj.core.api.Assertions.assertThat
import org.gradle.api.JavaVersion
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test

class ForbiddenApisPluginTest {
    private val project = ProjectBuilder.builder().build().also {
        it.pluginManager.apply("java")
        it.pluginManager.apply(ForbiddenApisPlugin::class.java)
    }
    private val extension = project.extensions.getByType(CheckForbiddenApisExtension::class.java)

    private fun task(name: String) = project.tasks.named(name, CheckForbiddenApis::class.java).get()

    @Test
    fun `source set task collections merge the extension until set`() {
        extension.bundledSignatures.add("jdk-unsafe")
        val main = task("forbiddenApisMain")

        main.bundledSignatures.add("jdk-system-out")
        assertThat(main.bundledSignatures).containsExactlyInAnyOrder("jdk-unsafe", "jdk-system-out")

        main.bundledSignatures = linkedSetOf("jdk-deprecated")
        extension.bundledSignatures.add("jdk-internal")
        assertThat(main.bundledSignatures).containsExactly("jdk-deprecated")
    }

    @Test
    fun `source set task scalars fall back to the extension until set`() {
        val main = task("forbiddenApisMain")

        extension.ignoreFailures = true
        assertThat(main.ignoreFailures).isTrue()

        main.ignoreFailures = false
        assertThat(main.ignoreFailures).isFalse()
    }

    @Test
    fun `other tasks ignore the extension, like upstream`() {
        extension.bundledSignatures.add("jdk-unsafe")
        val custom = project.tasks.register("custom", CheckForbiddenApis::class.java).get()

        assertThat(custom.bundledSignatures).isEmpty()
        assertThat(custom.failOnMissingClasses).isTrue()
    }

    @Test
    fun `target compatibility defaults to the java target compatibility`() {
        project.extensions.getByType(JavaPluginExtension::class.java).targetCompatibility = JavaVersion.VERSION_1_8

        assertThat(task("forbiddenApisMain").targetCompatibility).isEqualTo("8")
    }
}
