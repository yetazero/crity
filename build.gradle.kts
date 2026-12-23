import groovy.json.JsonSlurper

plugins {
    kotlin("jvm") version "2.4.10"
}

group = "yetazero"
version = (JsonSlurper().parse(file("src/main/resources/manifest.json")) as Map<*, *>)["Version"].toString()

repositories {
    mavenCentral()
    maven("https://maven.hytale.com/pre-release") {
        content { includeGroup("com.hypixel.hytale") }
    }
}

val hytaleServerJar = providers.gradleProperty("hytaleServerJar")
    .orElse(providers.environmentVariable("HYTALE_SERVER_JAR"))
val hytaleApi: Any = if (hytaleServerJar.isPresent) {
    val jar = file(hytaleServerJar.get())
    require(jar.isFile) { "Hytale server JAR does not exist: $jar" }
    files(jar)
} else {
    "com.hypixel.hytale:Server:0.9.0-pre.2"
}

dependencies {
    compileOnly(hytaleApi)
    testImplementation(hytaleApi)
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.jar {
    archiveBaseName.set("Crity")
    archiveVersion.set(project.version.toString())
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from({ configurations.runtimeClasspath.get().filter { it.isFile }.map { zipTree(it) } })
}

val checks = tasks.register<JavaExec>("checks") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.yetazero.crity.ChecksKt")
    jvmArgs("-ea", "--enable-native-access=ALL-UNNAMED")
}

tasks.register<JavaExec>("cover") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.yetazero.crity.CoverPicturesKt")
    jvmArgs("--enable-native-access=ALL-UNNAMED", "-Djava.awt.headless=true")
    args(providers.gradleProperty("hytaleFonts").getOrElse(""), layout.buildDirectory.dir("cover").get().asFile.path)
}

val serverCheck: SourceSet = sourceSets.create("serverCheck") {
    compileClasspath += sourceSets.main.get().output + configurations.compileClasspath.get()
}

tasks.register<Jar>("serverCheckJar") {
    archiveFileName.set("CrityServerCheck.jar")
    destinationDirectory.set(layout.buildDirectory.dir("serverCheck"))
    from(serverCheck.output)
    from("src/main/resources/Server/Item/Interactions/Crity/Crity_Wheel_Gate.json") {
        into("Server/Item/Interactions/Crity")
        rename { "Crity_Check_Gate.json" }
        filter { it.replace("ChangeActiveSlot", "CrityCheckSlot") }
    }
}

tasks.check {
    dependsOn(checks)
}

tasks.test {
    failOnNoDiscoveredTests.set(false)
}
