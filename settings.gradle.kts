pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "grand-tap"
include(":app")

// Points git at the versioned hooks, so a fresh clone has them after its first build.
if (File(rootDir, ".git").exists() && System.getenv("CI") == null) {
    val install =
        providers.exec {
            commandLine("git", "config", "core.hooksPath", ".githooks")
            workingDir = rootDir
            isIgnoreExitValue = true
        }
    if (install.result.get().exitValue != 0) {
        logger.warn("Could not point core.hooksPath at .githooks: ${install.standardError.asText.get().trim()}")
    }
}
