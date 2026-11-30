/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis.internal

import org.gradle.api.file.FileCollection
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.workers.WorkQueue
import org.gradle.workers.WorkerExecutor

/**
 * Runs forbiddenapis in a worker process using [javaLauncher] or the Gradle daemon's Java installation.
 *
 * forbiddenapis is only loaded from [toolClasspath] in an isolated class loader: its jar also contains
 * `de.thetaphi.forbiddenapis.gradle` classes, which must not meet the compat plugin on the buildscript classpath.
 */
fun WorkerExecutor.forbiddenApisQueue(toolClasspath: FileCollection, javaLauncher: JavaLauncher?): WorkQueue =
    // Separate processes keep concurrent checks from sharing cached JAR handles for bundled signatures.
    processIsolation {
        classpath.from(toolClasspath)
        javaLauncher?.let {
            forkOptions.executable = it.executablePath.asFile.absolutePath
        }
    }
