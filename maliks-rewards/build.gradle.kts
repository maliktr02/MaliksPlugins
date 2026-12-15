plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksRewards")
}

dependencies {
    compileOnly(project(":maliks-core:api"))

    compileOnly(libs.vault.api) {
        exclude(group = "org.bukkit", module = "bukkit")
        exclude(group = "org.bukkit", module = "bukkit-api")
    }
    compileOnly(libs.placeholderapi) {
        exclude(group = "org.bukkit", module = "bukkit")
        exclude(group = "org.spigotmc", module = "spigot-api")
    }

    testImplementation(project(":maliks-core:common"))
    testImplementation(libs.hikari)
    testImplementation(libs.sqlite)
}
