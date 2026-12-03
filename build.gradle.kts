plugins {
    id("fabric-loom")
    id("com.github.gmazzo.buildconfig")
    java
}

val mod_version: String by project
val maven_group: String by project
val mod_name: String by project
val archives_base_name: String by project
val minecraft_version: String by project
val loader_version: String by project
val fabric_version: String by project
val catformat_version: String by project

version = mod_version
group = maven_group

buildConfig {
    packageName("$group.util")
    useJavaOutput()
    buildConfigField(String::class.java, "NAME", mod_name)
    buildConfigField(String::class.java, "VERSION", mod_version)
    buildConfigField(Boolean::class.java, "USING_GIT", false)
    buildConfigField(String::class.java, "HASH", "nogit")
    buildConfigField(String::class.java, "BRANCH", "nogit")
}

base {
    archivesName.set(archives_base_name)
}

repositories {
    mavenCentral()
    maven { url = uri("https://jitpack.io") }
}

loom {
    accessWidenerPath.set(file("src/main/resources/oyvey.accesswidener"))
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraft_version")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:$loader_version")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabric_version")
    include(implementation("com.github.cattyngmd.catformat:catformat-core:$catformat_version")!!)
    include(modImplementation("com.github.cattyngmd.catformat:catformat-fabric:$catformat_version")!!)
}

tasks.processResources {
    inputs.property("version", version)
    inputs.property("minecraft_version", minecraft_version)
    inputs.property("loader_version", loader_version)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") {
        expand(
            "version" to version,
            "minecraft_version" to minecraft_version,
            "loader_version" to loader_version
        )
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 21
    dependsOn("generateBuildConfig")
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}
