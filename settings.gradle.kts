pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "DockLink"

include(
    ":app",
    ":wear",
    ":dock-control",
    ":dock-scrcpy",
    ":dock-stream",
    ":ui-icons",
    ":core-foundation",
    ":core-link",
    ":core-remote",
    ":core-controller",
    ":core-automation",
    ":data",
    ":engine-moonlight",
    ":engine-tailnet",
    ":engine-steam"
)
