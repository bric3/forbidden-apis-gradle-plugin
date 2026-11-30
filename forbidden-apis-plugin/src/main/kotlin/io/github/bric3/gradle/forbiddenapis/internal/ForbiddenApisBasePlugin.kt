/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis.internal

import io.github.bric3.gradle.forbiddenapis.CheckForbiddenApis
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.plugins.JavaBasePlugin
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.withType
import org.gradle.util.GradleVersion
import java.util.Properties
import kotlin.jvm.java

/**
 * Shared by the main and compat plugins: resolution of forbiddenapis, and conventions of [CheckForbiddenApis] tasks.
 */
abstract class ForbiddenApisBasePlugin : Plugin<Project> {

    override fun apply(project: Project) {
        if (GradleVersion.current() < MIN_GRADLE_VERSION) {
            throw GradleException("The forbidden-apis plugin requires at least $MIN_GRADLE_VERSION, running version is ${GradleVersion.current()}")
        }
        project.pluginManager.apply(JavaBasePlugin::class)

        val forbiddenApis = project.configurations.dependencyScope(TOOL_CONFIGURATION_NAME) {
            description = "The forbiddenapis library used by the forbidden-apis checks."
            defaultDependencies {
                add(project.dependencies.create("de.thetaphi:forbiddenapis:$DEFAULT_FORBIDDEN_APIS_VERSION"))
            }
        }
        val toolClasspath = project.configurations.resolvable(TOOL_CLASSPATH_CONFIGURATION_NAME) {
            description = "Resolves the forbiddenapis library used by the forbidden-apis checks."
            extendsFrom(forbiddenApis.get())
            attributes {
                attribute(Usage.USAGE_ATTRIBUTE, project.objects.named(Usage.JAVA_RUNTIME))
                attribute(Category.CATEGORY_ATTRIBUTE, project.objects.named(Category.LIBRARY))
                attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, project.objects.named(LibraryElements.JAR))
            }
        }

        project.tasks.withType<CheckForbiddenApis>().configureEach {
            forbiddenApisClasspath.from(toolClasspath)
            reportFile.convention(project.layout.buildDirectory.file("reports/forbiddenApis/$name.txt"))
        }
    }

    companion object {
        val MIN_GRADLE_VERSION: GradleVersion = GradleVersion.version("9.0")

        /** Dependency scope declaring forbiddenapis, defaults to the version the plugin was built with. */
        const val TOOL_CONFIGURATION_NAME = "forbiddenApis"

        /** Resolves [TOOL_CONFIGURATION_NAME] for the worker classpath. */
        const val TOOL_CLASSPATH_CONFIGURATION_NAME = "forbiddenApisClasspath"

        val DEFAULT_FORBIDDEN_APIS_VERSION: String by lazy {
            val properties = Properties()
            requireNotNull(ForbiddenApisBasePlugin::class.java.getResourceAsStream("forbidden-apis-plugin.properties")) {
                "Missing forbidden-apis-plugin.properties resource"
            }.use { properties.load(it) }
            properties.getProperty("forbiddenApisVersion")
        }
    }
}
