import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.zip.ZipFile
import org.apache.tools.ant.filters.ReplaceTokens
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("maliks.java")
    id("com.gradleup.shadow")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    "compileOnly"(libs.findLibrary("paper-api").get())
    "testImplementation"(libs.findLibrary("paper-api").get())
}

tasks.processResources {
    val tokens = mapOf("version" to project.version.toString())
    inputs.properties(tokens)
    filesMatching("plugin.yml") {
        filter<ReplaceTokens>("tokens" to tokens)
    }
}

tasks.jar {
    archiveClassifier.set("plain")
}

tasks.named<ShadowJar>("shadowJar") {
    archiveClassifier.set("")
    mergeServiceFiles()
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    // Paper'ın plugin remapper'ı yinelenen girdileri reddediyor; lisans/imza
    // dosyalarını tek kopyaya indirmek yerine tamamen çıkarıyoruz.
    exclude(
        "META-INF/LICENSE",
        "META-INF/LICENSE.txt",
        "META-INF/LICENSE.md",
        "META-INF/NOTICE",
        "META-INF/NOTICE.txt",
        "META-INF/NOTICE.md",
        "META-INF/DEPENDENCIES",
        "META-INF/INDEX.LIST",
        "META-INF/*.SF",
        "META-INF/*.DSA",
        "META-INF/*.RSA",
        "META-INF/maven/**",
        "META-INF/versions/**/module-info.class",
        "module-info.class"
    )
    destinationDirectory.set(layout.buildDirectory.dir("libs"))
}

val verifyShadedJar = tasks.register("verifyShadedJar") {
    group = "verification"
    description = "Gölgelenmiş JAR'da yinelenen girdi olmadığını doğrular."
    val shadedJar = tasks.named<ShadowJar>("shadowJar").flatMap { it.archiveFile }
    inputs.file(shadedJar)
    doLast {
        val seen = mutableSetOf<String>()
        val duplicates = sortedSetOf<String>()
        ZipFile(shadedJar.get().asFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) {
                    continue
                }
                if (!seen.add(entry.name)) {
                    duplicates.add(entry.name)
                }
            }
        }
        if (duplicates.isNotEmpty()) {
            throw GradleException("Gölgelenmiş JAR yinelenen girdiler içeriyor: " + duplicates.joinToString(", "))
        }
    }
}

tasks.named("check") {
    dependsOn(verifyShadedJar)
}

tasks.named("build") {
    dependsOn("shadowJar")
}

tasks.named<Jar>("sourcesJar") {
    // sourcesJar, plugin.yml filtresini tekrar uygulamasın
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
