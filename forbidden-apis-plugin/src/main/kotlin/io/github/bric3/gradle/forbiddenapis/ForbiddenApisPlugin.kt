/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis

import io.github.bric3.gradle.forbiddenapis.internal.ForbiddenApisBasePlugin
import io.github.bric3.gradle.forbiddenapis.internal.forbiddenApisTargetVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaBasePlugin
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.SourceSet
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType

/**
 * Registers a [CheckForbiddenApis] task per source set, the `forbiddenApis` lifecycle task running them
 * as part of `check`, and the `forbiddenApis` extension holding the defaults of every task.
 */
abstract class ForbiddenApisPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.pluginManager.apply(ForbiddenApisBasePlugin::class)

        val extension = project.extensions.create<CheckForbiddenApisExtension>(FORBIDDEN_APIS_EXTENSION_NAME)
        extension.applyConventions()

        // Registered before the source set tasks, so it runs before their own configuration action.
        project.tasks.withType<CheckForbiddenApis>().configureEach {
            useDefaultsOf(extension)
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
                classesDirs.from(sourceSet.output.classesDirs)
                classpath.from(sourceSet.compileClasspath)
                targetCompatibility.convention(project.targetCompatibilityOf(sourceSet, java))
            }
            forbiddenApis.configure {
                dependsOn(sourceSetTask)
            }
        }

        project.tasks.named(JavaBasePlugin.CHECK_TASK_NAME) {
            dependsOn(forbiddenApis)
        }
    }

    @Suppress("DEPRECATION")
    private fun CheckForbiddenApisExtension.applyConventions() {
        failOnUnsupportedJava.convention(false)
        failOnMissingClasses.convention(true)
        failOnUnresolvableSignatures.convention(true)
        ignoreFailures.convention(false)
        ignoreSignaturesOfMissingClasses.convention(false)
        // Upstream enables it in the Gradle daemon, which now always runs the build; worker processes are long-lived too.
        disableClassloadingCache.convention(true)
    }

    /**
     * Collections take the extension as part of their value, so `add()` on the task extends the defaults
     * and `set()` replaces them, like the upstream convention mapping. A collection convention would not
     * work: `add()` discards it.
     */
    @Suppress("DEPRECATION")
    private fun CheckForbiddenApis.useDefaultsOf(extension: CheckForbiddenApisExtension) {
        signaturesFiles.from(extension.signaturesFiles)
        signaturesURLs.addAll(extension.signaturesURLs)
        signatures.addAll(extension.signatures)
        bundledSignatures.addAll(extension.bundledSignatures)
        suppressAnnotations.addAll(extension.suppressAnnotations)
        signaturesWithSeveritySuppress.addAll(extension.signaturesWithSeveritySuppress)
        signaturesWithSeverityWarn.addAll(extension.signaturesWithSeverityWarn)
        failOnUnsupportedJava.convention(extension.failOnUnsupportedJava)
        failOnMissingClasses.convention(extension.failOnMissingClasses)
        failOnUnresolvableSignatures.convention(extension.failOnUnresolvableSignatures)
        ignoreFailuresProperty.convention(extension.ignoreFailures)
        ignoreSignaturesOfMissingClasses.convention(extension.ignoreSignaturesOfMissingClasses)
        disableClassloadingCache.convention(extension.disableClassloadingCache)
        javaLauncher.convention(extension.javaLauncher)
    }

    /** The `--release` of the source set compilation, else the Java target compatibility. */
    private fun Project.targetCompatibilityOf(sourceSet: SourceSet, java: JavaPluginExtension): Provider<String> =
        tasks.named<JavaCompile>(sourceSet.compileJavaTaskName)
            .flatMap { it.options.release }
            .map { it.toString() }
            .orElse(provider { java.targetCompatibility.forbiddenApisTargetVersion() })

    companion object {
        /** Name of the lifecycle task running the checks of every source set. */
        const val FORBIDDEN_APIS_TASK_NAME = "forbiddenApis"

        /** Name of the extension holding the defaults of every task. */
        const val FORBIDDEN_APIS_EXTENSION_NAME = "forbiddenApis"
    }
}
