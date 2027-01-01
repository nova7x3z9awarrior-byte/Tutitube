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
    maven { url = uri("https://jitpack.io") }
  }
}

rootProject.name = "NewTube"

include(":app")

// Part 1: Foundation & Shared Modules
include(
  ":filepicker-lib",
  ":doubletapplayerview-media3",
  ":slidableactivity",
  ":sabr-media3",
)

val sharedModulesRoot = file("SharedModules")
gradle.extensions.extraProperties["sharedModulesRoot"] = sharedModulesRoot
gradle.extensions.extraProperties["sharedModulesConstants"] = file("SharedModules/constants.gradle")

include(":sharedutils", ":sharedtests", ":appupdatechecker2", ":j2v8")
project(":sharedutils").projectDir = File(sharedModulesRoot, "sharedutils")
project(":sharedtests").projectDir = File(sharedModulesRoot, "sharedtests")
project(":appupdatechecker2").projectDir = File(sharedModulesRoot, "appupdatechecker2")
project(":j2v8").projectDir = File(sharedModulesRoot, "j2v8")

// Part 2: SmartTube Core Engine (MediaServiceCore)
val mediaServiceCoreRoot = file("MediaServiceCore")
include(":mediaserviceinterfaces", ":youtubeapi")
project(":mediaserviceinterfaces").projectDir = File(mediaServiceCoreRoot, "mediaserviceinterfaces")
project(":youtubeapi").projectDir = File(mediaServiceCoreRoot, "youtubeapi")

// Part 3: Player, Foreground Media3 Service, Downloads, PiP & TV Remote Pairing
include(":player-services")
