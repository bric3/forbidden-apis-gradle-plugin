// Checks the MPL-2.0 header of the source files; `applyLicenses` adds or updates them.
plugins {
    id("dev.yumi.gradle.licenser")
}

license {
    rule(isolated.rootProject.projectDirectory.file("gradle/license-header.txt").asFile)
    // The licenser has no comment handler for properties files.
    exclude("**/*.properties")
}
