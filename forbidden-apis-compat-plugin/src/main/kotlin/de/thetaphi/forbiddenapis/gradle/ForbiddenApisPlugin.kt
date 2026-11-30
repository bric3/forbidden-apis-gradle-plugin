/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

@file:Suppress("DEPRECATION")

package de.thetaphi.forbiddenapis.gradle

import io.github.bric3.gradle.forbiddenapis.internal.ForbiddenApisBasePlugin
import io.github.bric3.gradle.forbiddenapis.internal.forbiddenApisTargetVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaBasePlugin
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.util.GradleVersion

/**
 * The upstream forbidden-apis plugin: a [CheckForbiddenApis] task per source set, the `forbiddenApis`
 * lifecycle task run by `check`, and the `forbiddenApis` extension with the defaults of the source set tasks.
 *
 * The checks run on the forbiddenapis resolution and Worker API action of the
 * `io.github.bric3.gradle.forbidden-apis` plugin.
 */
@Deprecated(
    "Replaced by $MAIN_PLUGIN, implemented by $MAIN_PLUGIN_CLASS.",
    ReplaceWith(MAIN_PLUGIN_CLASS),
)
open class ForbiddenApisPlugin : Plugin<Project> {

    @Deprecated("Replaced by $MAIN_PLUGIN_CLASS.apply.")
    override fun apply(project: Project) {
        project.pluginManager.apply(ForbiddenApisBasePlugin::class)

        val extension = project.extensions.create<CheckForbiddenApisExtension>(FORBIDDEN_APIS_EXTENSION_NAME, project)

        val toolClasspath = project.configurations.named(ForbiddenApisBasePlugin.TOOL_CLASSPATH_CONFIGURATION_NAME)
        project.tasks.withType<CheckForbiddenApis>().configureEach {
            useForbiddenApisClasspath(toolClasspath)
        }

        val forbiddenApis = project.tasks.register(FORBIDDEN_APIS_TASK_NAME) {
            description = "Runs forbidden-apis checks."
            group = JavaBasePlugin.VERIFICATION_GROUP
        }

        val java = project.extensions.getByType<JavaPluginExtension>()
        java.sourceSets.configureEach {
            val sourceSet = this
            val sourceSetTask = project.tasks.register<CheckForbiddenApis>(
                sourceSet.getTaskName(FORBIDDEN_APIS_TASK_NAME, null)
            ) {
                description = "Runs forbidden-apis checks on '${sourceSet.name}' classes."
                classesDirs = sourceSet.output.classesDirs
                classpath = sourceSet.compileClasspath
                conventionsFrom(
                    extension,
                    project.provider { java.targetCompatibility.forbiddenApisTargetVersion() }
                )
            }
            forbiddenApis.configure {
                dependsOn(sourceSetTask)
            }
        }

        project.tasks.named(JavaBasePlugin.CHECK_TASK_NAME) {
            dependsOn(forbiddenApis)
        }
    }

    companion object {
        /** Name of the base task that depends on one for every SourceSet. */
        @Deprecated(
            "Replaced by $MAIN_PLUGIN_CLASS.FORBIDDEN_APIS_TASK_NAME.",
            ReplaceWith("ForbiddenApisPlugin.FORBIDDEN_APIS_TASK_NAME", MAIN_PLUGIN_CLASS),
        )
        const val FORBIDDEN_APIS_TASK_NAME = "forbiddenApis"

        /** Name of the extension to define defaults for all tasks of this module. */
        @Deprecated(
            "Replaced by $MAIN_PLUGIN_CLASS.FORBIDDEN_APIS_EXTENSION_NAME.",
            ReplaceWith("ForbiddenApisPlugin.FORBIDDEN_APIS_EXTENSION_NAME", MAIN_PLUGIN_CLASS),
        )
        const val FORBIDDEN_APIS_EXTENSION_NAME = "forbiddenApis"

        /** Default for [CheckForbiddenApis.disableClassloadingCache]: builds always run in long-lived JVMs. */
        @Deprecated("Replaced by the disableClassloadingCache convention of $MAIN_EXTENSION, also true.")
        const val DEFAULT_DISABLE_CLASSLOADING_CACHE = true

        /** Minimum Gradle version this plugin requires to run. */
        @Deprecated("No replacement: $MAIN_PLUGIN checks the Gradle version when applied.")
        @JvmField
        val MIN_GRADLE_VERSION: GradleVersion = ForbiddenApisBasePlugin.MIN_GRADLE_VERSION

        /** Always true, kept for API compatibility. */
        @Deprecated("No replacement: task configuration avoidance is always available.")
        const val TASK_AVOIDANCE_AVAILABLE = true
    }
}
