plugins {
    id("java-library")
    id("maven-publish")
    alias(libs.plugins.loom)
}

val buildNumber = System.getenv("BUILD_NUMBER") ?: "NO-CI"

group = "com.bergerkiller.bukkit"
version = "2.0.0"

base {
    archivesName.set("SignLink-Fabric")
}

repositories {
    mavenCentral()
    maven("https://maven.nucleoid.xyz/") {
        name = "Nucleoid"
        content { includeGroup("eu.pb4") }
    }
}

// The jar of TrainCarts also has BKCommonLib and the Bukkit-compatible API in it
val trainCarts = gradle.includedBuild("TrainCarts-Fabric")
val trainCartsJar = files(trainCarts.projectDir.resolve("build/libs/TrainCarts-Fabric-2.0.6-SNAPSHOT.jar")) {
    builtBy(trainCarts.task(":jar"))
}

dependencies {
    minecraft(libs.minecraft)
    implementation(libs.fabric.loader)
    implementation(libs.fabric.api)
    implementation(trainCartsJar)

    // Optional integration with the Placeholder API mod
    compileOnly(libs.placeholder.api) { isTransitive = false }
    localRuntime(libs.placeholder.api) { isTransitive = false }

    testImplementation(libs.junit)
    testImplementation(libs.fabric.loader.junit)
    testRuntimeOnly(libs.junit.vintage)
    testRuntimeOnly(libs.junit.platform.launcher)
}

java {
    withSourcesJar()
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

loom {
    mods {
        create("signlink") {
            sourceSet(sourceSets.main.get())
        }
    }
}

// Tests that run on an actual (GameTest) server, in src/gametest. Run using the runGameTest task.
fabricApi {
    configureTests {
        createSourceSet = true
        modId = "signlink-gametest"
        enableGameTests = true
        enableClientGameTests = false
    }
}

// Runs the same tests using the jars that are released, on a regular Fabric server
val gametestJar = tasks.register<Jar>("gametestJar") {
    archiveClassifier.set("gametest")
    destinationDirectory.set(layout.buildDirectory.dir("gametest"))
    from(sourceSets.named("gametest").map { it.output })
}
val productionTestMods: Configuration = configurations.create("productionTestMods") {
    isTransitive = false
}
dependencies {
    productionTestMods(libs.fabric.api)
    productionTestMods(libs.placeholder.api)
    productionTestMods(fabricApi.module("fabric-gametest-api-v1", libs.versions.fabric.api.get()))
}
tasks.register<net.fabricmc.loom.task.prod.ServerProductionRunTask>("productionGameTest") {
    mods.from(tasks.jar, trainCartsJar, gametestJar, productionTestMods)
    installerVersion.set(libs.versions.fabric.installer)
    runDir.set(layout.buildDirectory.dir("run/productionGameTest"))
    jvmArgs.add("-Dfabric-api.gametest")
    outputs.upToDateWhen { false }
}

// Variables of a previous run must not be loaded again
listOf("runGameTest" to "run/gameTest", "productionGameTest" to "run/productionGameTest").forEach { (name, dir) ->
    val previous = listOf("config/SignLink", "world").map { layout.buildDirectory.dir("$dir/$it").get().asFile }
    tasks.matching { it.name == name }.configureEach {
        doFirst { previous.forEach { it.deleteRecursively() } }
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
        options.compilerArgs.addAll(listOf("-Xlint:none", "-Xmaxerrs", "2000"))
    }

    test {
        useJUnitPlatform()

        // JUnit 4 must be loaded by the same class loader as the engine that runs the tests
        val junit = sourceSets.test.get().runtimeClasspath.filter { it.name.startsWith("junit-4") || it.name.startsWith("hamcrest") }
        jvmArgumentProviders.add(CommandLineArgumentProvider { listOf("-Dfabric.side=server", "-Dfabric.systemLibraries=${junit.asPath}") })
    }

    processResources {
        val properties = mapOf(
            "version" to version,
            "build" to buildNumber
        )
        inputs.properties(properties)
        filesMatching(listOf("*.yml", "fabric.mod.json")) {
            expand(properties)
        }
    }

    jar {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }
}
