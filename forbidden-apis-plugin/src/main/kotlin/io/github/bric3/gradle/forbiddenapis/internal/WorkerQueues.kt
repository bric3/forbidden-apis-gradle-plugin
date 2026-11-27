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
 * Creates the queue running `ForbiddenApisWorkAction`: in the daemon, or in a worker process on [javaLauncher].
 *
 * forbiddenapis is only loaded from [toolClasspath] in an isolated class loader: its jar also contains
 * `de.thetaphi.forbiddenapis.gradle` classes, which must not meet the compat plugin on the buildscript classpath.
 */
fun WorkerExecutor.forbiddenApisQueue(toolClasspath: FileCollection, javaLauncher: JavaLauncher?): WorkQueue =
    if (javaLauncher == null) {
        classLoaderIsolation {
            classpath.from(toolClasspath)
        }
    } else {
        processIsolation {
            classpath.from(toolClasspath)
            forkOptions.executable = javaLauncher.executablePath.asFile.absolutePath
        }
    }
