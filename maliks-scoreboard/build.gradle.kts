plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksScoreboard")
}

dependencies {
    compileOnly(project(":maliks-core:api"))
    compileOnly(libs.vault.api) {
        exclude(group = "org.bukkit", module = "bukkit")
        exclude(group = "org.bukkit", module = "bukkit-api")
    }

    testImplementation(project(":maliks-core:common"))
}
