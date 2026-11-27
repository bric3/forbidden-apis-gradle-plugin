/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis.internal

import org.gradle.api.JavaVersion

/**
 * Version expanding bundled JDK signatures, as upstream: the major version before Java 11 (e.g. `8`), the version name after.
 */
fun JavaVersion.forbiddenApisTargetVersion(): String = if (isJava11Compatible) toString() else majorVersion
