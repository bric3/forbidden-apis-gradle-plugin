/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

@file:Suppress("DEPRECATION")

package de.thetaphi.forbiddenapis.gradle

import groovy.lang.Closure
import io.github.bric3.gradle.forbiddenapis.internal.forbiddenApisQueue
import io.github.bric3.gradle.forbiddenapis.internal.worker.ForbiddenApisWorkAction
import io.github.bric3.gradle.forbiddenapis.internal.worker.ForbiddenApisWorkParameters
import org.gradle.api.DefaultTask
import org.gradle.api.InvalidUserDataException
import org.gradle.api.file.FileCollection
import org.gradle.api.file.FileTree
import org.gradle.api.file.FileTreeElement
import org.gradle.api.provider.Provider
import org.gradle.api.specs.Spec
import org.gradle.api.tasks.CompileClasspath
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SkipWhenEmpty
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.VerificationTask
import org.gradle.api.tasks.util.PatternFilterable
import org.gradle.api.tasks.util.PatternSet
import org.gradle.kotlin.dsl.submit
import org.gradle.work.DisableCachingByDefault
import org.gradle.workers.WorkerExecutor
import java.net.URL
import javax.inject.Inject

/**
 * The upstream forbidden-apis task, with its eager API.
 *
 * Source set tasks take defaults from the `forbiddenApis` extension until a property is set on the task:
 * collection getters return the task collection with the extension values added, other getters fall back
 * to the extension value. This reproduces the upstream convention mapping without Gradle internal API.
 */
