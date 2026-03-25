plugins {
    kotlin("jvm") version "2.3.10"
    kotlin("plugin.serialization") version "2.3.10"
}

group = "deepresearch"
version = "1.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

dependencies {
    // Koog framework — single dependency pulls in core + features
    implementation("ai.koog:koog-agents:0.7.0")

    // HTTP client for Tavily API
    implementation(platform("io.ktor:ktor-bom:3.1.1"))
    implementation("io.ktor:ktor-client-cio")
    implementation("io.ktor:ktor-client-content-negotiation")
    implementation("io.ktor:ktor-serialization-kotlinx-json")

    // Kotlin libraries
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.2")

    // Logging
    implementation("ch.qos.logback:logback-classic:1.5.13")
    implementation("io.github.oshai:kotlin-logging-jvm:7.0.3")
}

// Create a run task for each article part
fun registerRunTask(name: String, mainClass: String) = tasks.register<JavaExec>(name) {
    doFirst {
        standardInput = System.`in`
        standardOutput = System.out
    }
    this.mainClass.set(mainClass)
    classpath = sourceSets["main"].runtimeClasspath
    // Pass Gradle properties as system properties so Kotlin code can read them
    project.properties.forEach { (key, value) ->
        if (value is String) systemProperty(key, value)
    }
}

registerRunTask("runPart1", "deepresearch.part1.Part1MainKt")
registerRunTask("runPart2", "deepresearch.part2.Part2MainKt")
registerRunTask("runPart3", "deepresearch.part3.Part3MainKt")
registerRunTask("runPart4", "deepresearch.part4.Part4MainKt")
registerRunTask("runPart5", "deepresearch.part5.Part5MainKt")
