/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis.internal.worker

import de.thetaphi.forbiddenapis.Checker
import de.thetaphi.forbiddenapis.Constants
import de.thetaphi.forbiddenapis.ForbiddenApiException
import de.thetaphi.forbiddenapis.ParseException
import de.thetaphi.forbiddenapis.ViolationSeverity
import org.gradle.api.GradleException
import org.gradle.api.InvalidUserDataException
import org.gradle.api.logging.Logging
import org.gradle.workers.WorkAction
import java.io.File
import java.io.IOException
import java.net.URLClassLoader
import java.util.EnumSet
import java.util.Locale

/**
 * Runs the forbiddenapis [Checker], following the upstream `CheckForbiddenApis.checkForbidden()` task action.
 */
abstract class ForbiddenApisWorkAction : WorkAction<ForbiddenApisWorkParameters> {

    override fun execute() {
        val logger = RecordingLogger(Logging.getLogger(ForbiddenApisWorkAction::class.java))
        val reportFile = parameters.reportFile.orNull?.asFile
        try {
            check(logger, reportFile)
        } finally {
            reportFile?.let { logger.writeReport(it) }
        }
    }

    private fun check(logger: RecordingLogger, reportFile: File?) {
        val classpathElements = LinkedHashSet<File>().apply {
            addAll(parameters.classpath.files)
            addAll(parameters.classesDirs.files)
        }
        logger.debug("Classpath: " + classpathElements.joinToString(File.pathSeparator))

        val urls = classpathElements.map { it.toURI().toURL() }.toTypedArray()
        URLClassLoader(urls, JdkOnlyClassLoader(ClassLoader.getSystemClassLoader())).use { loader ->
            val checker = Checker(logger, loader, checkerOptions(logger))

            if (!checker.isSupportedJDK) {
                val message = String.format(
                    Locale.ENGLISH,
                    "Your Java runtime (%s %s) is not supported by the forbiddenapis plugin. Please run the checks with a supported JDK!",
                    System.getProperty("java.runtime.name"),
                    System.getProperty("java.runtime.version"),
                )
                if (parameters.failOnUnsupportedJava.get()) {
                    throw GradleException(message)
                }
                logger.warn(message)
                return
            }

            parameters.suppressAnnotations.get().forEach { checker.addSuppressAnnotation(it) }

            try {
                addSignatures(checker, logger)
            } catch (e: IOException) {
                throw GradleException("IO problem while reading files with API signatures.", e)
            } catch (e: ParseException) {
                throw InvalidUserDataException("Parsing signatures failed: " + e.message, e)
            }

            if (checker.hasNoSignatures()) {
                if (checker.noSignaturesFilesParsed()) {
                    throw InvalidUserDataException(
                        "No signatures were added to task; use properties 'signatures', 'bundledSignatures', 'signaturesURLs', and/or 'signaturesFiles' to define those!"
                    )
                }
                logger.info("Skipping execution because no API signatures are available.")
                return
            }

            try {
                checker.addClassesToCheck(parameters.classFiles)
            } catch (e: IOException) {
                throw GradleException("Failed to load one of the given class files.", e)
            }

            try {
                checker.run()
            } catch (e: ForbiddenApiException) {
                val reportHint = reportFile?.let { " See the report at ${it.toURI()}" }.orEmpty()
                throw GradleException(e.message + reportHint)
            }
        }
    }

    private fun checkerOptions(logger: RecordingLogger): EnumSet<Checker.Option> {
        val options = EnumSet.noneOf(Checker.Option::class.java)
        if (parameters.failOnMissingClasses.get()) options.add(Checker.Option.FAIL_ON_MISSING_CLASSES)
        if (!parameters.ignoreFailures.get()) options.add(Checker.Option.FAIL_ON_VIOLATION)
        if (parameters.failOnUnresolvableSignatures.get()) {
            options.add(Checker.Option.FAIL_ON_UNRESOLVABLE_SIGNATURES)
        } else {
            logger.warn(Constants.DEPRECATED_WARN_FAIL_ON_UNRESOLVABLE_SIGNATURES)
        }
        if (parameters.ignoreSignaturesOfMissingClasses.get()) options.add(Checker.Option.IGNORE_SIGNATURES_OF_MISSING_CLASSES)
        if (parameters.disableClassloadingCache.get()) options.add(Checker.Option.DISABLE_CLASSLOADING_CACHE)
        return options
    }

    private fun addSignatures(checker: Checker, logger: RecordingLogger) {
        val bundledSignatures = parameters.bundledSignatures.get()
        if (bundledSignatures.isNotEmpty()) {
            val targetCompatibility = parameters.targetCompatibility.orNull
            if (targetCompatibility == null) {
                logger.warn(
                    "The 'targetCompatibility' project or task property is missing. " +
                        "Trying to read bundled JDK signatures without compiler target. " +
                        "You have to explicitly specify the version in the resource name."
                )
            }
            bundledSignatures.forEach { checker.addBundledSignatures(it, targetCompatibility) }
        }

        parameters.signaturesFiles.forEach { checker.parseSignaturesFile(it) }
        parameters.signaturesURLs.get().forEach { checker.parseSignaturesFile(it) }

        val signatures = parameters.signatures.get()
        if (signatures.isNotEmpty()) {
            val lineSeparator = System.lineSeparator()
            checker.parseSignaturesString(signatures.joinToString(separator = "") { it + lineSeparator })
        }

        // Severities need forbiddenapis 3.9+, only call them when used.
        val signaturesWithSeverityWarn = parameters.signaturesWithSeverityWarn.get()
        if (signaturesWithSeverityWarn.isNotEmpty()) {
            checker.setSignaturesSeverity(signaturesWithSeverityWarn, ViolationSeverity.WARNING)
        }
        val signaturesWithSeveritySuppress = parameters.signaturesWithSeveritySuppress.get()
        if (signaturesWithSeveritySuppress.isNotEmpty()) {
            checker.setSignaturesSeverity(signaturesWithSeveritySuppress, ViolationSeverity.SUPPRESS)
        }
    }
}
