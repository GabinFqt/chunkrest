plugins {
    java
    id("net.neoforged.moddev") version "2.0.74"
}

group = "com.gabinx.chunkrest"
version = "1.2"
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
