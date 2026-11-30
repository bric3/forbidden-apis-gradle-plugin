/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis

import groovy.lang.Closure
import io.github.bric3.gradle.forbiddenapis.internal.forbiddenApisQueue
import io.github.bric3.gradle.forbiddenapis.internal.worker.ForbiddenApisWorkAction
import io.github.bric3.gradle.forbiddenapis.internal.worker.ForbiddenApisWorkParameters
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.FileTree
import org.gradle.api.file.FileTreeElement
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.specs.Spec
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.CompileClasspath
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SkipWhenEmpty
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.VerificationTask
import org.gradle.api.tasks.util.PatternFilterable
import org.gradle.api.tasks.util.PatternSet
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.kotlin.dsl.submit
import org.gradle.work.NormalizeLineEndings
import org.gradle.workers.WorkerExecutor
import java.net.URL
import javax.inject.Inject

/**
 * Checks class files for invocations of forbidden API signatures with forbiddenapis.
 *
 * The plugin registers one task per source set, named `forbiddenApis<SourceSet>`, and takes defaults
 * from the `forbiddenApis` extension. forbiddenapis is resolved from the `forbiddenApis` configuration.
 */
@CacheableTask
abstract class CheckForbiddenApis : DefaultTask(), PatternFilterable, VerificationTask {

    init {
        // URL contents are not tracked, a task reading them must run every time.
        outputs.cacheIf("no signatures URLs are used") {
            (it as CheckForbiddenApis).signaturesURLs.get().isEmpty()
        }
        outputs.upToDateWhen {
            (it as CheckForbiddenApis).signaturesURLs.get().isEmpty()
        }
    }

    /** Directories with the class files to check. The plugin uses the source set output. */
    @get:Internal
    abstract val classesDirs: ConfigurableFileCollection

    /** Pattern set selecting the class files in [classesDirs]; includes every class file by default. */
    @get:Internal
    val patternSet: PatternSet = PatternSet().include("**/*.class")

    /** Classpath used to resolve the checked classes and the signatures. The plugin uses the source set compile classpath. */
    @get:CompileClasspath
    abstract val classpath: ConfigurableFileCollection

    /** Files with signatures and comments of forbidden API calls. */
    @get:InputFiles
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    @get:NormalizeLineEndings
    abstract val signaturesFiles: ConfigurableFileCollection

    /**
     * URLs of signatures files, e.g. resources of the plugin classpath obtained with [Class.getResource].
     * Their contents are not tracked: a task using them is never up-to-date nor cached.
     */
    @get:Internal
    abstract val signaturesURLs: SetProperty<URL>

    /** Signatures parsed like the content of a signatures file, one per element. */
    @get:Input
    @get:Optional
    abstract val signatures: ListProperty<String>

    /** Signatures bundled with forbiddenapis, e.g. `jdk-unsafe`, expanded with [targetCompatibility]. */
    @get:Input
    @get:Optional
    abstract val bundledSignatures: SetProperty<String>

    /** Signatures whose violations are neither reported nor failing; requires forbiddenapis 3.9+. */
    @get:Input
    @get:Optional
    abstract val signaturesWithSeveritySuppress: SetProperty<String>

    /** Signatures whose violations are reported as warnings only; requires forbiddenapis 3.9+. */
    @get:Input
    @get:Optional
    abstract val signaturesWithSeverityWarn: SetProperty<String>

    /** Fails when forbiddenapis cannot read the class files of the JVM running the checks. Defaults to `false`. */
    @get:Input
    abstract val failOnUnsupportedJava: Property<Boolean>

    /** Fails when a class referenced by the checked code is missing from the classpath. Defaults to `true`. */
    @get:Input
    abstract val failOnMissingClasses: Property<Boolean>

    /** Fails when a signature does not resolve. Defaults to `true`. */
    @get:Input
    @Deprecated("Use ignoreSignaturesOfMissingClasses instead.")
    abstract val failOnUnresolvableSignatures: Property<Boolean>

