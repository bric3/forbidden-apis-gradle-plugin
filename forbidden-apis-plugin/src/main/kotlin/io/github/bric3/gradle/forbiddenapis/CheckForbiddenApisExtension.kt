/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.jvm.toolchain.JavaLauncher
import java.net.URL

/**
 * Defaults for every [CheckForbiddenApis] task of the project, registered as the `forbiddenApis` extension.
 *
 * Collection values are added to the values of each task: `add()` on a task extends these defaults,
 * `set()` on a task replaces them. The properties are documented on [CheckForbiddenApis].
 */
abstract class CheckForbiddenApisExtension {
    abstract val signaturesFiles: ConfigurableFileCollection
    abstract val signaturesURLs: SetProperty<URL>
    abstract val signatures: ListProperty<String>
    abstract val bundledSignatures: SetProperty<String>
    abstract val suppressAnnotations: SetProperty<String>
    abstract val signaturesWithSeveritySuppress: SetProperty<String>
    abstract val signaturesWithSeverityWarn: SetProperty<String>
    abstract val failOnUnsupportedJava: Property<Boolean>
    abstract val failOnMissingClasses: Property<Boolean>

    @Deprecated("Use ignoreSignaturesOfMissingClasses instead.")
    abstract val failOnUnresolvableSignatures: Property<Boolean>
    abstract val ignoreFailures: Property<Boolean>
    abstract val ignoreSignaturesOfMissingClasses: Property<Boolean>
    abstract val disableClassloadingCache: Property<Boolean>

    /** JVM running the checks; when absent, the checks run in the Gradle daemon. */
    abstract val javaLauncher: Property<JavaLauncher>
}
