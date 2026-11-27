/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis.internal.worker

import de.thetaphi.forbiddenapis.Logger
import java.io.File

/**
 * Forwards forbiddenapis messages to Gradle logging and records warnings and errors for the report.
 */
internal class RecordingLogger(private val delegate: org.gradle.api.logging.Logger) : Logger {
    private val reported = ArrayList<String>()

    override fun error(msg: String) {
        delegate.error(msg)
        reported.add(msg)
    }

    override fun warn(msg: String) {
        delegate.warn(msg)
        reported.add(msg)
    }

    override fun info(msg: String) = delegate.info(msg)

    override fun debug(msg: String) = delegate.debug(msg)

    fun writeReport(file: File) {
        file.writeText(reported.joinToString(separator = "") { it + "\n" })
    }
}
