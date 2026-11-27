package buildlogic

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.process.CommandLineArgumentProvider

/**
 * System properties passed to functional tests, tracked as inputs of the test task.
 */
abstract class FunctionalTestProperties : CommandLineArgumentProvider {
    /** Directory holding the forbiddenapis jar, used by test builds as a `flatDir` repository. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val forbiddenApisRepository: ConfigurableFileCollection

    /** forbiddenapis version, other than the default one, declared by the version override tests. */
    @get:Input
    abstract val overrideForbiddenApisVersion: Property<String>

    /** Gradle versions the cross-version tests run against. */
    @get:Input
    abstract val gradleVersions: ListProperty<String>

    /** Optional Java 8 home, enables the tests running the checker on a Java 8 launcher. */
    @get:Input
    @get:Optional
    abstract val java8Home: Property<String>

    override fun asArguments(): Iterable<String> = buildList {
        add("-Dforbiddenapis.test.repository=${forbiddenApisRepository.singleFile.absolutePath}")
        add("-Dforbiddenapis.test.overrideVersion=${overrideForbiddenApisVersion.get()}")
        add("-Dforbiddenapis.test.gradleVersions=${gradleVersions.get().joinToString(",")}")
        java8Home.orNull?.let { add("-Dforbiddenapis.test.java8Home=$it") }
    }
}
