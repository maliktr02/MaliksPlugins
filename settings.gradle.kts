pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/") {
            name = "papermc"
        }
        maven("https://jitpack.io") {
            name = "jitpack"
        }
        maven("https://repo.extendedclip.com/content/repositories/placeholderapi/") {
            name = "placeholderapi"
        }
        maven("https://nexus.scarsz.me/content/groups/public/") {
            name = "discordsrv"
        }
    }
}

rootProject.name = "MaliksPlugins"

include(":maliks-core:api")
include(":maliks-core:common")
include(":maliks-core:plugin")
include(":maliks-eco")
include(":maliks-rewards")
include(":maliks-perms")
include(":maliks-teleport")
include(":maliks-kits")
include(":maliks-audit")
include(":maliks-stats")
include(":maliks-chat")
include(":maliks-scoreboard")
include(":maliks-afk")
include(":maliks-jobs")
include(":maliks-mail")
include(":maliks-auction")
include(":maliks-backpack")
include(":maliks-tab")
include(":maliks-shop")
include(":maliks-npc")
include(":maliks-bridge")
include(":maliks-moderation")
include(":maliks-opt")
include(":maliks-ac")
