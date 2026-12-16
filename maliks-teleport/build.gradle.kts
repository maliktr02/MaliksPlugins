plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksTeleport")
}

dependencies {
    compileOnly(project(":maliks-core:api"))

    testImplementation(project(":maliks-core:common"))
    testImplementation(libs.hikari)
    testImplementation(libs.sqlite)
}
