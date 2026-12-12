plugins {
    id("maliks.java")
    `maven-publish`
}

base {
    archivesName.set("MaliksCore-API")
}

dependencies {
    compileOnly(libs.paper.api)
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "maliks-core-api"
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/maliktr02/MaliksPlugins")
            credentials {
                username = System.getenv("GITHUB_ACTOR")
                password = System.getenv("GITHUB_TOKEN")
            }
        }
    }
}
