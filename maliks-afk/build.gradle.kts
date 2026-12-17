plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksAFK")
}

dependencies {
    compileOnly(project(":maliks-core:api"))
}
