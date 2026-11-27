/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

@file:Suppress("DEPRECATION")

package de.thetaphi.forbiddenapis.gradle

import org.gradle.api.Project
import org.gradle.api.file.FileCollection
import java.net.URL

/**
 * Defaults of the source set tasks, registered as the `forbiddenApis` extension; same fields as upstream.
 * The properties are documented on [CheckForbiddenApis].
 */
@Deprecated(
    "Replaced by $MAIN_EXTENSION of $MAIN_PLUGIN, which has lazy properties of the same names.",
    ReplaceWith(MAIN_EXTENSION),
)
open class CheckForbiddenApisExtension(project: Project) {
    @Deprecated("Replaced by the signaturesFiles ConfigurableFileCollection of $MAIN_EXTENSION.")
    @JvmField
    var signaturesFiles: FileCollection = project.files()

    @Deprecated("Replaced by the signaturesURLs SetProperty of $MAIN_EXTENSION.")
    @JvmField
    var signaturesURLs: MutableSet<URL> = LinkedHashSet()

    @Deprecated("Replaced by the signatures ListProperty of $MAIN_EXTENSION.")
    @JvmField
    var signatures: MutableList<String> = ArrayList()

    @Deprecated("Replaced by the bundledSignatures SetProperty of $MAIN_EXTENSION.")
    @JvmField
    var bundledSignatures: MutableSet<String> = LinkedHashSet()

    @Deprecated("Replaced by the suppressAnnotations SetProperty of $MAIN_EXTENSION.")
    @JvmField
    var suppressAnnotations: MutableSet<String> = LinkedHashSet()

    @Deprecated("Replaced by the signaturesWithSeveritySuppress SetProperty of $MAIN_EXTENSION.")
    @JvmField
    var signaturesWithSeveritySuppress: MutableSet<String> = LinkedHashSet()

    @Deprecated("Replaced by the signaturesWithSeverityWarn SetProperty of $MAIN_EXTENSION.")
    @JvmField
    var signaturesWithSeverityWarn: MutableSet<String> = LinkedHashSet()

    @Deprecated("Replaced by the failOnUnsupportedJava Property of $MAIN_EXTENSION.")
    @JvmField
    var failOnUnsupportedJava: Boolean = false

    @Deprecated("Replaced by the failOnMissingClasses Property of $MAIN_EXTENSION.")
    @JvmField
    var failOnMissingClasses: Boolean = true

    @Deprecated("Replaced by the ignoreSignaturesOfMissingClasses Property of $MAIN_EXTENSION.")
    @JvmField
    var failOnUnresolvableSignatures: Boolean = true

    @Deprecated("Replaced by the ignoreFailures Property of $MAIN_EXTENSION.")
    @JvmField
    var ignoreFailures: Boolean = false

    @Deprecated("Replaced by the ignoreSignaturesOfMissingClasses Property of $MAIN_EXTENSION.")
    @JvmField
    var ignoreSignaturesOfMissingClasses: Boolean = false

    @Deprecated("Replaced by the disableClassloadingCache Property of $MAIN_EXTENSION.")
    @JvmField
    var disableClassloadingCache: Boolean = ForbiddenApisPlugin.DEFAULT_DISABLE_CLASSLOADING_CACHE
}
