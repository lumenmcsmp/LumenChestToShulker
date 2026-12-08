plugins {
    id("net.fabricmc.fabric-loom") version "1.14-SNAPSHOT"
    `maven-publish`
}

group = "dev.lumenmc"
version = "${property("mod.version")}+${property("deps.minecraft")}"
base.archivesName = "lumenchesttoshulker"

repositories {
    mavenCentral()
    maven("https://api.modrinth.com/maven") {
        content { includeGroup("maven.modrinth") }
    }
    maven("https://maven.terraformersmc.com/releases/") {
        content { includeGroupAndSubgroups("com.terraformersmc") }
    }
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    minecraft("com.mojang:minecraft:${property("deps.minecraft")}")
    implementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    compileOnly("com.terraformersmc:modmenu:${property("deps.modmenu")}")
    // LumenUI: shared GUI library (client only). Release jar in libs/, not committed; see README.
    compileOnly(files("libs/lumenui-${property("deps.lumenui")}+${property("deps.minecraft")}.jar"))
    localRuntime(files("libs/lumenui-${property("deps.lumenui")}+${property("deps.minecraft")}.jar"))

    // LumenBackpacks: OPTIONAL. Only its server API is used (job/BackpackBins, loaded only when the mod is present).
    // Release jar in libs/, not committed; see README.
    compileOnly(files("libs/lumenbackpacks-${property("deps.lumenbackpacks")}+${property("deps.minecraft")}.jar"))
    localRuntime(files("libs/lumenbackpacks-${property("deps.lumenbackpacks")}+${property("deps.minecraft")}.jar"))

    // Dev-only companions so the test runs mirror a real setup (Easy Shulker Boxes on client + server).
    localRuntime("maven.modrinth:easy-shulker-boxes:${property("deps.esb")}")
    localRuntime("maven.modrinth:puzzles-lib:${property("deps.puzzleslib")}")
    localRuntime("maven.modrinth:forge-config-api-port:${property("deps.fcap")}")
}

// The server test builds a real backpack, so its source set needs the API jar too.
configurations.matching { it.name == "gametestCompileOnly" }.configureEach {
    project.dependencies.add(name, project.files("libs/lumenbackpacks-${property("deps.lumenbackpacks")}+${property("deps.minecraft")}.jar"))
}

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "lumenchesttoshulker-gametest"
        enableGameTests = false
        enableClientGameTests = true
        eula = true
        clearRunDirectory = true
    }
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.test { useJUnitPlatform() }

loom {
    runs {
        create("serverTest") {
            server()
            name = "Server stress test"
            runDir = "build/servertest-run"
            source(sourceSets["gametest"])
            property("lumenchesttoshulker.servertest", "true")
            ideConfigGenerated(false)
        }
    }
}

// Headless dedicated-server stress test: 400+ chests, Easy Shulker Boxes loaded, exits non-zero on failure.
tasks.register("prepareServerTest") {
    val dir = layout.buildDirectory.dir("servertest-run")
    doFirst {
        val d = dir.get().asFile
        d.mkdirs()
        File(d, "eula.txt").writeText("eula=true\n")
        File(d, "server.properties").writeText(
            "online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\nview-distance=4\n" +
            "simulation-distance=4\nspawn-monsters=false\nspawn-animals=false\ngenerate-structures=false\n" +
            "level-name=world\nmax-tick-time=-1\nserver-port=${findProperty("servertest.port") ?: 25816}\n")
        File(d, "world").deleteRecursively()
    }
}
tasks.matching { it.name == "runServerTest" }.configureEach { dependsOn("prepareServerTest") }
