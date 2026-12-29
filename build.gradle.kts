plugins {
    java
    id("net.neoforged.moddev") version "2.0.74"
    id("me.modmuss50.mod-publish-plugin") version "2.2.0"
}

group = "com.gabinx.chunkrest"
version = property("mod_version").toString()
base { archivesName.set("chunkrest") }
java { toolchain.languageVersion.set(JavaLanguageVersion.of(21)) }

// A second jar, never in the pack: commands that make players come and go on a test server.
val e2e = sourceSets.create("e2e") {
    compileClasspath += sourceSets.main.get().compileClasspath
}

neoForge {
    version = "21.1.264"
    mods { create("chunkrest") { sourceSet(sourceSets.main.get()) } }
}

tasks.register<Jar>("e2eJar") {
    archiveClassifier.set("e2e")
    from(e2e.output)
}
tasks.assemble { dependsOn("e2eJar") }

tasks.processResources {
    val v = project.version.toString()
    inputs.property("version", v)
    filesMatching("META-INF/neoforge.mods.toml") { expand("version" to v) }
}

// Run by .github/workflows/release.yml. With -PdryRun nothing is sent: the files go to build/publishMods.
publishMods {
    file = tasks.jar.flatMap { it.archiveFile }
    type = STABLE
    modLoaders.add("neoforge")
    displayName = "Chunk Rest ${project.version}"
    changelog = rootProject.file("CHANGELOG.md").readText().substringBefore("\n---\n").trim()
    dryRun = providers.gradleProperty("dryRun").isPresent

    val game = property("minecraft_version").toString()
    property("modrinth_project_id").toString().takeIf { it.isNotBlank() }?.let { id ->
        modrinth {
            accessToken = providers.environmentVariable("MODRINTH_TOKEN")
            projectId = id
            minecraftVersions.add(game)
            optional { slug = "open-parties-and-claims" }
            optional { slug = "custom-machinery" }
        }
    }
    property("curseforge_project_id").toString().takeIf { it.isNotBlank() }?.let { id ->
        curseforge {
            accessToken = providers.environmentVariable("CURSEFORGE_TOKEN")
            projectId = id
            minecraftVersions.add(game)
            server = true
            optional { slug = "ftb-chunks-forge" }
            optional { slug = "ftb-teams-forge" }
            optional { slug = "open-parties-and-claims" }
            optional { slug = "custom-machinery" }
        }
    }
}
