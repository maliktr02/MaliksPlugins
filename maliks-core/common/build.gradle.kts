plugins {
    id("maliks.java")
}

base {
    archivesName.set("MaliksCore-Common")
}

dependencies {
    api(project(":maliks-core:api"))

    compileOnly(libs.paper.api)

    implementation(libs.hikari)

    testImplementation(libs.sqlite)
    testImplementation(libs.assertj)
}
