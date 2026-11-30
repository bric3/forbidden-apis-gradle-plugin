pluginManagement {
    includeBuild("build-logic")
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("com.javiersc.semver") version "0.9.0"
}

// The version comes from the `v` prefixed git tags, see RELEASING.md.
semver {
    tagPrefix = "v"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "forbidden-apis-gradle-plugin"

include(
    "forbidden-apis-worker",
    "forbidden-apis-plugin",
    "forbidden-apis-compat-plugin",
)
