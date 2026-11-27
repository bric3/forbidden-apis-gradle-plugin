/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis.internal.worker

import java.io.File
import java.net.URI
import java.net.URL

/**
 * Parent of the class loader that serves the checked classes and their classpath to forbiddenapis.
 *
 * forbiddenapis reads JDK bytecode through that class loader. The system class loader of the Gradle
 * daemon or worker process also serves Gradle's own jars, which must not satisfy lookups from the
 * checked code. This loader only exposes what the JDK provides: the `jrt:` image (Java 9+) and files
 * under `java.home` (Java 8). The platform class loader alone would hide JDK modules defined to the
 * application class loader, such as `jdk.compiler`.
 */
class JdkOnlyClassLoader(private val system: ClassLoader) : ClassLoader(null) {
    private val javaHome = File(System.getProperty("java.home")).canonicalPath

    override fun findResource(name: String): URL? = system.getResource(name)?.takeIf { isJdkResource(it) }

    override fun findClass(name: String): Class<*> {
        if (findResource(name.replace('.', '/') + ".class") == null) {
            throw ClassNotFoundException(name)
        }
        return system.loadClass(name)
    }

    private fun isJdkResource(url: URL): Boolean = when (url.protocol) {
        "jrt" -> true
        "file" -> isUnderJavaHome(url.toURI())
        "jar" -> isUnderJavaHome(URI.create(url.file.substringBefore("!/")))
        else -> false
    }

    private fun isUnderJavaHome(uri: URI): Boolean =
        uri.scheme == "file" && File(uri).canonicalPath.startsWith(javaHome + File.separator)
}
