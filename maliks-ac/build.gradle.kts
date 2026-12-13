plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksAC")
}

dependencies {
    compileOnly(project(":maliks-core:api"))

    testImplementation(project(":maliks-core:api"))
}
