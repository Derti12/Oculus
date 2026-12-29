plugins {
    id("java-library")
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.24"
    id("xyz.jpenilla.run-paper") version "3.2.0"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val withStormCore = file("StormCorePlugin/settings.gradle.kts").exists() // as in settings.gradle.kts

/** The jar of the included build; it is made when something needs it. */
val stormCore = configurations.create("stormCore") {
    isCanBeConsumed = false
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
    }
}

dependencies {
    if (withStormCore) {
        stormCore("me.stormgrizli:StormCorePlugin")
    }

    // Pinned build for reproducible compilation; bump deliberately after checking the changelog.
    // The dev bundle adds server internals to the API; only PacketMarkerSender and CameraPackets use them.
    paperweight.paperDevBundle("26.3.build.278-stable")

    // Tests only check bundled resources (YAML structure, MiniMessage syntax); no server needed.
    testImplementation("io.papermc.paper:paper-api:26.3.build.278-stable")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.xerial:sqlite-jdbc:3.49.1.0") // the server brings the same one
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

// Drawn by tools/PackGenerator.java. Timestamps are left out so the same pack keeps the same hash
// and players do not download it again after every build.
val resourcePack = tasks.register<Zip>("resourcePack") {
    from("resourcepack")
    archiveFileName = "Oculus-ResourcePack.zip"
    destinationDirectory = layout.buildDirectory.dir("libs")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

val apiVersion = "2"

// What other plugins compile against; on the server the classes come from Oculus itself.
val apiJar = tasks.register<Jar>("apiJar") {
    archiveFileName = "oculus-api-$apiVersion.jar"
    from(sourceSets.main.get().output) { include("derti/oculus/api/**") }
    includeEmptyDirs = false
}

// StormCorePlugin compiles against this one, so both always fit together.
configurations.create("oculusApi") {
    isCanBeResolved = false
    outgoing.artifact(apiJar)
}

val apiSourcesJar = tasks.register<Jar>("apiSourcesJar") {
    archiveFileName = "oculus-api-$apiVersion-sources.jar"
    from(sourceSets.main.get().java) { include("derti/oculus/api/**") }
    includeEmptyDirs = false
}

tasks {
    assemble {
        dependsOn(apiJar, apiSourcesJar)
    }

    jar {
        from(resourcePack) {
            rename { "oculus-pack.zip" }
        }
    }

    compileJava {
        options.encoding = "UTF-8"
        options.release = 25
        options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
    }

    processResources {
        filteringCharset = "UTF-8"
        val props = mapOf("version" to version)
        inputs.properties(props)
        filesMatching("plugin.yml") {
            expand(props)
        }
    }

    test {
        useJUnitPlatform()
        inputs.dir("resourcepack") // the tests measure its pictures
    }

    // A folder of its own: Sync deletes everything else in it, so jars of old versions do not stay.
    register<Sync>("buildAll") {
        group = "build"
        description = "Builds Oculus and, if it is there, StormCorePlugin, and puts both jars into build/plugins."
        from(jar, stormCore)
        into(layout.buildDirectory.dir("plugins"))
        dependsOn("build")
        if (withStormCore) {
            dependsOn(gradle.includedBuild("StormCorePlugin").task(":build"))
        }
    }

    runServer { // with StormCorePlugin, if it is there
        pluginJars.from(stormCore)
        minecraftVersion("26.3")
        jvmArgs("-Xms2G", "-Xmx2G")
    }
}
