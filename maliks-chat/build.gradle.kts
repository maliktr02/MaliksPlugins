plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksChat")
}

dependencies {
    compileOnly(project(":maliks-core:api"))

    testImplementation(project(":maliks-core:common"))
    testImplementation(libs.hikari)
    testImplementation(libs.sqlite)
}
