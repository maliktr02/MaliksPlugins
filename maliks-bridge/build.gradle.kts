plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksBridge")
}

dependencies {
    compileOnly(project(":maliks-core:api"))
    compileOnly(libs.discordsrv)
}