    /** Silently ignores signatures of classes missing from the classpath. Defaults to `false`. */
    @get:Input
    abstract val ignoreSignaturesOfMissingClasses: Property<Boolean>

    /** Reports violations without failing the build. Defaults to `false`. */
    @Input
    override fun getIgnoreFailures(): Boolean = ignoreFailuresProperty.get()

    override fun setIgnoreFailures(ignoreFailures: Boolean) = ignoreFailuresProperty.set(ignoreFailures)

    /**
     * Lazy value of [getIgnoreFailures], e.g. to set it from a provider. `VerificationTask` still
     * declares a `boolean` getter, like Gradle's own verification tasks pair it with a property.
     */
    @get:Internal
    abstract val ignoreFailuresProperty: Property<Boolean>

    /** Disables the JVM cache of jar entries when reading classes, avoiding stale entries in long-lived JVMs. Defaults to `true`. */
    @get:Input
    abstract val disableClassloadingCache: Property<Boolean>

    /** Annotations, by class name or glob, suppressing violations in the annotated code. */
    @get:Input
    @get:Optional
    abstract val suppressAnnotations: SetProperty<String>

    /** Java version expanding bundled JDK signatures. The plugin uses the source set compile target. */
    @get:Input
    @get:Optional
    abstract val targetCompatibility: Property<String>

    /** The forbiddenapis library. The plugin uses the `forbiddenApisClasspath` configuration. */
    @get:Classpath
    abstract val forbiddenApisClasspath: ConfigurableFileCollection

    /** JVM running the checks in a worker process. Defaults to the Gradle daemon's Java installation. */
    @get:Nested
    @get:Optional
    abstract val javaLauncher: Property<JavaLauncher>

    /** Warnings and errors reported by forbiddenapis. */
    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    /** The class files to check. */
    @get:InputFiles
    @get:SkipWhenEmpty
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    val classFiles: FileTree
        get() = classesDirs.asFileTree.matching(patternSet)

    @get:Inject
    protected abstract val workerExecutor: WorkerExecutor

    @TaskAction
    fun checkForbidden() {
        workerExecutor.forbiddenApisQueue(forbiddenApisClasspath, javaLauncher.orNull)
            .submit(ForbiddenApisWorkAction::class) {
                copyTo(this)
            }
    }

    @Suppress("DEPRECATION")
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
        parameters.ignoreFailures.set(ignoreFailuresProperty)
        parameters.disableClassloadingCache.set(disableClassloadingCache)
        parameters.targetCompatibility.set(targetCompatibility)
        parameters.reportFile.set(reportFile)
    }

    // PatternFilterable, delegating to patternSet

    @Internal
    override fun getIncludes(): MutableSet<String> = patternSet.includes

    override fun setIncludes(includes: Iterable<String>): CheckForbiddenApis = apply { patternSet.setIncludes(includes) }

    @Internal
    override fun getExcludes(): MutableSet<String> = patternSet.excludes

    override fun setExcludes(excludes: Iterable<String>): CheckForbiddenApis = apply { patternSet.setExcludes(excludes) }

    override fun include(vararg includes: String): CheckForbiddenApis = apply { patternSet.include(*includes) }

    override fun include(includes: Iterable<String>): CheckForbiddenApis = apply { patternSet.include(includes) }

    override fun include(includeSpec: Spec<FileTreeElement>): CheckForbiddenApis = apply { patternSet.include(includeSpec) }

    override fun include(includeSpec: Closure<*>): CheckForbiddenApis = apply { patternSet.include(includeSpec) }

    override fun exclude(vararg excludes: String): CheckForbiddenApis = apply { patternSet.exclude(*excludes) }

    override fun exclude(excludes: Iterable<String>): CheckForbiddenApis = apply { patternSet.exclude(excludes) }

    override fun exclude(excludeSpec: Spec<FileTreeElement>): CheckForbiddenApis = apply { patternSet.exclude(excludeSpec) }

    override fun exclude(excludeSpec: Closure<*>): CheckForbiddenApis = apply { patternSet.exclude(excludeSpec) }
}
