plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksOpt")
}

dependencies {
    compileOnly(project(":maliks-core:api"))

    testImplementation(project(":maliks-core:common"))
}
