plugins {
    id("maliks.paper-plugin")
}

base {
    archivesName.set("MaliksCore")
}

dependencies {
    implementation(project(":maliks-core:api"))
    implementation(project(":maliks-core:common"))

    implementation(libs.hikari)
    implementation(libs.caffeine)
    implementation(libs.mariadb)
    implementation(libs.postgresql)
}

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    relocate("com.zaxxer.hikari", "dev.maliks.core.libs.hikari")
    relocate("com.github.benmanes.caffeine", "dev.maliks.core.libs.caffeine")
}
