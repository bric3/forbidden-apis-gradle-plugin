# forbidden-apis Gradle plugins

[![Build](https://github.com/bric3/forbidden-apis-gradle-plugin/actions/workflows/build.yaml/badge.svg)](https://github.com/bric3/forbidden-apis-gradle-plugin/actions/workflows/build.yaml)

Gradle plugin running [forbiddenapis](https://github.com/policeman-tools/forbidden-apis), which checks bytecode for invocations of 
forbidden method, field and class signatures.

- `io.github.bric3.gradle.forbidden-apis` modern version of `de.thetaphi.forbiddenapis`. 
   It keeps the task, extension and property names of the upstream plugin, 
   with lazy properties. It is compatible with the configuration cache and the build cache. 

- `io.github.bric3.gradle.forbidden-apis-compat`, is a compatibility plugin to ease migration 
   from `de.thetaphi.forbiddenapis`, it exposes the exact types with the same shape (`de.thetaphi.forbiddenapis.gradle.*`) 
   but delegates execution to `io.github.bric3.gradle.forbidden-apis`.

Both require Gradle 9.0 or later.

> [!NOTE]
> Why a separate plugin? 
> 
> * The original forbidden-apis repo is still using `ant` as a build tool, which would be tricky to maintain, leading to more complexity.
> * The target Gradle version is old, 3.x, supporting new Gradle versions with providers would have required other upgrades first.
> It felt to me too much of a hassle to contribute there. Even for a small jar exec wrapper.

## Usage

```Gradle Kotlin DSL
plugins {
    java
    id("io.github.bric3.gradle.forbidden-apis") version "0.1.0"
}

repositories {
    mavenCentral()
}

forbiddenApis {
    bundledSignatures.addAll("jdk-unsafe", "jdk-deprecated")
    signaturesFiles.from("config/forbidden-signatures.txt")
}

tasks.forbiddenApisMain {
    bundledSignatures.add("jdk-system-out")
}
```

The plugin registers a `forbiddenApis<SourceSet>` task per source set, 
and a `forbiddenApis` task running them as part of `check`.

The `forbiddenApis` extension holds the defaults of every `CheckForbiddenApis` task. 
A task collection uses with the extension values by convention, using `add()` extends them, `set()` replaces them.

Each task writes the warnings and errors of forbiddenapis to `build/reports/forbiddenApis/<task>.txt`. 
Tasks are `UP-TO-DATE` when their inputs are unchanged, and are cacheable, except when they use 
`signaturesURLs`, whose contents are not tracked.

### forbiddenapis version

forbiddenapis is resolved from the project repositories, by default in the version the plugin was built with. 
To use a different version, declare a dependency in the `forbiddenApis` configuration:

```kotlin
dependencies {
    forbiddenApis("de.thetaphi:forbiddenapis:3.11")
}
```

### JVM running the checks

The checks run in the Gradle daemon, at least Java 17 since Gradle 9. 
Since forbiddenapis reads JDK classes from the JVM running the checks, it means that code 
targeting an older Java version may reference JDK classes removed since then, e.g. `javax.xml.bind` in Java 8,
and will be reported as missing. It's possible to override the launcher (min is Java 8):

```kotlin
forbiddenApis {
    javaLauncher = javaToolchains.launcherFor(java.toolchain)
}
```

### Differences with the upstream plugin

- Properties are lazy: append with `add()`, `addAll()` or `from()`. Before Gradle 10 (gradle/gradle#23637), 
  `+=` operator only works on file collections in the Kotlin DSL.
- Extension defaults apply to every `CheckForbiddenApis` task, not only to the source set tasks.
- `targetCompatibility` defaults to the `--release` of the source set compilation, then to `java.targetCompatibility`.

## Migrating from the upstream plugin

The compatibility plugin keeps upstream build scripts working, including `bundledSignatures += 'jdk-system-out'` 
and the convention mapping between the extension and the source set tasks. Replace the upstream plugin id:

```groovy
plugins {
    id 'io.github.bric3.gradle.forbidden-apis-compat' version '0.1.0'
}
```

The whole compatibility API is deprecated to suggest moving to supported plugin. Each deprecation should point to its 
replacement in the main plugin, usually the lazy property with the same name.

> [!WARNING]
> The compatibility plugin and the original `de.thetaphi.forbiddenapis` plugin cannot be applied to the same project.

## Building

```shell
./gradlew build
```

`build` runs the unit tests and the TestKit functional tests, on Gradle 9.0.0 and on the current version. 
Gradle needs a  Java 8 toolchain to exercise running forbiddenapis on that JDK. 

If needed, use the property below to select a specific Java 8 installation.

```shell
./gradlew build -Pforbiddenapis.test.java8Home=/path/to/jdk8
```

## License

[Mozilla Public License 2.0](LICENSE).
