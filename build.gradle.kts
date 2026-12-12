plugins {
    base
}

allprojects {
    group = property("group") as String
    version = property("version") as String
}

tasks.register("printVersion") {
    doLast {
        println(project.version)
    }
}