@Deprecated(
    "Replaced by $MAIN_TASK of $MAIN_PLUGIN, which has lazy properties of the same names.",
    ReplaceWith(MAIN_TASK),
)
@DisableCachingByDefault(because = "Declares no outputs, like the upstream task")
open class CheckForbiddenApis @Inject constructor(
    private val workerExecutor: WorkerExecutor,
) : DefaultTask(), PatternFilterable, VerificationTask {

    private val data = CheckForbiddenApisExtension(project)
    private val explicitlySet = HashSet<String>()
    private var defaults: CheckForbiddenApisExtension? = null
    private var targetCompatibilityConvention: Provider<String>? = null
    private var targetCompatibilityValue: String? = null
    private val forbiddenApisClasspath = project.objects.fileCollection()

    /** Directories with the class files to check. Defaults to the source set output. */
    @Deprecated("Replaced by the classesDirs ConfigurableFileCollection of $MAIN_TASK.")
    @get:Internal
    var classesDirs: FileCollection? = null
        set(value) {
            field = requireNotNull(value) { "classesDirs" }
        }

    /** The pattern set to match against class files in [classesDirs]. */
    @Deprecated("Replaced by the patternSet of $MAIN_TASK, configured in place.")
    @get:Internal
    var patternSet: PatternSet = PatternSet().include("**/*.class")
        set(value) {
            field.copyFrom(value)
        }

    /** Classpath used to resolve the checked classes and the signatures. Defaults to the source set compile classpath. */
    @Deprecated("Replaced by the classpath ConfigurableFileCollection of $MAIN_TASK.")
    @get:CompileClasspath
    var classpath: FileCollection? = null
        set(value) {
            field = requireNotNull(value) { "classpath" }
        }

    /** Files with signatures and comments of forbidden API calls. */
    @Deprecated("Replaced by the signaturesFiles ConfigurableFileCollection of $MAIN_TASK.")
    @get:InputFiles
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    var signaturesFiles: FileCollection
        get() = defaults?.takeUnless { "signaturesFiles" in explicitlySet }
            ?.let { data.signaturesFiles + it.signaturesFiles }
            ?: data.signaturesFiles
        set(value) {
            data.signaturesFiles = value
            explicitlySet += "signaturesFiles"
        }

    /** URLs of signatures files, e.g. resources of the plugin classpath obtained with [Class.getResource]. */
    @Deprecated("Replaced by the signaturesURLs SetProperty of $MAIN_TASK.")
    @get:Input
    @get:Optional
    var signaturesURLs: MutableSet<URL>
        get() = withDefaults("signaturesURLs", data.signaturesURLs) { it.signaturesURLs }
        set(value) {
            data.signaturesURLs = value
            explicitlySet += "signaturesURLs"
        }

    /** Signatures parsed like the content of a signatures file, one per element. */
    @Deprecated("Replaced by the signatures ListProperty of $MAIN_TASK.")
    @get:Input
    @get:Optional
    var signatures: MutableList<String>
        get() = withDefaults("signatures", data.signatures) { it.signatures }
        set(value) {
            data.signatures = value
            explicitlySet += "signatures"
        }

    /** Signatures bundled with forbiddenapis, e.g. `jdk-unsafe`, expanded with [targetCompatibility]. */
    @Deprecated("Replaced by the bundledSignatures SetProperty of $MAIN_TASK.")
    @get:Input
    @get:Optional
    var bundledSignatures: MutableSet<String>
        get() = withDefaults("bundledSignatures", data.bundledSignatures) { it.bundledSignatures }
        set(value) {
            data.bundledSignatures = value
            explicitlySet += "bundledSignatures"
        }

    /** Signatures whose violations are neither reported nor failing; requires forbiddenapis 3.9+. */
    @Deprecated("Replaced by the signaturesWithSeveritySuppress SetProperty of $MAIN_TASK.")
    @get:Input
    @get:Optional
    var signaturesWithSeveritySuppress: MutableSet<String>
        get() = withDefaults("signaturesWithSeveritySuppress", data.signaturesWithSeveritySuppress) { it.signaturesWithSeveritySuppress }
        set(value) {
            data.signaturesWithSeveritySuppress = value
            explicitlySet += "signaturesWithSeveritySuppress"
        }

    /** Signatures whose violations are reported as warnings only; requires forbiddenapis 3.9+. */
    @Deprecated("Replaced by the signaturesWithSeverityWarn SetProperty of $MAIN_TASK.")
    @get:Input
    @get:Optional
    var signaturesWithSeverityWarn: MutableSet<String>
        get() = withDefaults("signaturesWithSeverityWarn", data.signaturesWithSeverityWarn) { it.signaturesWithSeverityWarn }
        set(value) {
            data.signaturesWithSeverityWarn = value
            explicitlySet += "signaturesWithSeverityWarn"
        }

    /** Fails when forbiddenapis cannot read the class files of the JVM running the checks. Defaults to `false`. */
    @Deprecated("Replaced by the failOnUnsupportedJava Property of $MAIN_TASK.")
    @get:Input
    var failOnUnsupportedJava: Boolean
        get() = withDefault("failOnUnsupportedJava", data.failOnUnsupportedJava) { it.failOnUnsupportedJava }
        set(value) {
            data.failOnUnsupportedJava = value
            explicitlySet += "failOnUnsupportedJava"
        }

    /** Fails when a class referenced by the checked code is missing from the classpath. Defaults to `true`. */
    @Deprecated("Replaced by the failOnMissingClasses Property of $MAIN_TASK.")
    @get:Input
    var failOnMissingClasses: Boolean
        get() = withDefault("failOnMissingClasses", data.failOnMissingClasses) { it.failOnMissingClasses }
        set(value) {
            data.failOnMissingClasses = value
            explicitlySet += "failOnMissingClasses"
        }

    /** Fails when a signature does not resolve. Defaults to `true`. */
    @Deprecated("Replaced by the ignoreSignaturesOfMissingClasses Property of $MAIN_TASK.")
    @get:Input
    var failOnUnresolvableSignatures: Boolean
        get() = withDefault("failOnUnresolvableSignatures", data.failOnUnresolvableSignatures) { it.failOnUnresolvableSignatures }
        set(value) {
            data.failOnUnresolvableSignatures = value
            explicitlySet += "failOnUnresolvableSignatures"
        }

    /** Silently ignores signatures of classes missing from the classpath. Defaults to `false`. */
    @Deprecated("Replaced by the ignoreSignaturesOfMissingClasses Property of $MAIN_TASK.")
    @get:Input
    var ignoreSignaturesOfMissingClasses: Boolean
        get() = withDefault("ignoreSignaturesOfMissingClasses", data.ignoreSignaturesOfMissingClasses) { it.ignoreSignaturesOfMissingClasses }
        set(value) {
            data.ignoreSignaturesOfMissingClasses = value
            explicitlySet += "ignoreSignaturesOfMissingClasses"
        }

    /** Reports violations without failing the build. Defaults to `false`. */
    @Deprecated("Replaced by ignoreFailures of $MAIN_TASK, also a VerificationTask.")
    @Input
    override fun getIgnoreFailures(): Boolean = withDefault("ignoreFailures", data.ignoreFailures) { it.ignoreFailures }

    @Deprecated("Replaced by ignoreFailures of $MAIN_TASK, also a VerificationTask.")
    override fun setIgnoreFailures(ignoreFailures: Boolean) {
        data.ignoreFailures = ignoreFailures
        explicitlySet += "ignoreFailures"
    }

    /** Disables the JVM cache of jar entries when reading classes. Defaults to `true`. */
    @Deprecated("Replaced by the disableClassloadingCache Property of $MAIN_TASK.")
    @get:Input
    var disableClassloadingCache: Boolean
        get() = withDefault("disableClassloadingCache", data.disableClassloadingCache) { it.disableClassloadingCache }
        set(value) {
            data.disableClassloadingCache = value
            explicitlySet += "disableClassloadingCache"
        }

    /** Annotations, by class name or glob, suppressing violations in the annotated code. */
    @Deprecated("Replaced by the suppressAnnotations SetProperty of $MAIN_TASK.")
    @get:Input
    @get:Optional
    var suppressAnnotations: MutableSet<String>
        get() = withDefaults("suppressAnnotations", data.suppressAnnotations) { it.suppressAnnotations }
        set(value) {
            data.suppressAnnotations = value
            explicitlySet += "suppressAnnotations"
        }

    /** Java version expanding bundled JDK signatures. Defaults to the project `targetCompatibility`. */
    @Deprecated("Replaced by the targetCompatibility Property of $MAIN_TASK.")
    @get:Input
    @get:Optional
    var targetCompatibility: String?
        get() = if ("targetCompatibility" in explicitlySet) targetCompatibilityValue else targetCompatibilityConvention?.orNull ?: targetCompatibilityValue
        set(value) {
            targetCompatibilityValue = value
            explicitlySet += "targetCompatibility"
        }

    /** The class files to check. */
    @Deprecated("Replaced by the classFiles FileTree of $MAIN_TASK.")
    @get:InputFiles
    @get:SkipWhenEmpty
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    val classFiles: FileTree
        get() = (classesDirs ?: throw missingClassesDirsOrClasspath()).asFileTree.matching(patternSet)

    /** Executes the forbidden apis task. */
    @Deprecated("Replaced by the checkForbidden action of $MAIN_TASK.")
    @TaskAction
    fun checkForbidden() {
        if (classesDirs == null || classpath == null) {
            throw missingClassesDirsOrClasspath()
        }
        workerExecutor.forbiddenApisQueue(forbiddenApisClasspath, null)
            .submit(ForbiddenApisWorkAction::class) {
                copyTo(this)
            }
    }

    internal fun useForbiddenApisClasspath(classpath: Any) {
        forbiddenApisClasspath.from(classpath)
    }

    internal fun conventionsFrom(extension: CheckForbiddenApisExtension, targetCompatibility: Provider<String>) {
        defaults = extension
        targetCompatibilityConvention = targetCompatibility
    }

    private fun copyTo(parameters: ForbiddenApisWorkParameters) {
        parameters.classesDirs.from(classesDirs)
        parameters.classpath.from(classpath)
        parameters.classFiles.from(classFiles)
        parameters.signaturesFiles.from(signaturesFiles)
        parameters.signaturesURLs.set(signaturesURLs)
        parameters.signatures.set(signatures)
        parameters.bundledSignatures.set(bundledSignatures)
        parameters.suppressAnnotations.set(suppressAnnotations)
        parameters.signaturesWithSeveritySuppress.set(signaturesWithSeveritySuppress)
        parameters.signaturesWithSeverityWarn.set(signaturesWithSeverityWarn)
        parameters.failOnUnsupportedJava.set(failOnUnsupportedJava)
        parameters.failOnMissingClasses.set(failOnMissingClasses)
        parameters.failOnUnresolvableSignatures.set(failOnUnresolvableSignatures)
        parameters.ignoreSignaturesOfMissingClasses.set(ignoreSignaturesOfMissingClasses)
        parameters.ignoreFailures.set(getIgnoreFailures())
        parameters.disableClassloadingCache.set(disableClassloadingCache)
        parameters.targetCompatibility.set(targetCompatibility)
    }

    private fun <C : MutableCollection<T>, T> withDefaults(
        name: String,
        taskValue: C,
        defaultValue: (CheckForbiddenApisExtension) -> Collection<T>,
    ): C {
        val defaults = defaults
        if (defaults != null && name !in explicitlySet) {
            taskValue.addAll(defaultValue(defaults))
        }
        return taskValue
    }

    private fun withDefault(name: String, taskValue: Boolean, defaultValue: (CheckForbiddenApisExtension) -> Boolean): Boolean {
        val defaults = defaults
        return if (defaults != null && name !in explicitlySet) defaultValue(defaults) else taskValue
    }

    private fun missingClassesDirsOrClasspath() = InvalidUserDataException("Missing 'classesDirs' or 'classpath' property.")

    // PatternFilterable, delegating to patternSet

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    @Internal
    override fun getIncludes(): MutableSet<String> = patternSet.includes

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun setIncludes(includes: Iterable<String>): CheckForbiddenApis = apply { patternSet.setIncludes(includes) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    @Internal
    override fun getExcludes(): MutableSet<String> = patternSet.excludes

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun setExcludes(excludes: Iterable<String>): CheckForbiddenApis = apply { patternSet.setExcludes(excludes) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun include(vararg includes: String): CheckForbiddenApis = apply { patternSet.include(*includes) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun include(includes: Iterable<String>): CheckForbiddenApis = apply { patternSet.include(includes) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun include(includeSpec: Spec<FileTreeElement>): CheckForbiddenApis = apply { patternSet.include(includeSpec) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun include(includeSpec: Closure<*>): CheckForbiddenApis = apply { patternSet.include(includeSpec) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun exclude(vararg excludes: String): CheckForbiddenApis = apply { patternSet.exclude(*excludes) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun exclude(excludes: Iterable<String>): CheckForbiddenApis = apply { patternSet.exclude(excludes) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun exclude(excludeSpec: Spec<FileTreeElement>): CheckForbiddenApis = apply { patternSet.exclude(excludeSpec) }

    @Deprecated(PATTERN_FILTERABLE_REPLACEMENT)
    override fun exclude(excludeSpec: Closure<*>): CheckForbiddenApis = apply { patternSet.exclude(excludeSpec) }

    private companion object {
        const val PATTERN_FILTERABLE_REPLACEMENT = "Replaced by the same PatternFilterable method of $MAIN_TASK."
    }
}
