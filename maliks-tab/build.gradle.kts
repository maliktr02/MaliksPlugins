plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksTab")
}

dependencies {
    compileOnly(project(":maliks-core:api"))
}
