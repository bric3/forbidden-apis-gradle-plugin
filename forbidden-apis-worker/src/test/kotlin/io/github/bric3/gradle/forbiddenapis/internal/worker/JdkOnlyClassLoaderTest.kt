/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package io.github.bric3.gradle.forbiddenapis.internal.worker

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class JdkOnlyClassLoaderTest {
    private val loader = JdkOnlyClassLoader(ClassLoader.getSystemClassLoader())

    @Test
    fun `exposes JDK resources whatever the defining loader`() {
        assertThat(loader.getResource("java/lang/String.class")).isNotNull()
        // java.sql is defined to the platform loader, jdk.compiler to the application loader.
        assertThat(loader.getResource("java/sql/Connection.class")).isNotNull()
        assertThat(loader.getResource("com/sun/source/tree/Tree.class")).isNotNull()
    }

    @Test
    fun `hides classpath resources`() {
        assertThat(loader.getResource("org/assertj/core/api/Assertions.class")).isNull()
    }

    @Test
    fun `loads JDK classes only`() {
        assertThat(Class.forName("java.sql.Connection", false, loader).name).isEqualTo("java.sql.Connection")
        assertThat(Class.forName("com.sun.source.tree.Tree", false, loader).name).isEqualTo("com.sun.source.tree.Tree")
        assertThatThrownBy { Class.forName("org.assertj.core.api.Assertions", false, loader) }
            .isInstanceOf(ClassNotFoundException::class.java)
    }
}
