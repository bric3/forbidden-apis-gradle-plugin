/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis.internal.worker

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.workers.WorkParameters
import java.net.URL

/**
 * Inputs of [ForbiddenApisWorkAction], mirroring the properties of the forbidden-apis tasks.
 */
interface ForbiddenApisWorkParameters : WorkParameters {
    val classesDirs: ConfigurableFileCollection
    val classpath: ConfigurableFileCollection
    val classFiles: ConfigurableFileCollection
    val signaturesFiles: ConfigurableFileCollection
    val signaturesURLs: SetProperty<URL>
    val signatures: ListProperty<String>
    val bundledSignatures: SetProperty<String>
    val suppressAnnotations: SetProperty<String>
    val signaturesWithSeveritySuppress: SetProperty<String>
    val signaturesWithSeverityWarn: SetProperty<String>
    val failOnUnsupportedJava: Property<Boolean>
    val failOnMissingClasses: Property<Boolean>
    val failOnUnresolvableSignatures: Property<Boolean>
    val ignoreSignaturesOfMissingClasses: Property<Boolean>
    val ignoreFailures: Property<Boolean>
    val disableClassloadingCache: Property<Boolean>
    val targetCompatibility: Property<String>

    /** Optional file receiving the warnings and errors reported by the checker. */
    val reportFile: RegularFileProperty
}
