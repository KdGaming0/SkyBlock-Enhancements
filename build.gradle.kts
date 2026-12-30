plugins {
    id("dev.kikugie.loom-back-compat")
    id("me.modmuss50.mod-publish-plugin")
}

// DO NOT set group = ...!
version = "${property("mod.version")}+${sc.current.version}"
base.archivesName = property("mod.id") as String

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    else -> JavaVersion.VERSION_21
}

// This can be used for publishing on Modrinth and Curseforge
val compatibleVersions: List<String> = sc.properties.rawOrNull("mod", "mc_releases")
    ?.asList().orEmpty().map { it.toString() }

repositories {
    mavenCentral()

    fun strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
        forRepository { maven(url) { name = alias } }
        filter { groups.forEach(::includeGroup) }
    }

    strictMaven("https://api.modrinth.com/maven", "Modrinth", "maven.modrinth")
    strictMaven("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1", "DevAuth", "me.djtheredstoner")
    strictMaven("https://maven.azureaaron.net/releases", "AzureAaron Maven", "net.azureaaron")
    strictMaven("https://repo.polyfrost.org/releases", "Polyfrost", "org.polyfrost.oneconfig")
    strictMaven("https://maven.kdhub.dev/releases", "KdHub", "com.github.kdgaming0")
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    loomx.applyMojangMappings()
    modImplementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")

    modImplementation("maven.modrinth:midnightlib:${property("deps.midnightlib_version")}")
    include("maven.modrinth:midnightlib:${property("deps.midnightlib_version")}")

    modImplementation("com.github.kdgaming0:enhanced-ui-fabric:${property("deps.enhanced_ui_version")}")
    include("com.github.kdgaming0:enhanced-ui-fabric:${property("deps.enhanced_ui_version")}")

    modImplementation("net.azureaaron:hm-api:${property("deps.hm_api_version")}")
    include("net.azureaaron:hm-api:${property("deps.hm_api_version")}")

    compileOnly("org.polyfrost.oneconfig:mod-toggles:${property("deps.oneconfig_toggles")}")

    sc.properties.rawOrNull("deps", "rpc_version")?.toString()?.takeIf(String::isNotBlank)?.let {
        modRuntimeOnly("maven.modrinth:resourcepackcached:$it")
    }
    modRuntimeOnly("me.djtheredstoner:DevAuth-fabric:${property("deps.devauth_version")}")
    modCompileOnly("maven.modrinth:modmenu:${property("deps.modmenu_version")}")
    modRuntimeOnly("maven.modrinth:modmenu:${property("deps.modmenu_version")}")

    testImplementation(platform("org.junit:junit-bom:5.14.5"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val shaderRuntimeMods = configurations.create("shaderRuntimeMods") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

dependencies {
    shaderRuntimeMods("maven.modrinth:sodium:${property("deps.sodium_version")}")
    shaderRuntimeMods("maven.modrinth:iris:${property("deps.iris_version")}")
}

val shaderModsDir = layout.buildDirectory.dir("shader-mods")
val syncShaderMods = tasks.register<Sync>("syncShaderMods") {
    from(shaderRuntimeMods)
    into(shaderModsDir)
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")

    decompilerOptions.named("vineflower") {
        options.put("mark-corresponding-synthetics", "1") // Adds names to lambdas - useful for mixins
    }

    runConfigs {
        create("clientShaders") {
            client()
            configName = "Minecraft Client (Shaders)"
            vmArgs("-Dfabric.addMods=${shaderModsDir.get().asFile.absolutePath}")
        }
        all {
            ideConfigGenerated(true)
            vmArgs("-Dmixin.debug.export=true") // Exports transformed classes for debugging
            runDir = "../../run" // Shares the run directory between versions
        }
    }
}

tasks.matching { it.name == "runClientShaders" }.configureEach {
    dependsOn(syncShaderMods)
}

java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava

    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    withType<JavaCompile>().configureEach {
        options.debugOptions.debugLevel = "source,lines"
    }

    processResources {
        fun MutableMap<String, String>.register(key: String, property: String) {
            val value: String = sc.properties[property]
            inputs.property(key, value)
            set(key, value)
        }

        val props = buildMap {
            register("id", "mod.id")
            register("name", "mod.name")
            register("version", "mod.version")
            register("minecraft", "mod.mc_compat")
            register("fabric_api", "deps.fabric_api")
            register("fabricloader", "deps.fabric_loader")
            register("enhanced_ui", "deps.enhanced_ui_version")
            put("java", "JAVA_${requiredJava.majorVersion}")
        }

        inputs.property("java", "JAVA_${requiredJava.majorVersion}")
        exclude("**/*~") // Image editor backups
        filesMatching(listOf("fabric.mod.json", "*.mixins.json")) { expand(props) }

        doLast {
            val slurper = groovy.json.JsonSlurper()
            destinationDir.walkTopDown()
                .filter { it.isFile && it.extension == "json" }
                .forEach { jsonFile ->
                    val parsed = slurper.parse(jsonFile)
                    jsonFile.writeText(groovy.json.JsonOutput.toJson(parsed), Charsets.UTF_8)
                }
        }
    }

    val modId = property("mod.id") as String
    jar {
        includeEmptyDirs = false
        from(rootProject.file("LICENSE")) {
            rename { fileName -> "${fileName}_$modId" }
        }
    }

    // Builds the version into a shared folder in `build/libs/${mod version}/`
    register<Copy>("buildAndCollect") {
        group = "build"
        from(loomx.modJar.map { it.archiveFile }, loomx.modSourcesJar.map { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${project.property("mod.version")}"))
        dependsOn("build")
    }

    test {
        useJUnitPlatform()
    }
}

if (sc.current.version in compatibleVersions) {
    val changelogFile = rootProject.file("CHANGELOG.md")
    val releaseSectionRegex = Regex("""(?ms)^#{1,2}\s+(?:Update\s+)?\d[^\n]*.*?(?=^#{1,2}\s+(?:Update\s+)?\d|\z)""")

    val publishChangelog = changelogFile.takeIf(File::exists)
        ?.readText()
        ?.let { releaseSectionRegex.find(it)?.value?.trim() }
        ?.takeIf(String::isNotBlank)
        ?: "No changelog provided."

    publishMods {
        file.set(loomx.modJar.flatMap { it.archiveFile })
        additionalFiles.from(loomx.modSourcesJar.flatMap { it.archiveFile })

        displayName.set("${property("mod.name")} v${property("mod.version")} for mc${sc.current.version}")
        version.set("v${property("mod.version")}-mc${sc.current.version}")
        changelog.set(publishChangelog)
        val modVersion = property("mod.version").toString()
        type.set(when {
            "alpha" in modVersion -> ALPHA
            "beta" in modVersion -> BETA
            else -> STABLE
        })
        modLoaders.add("fabric")

        dryRun.set(listOf("MODRINTH_TOKEN", "CURSEFORGE_TOKEN").any { providers.environmentVariable(it).orNull.isNullOrBlank() })

        val modrinthId = providers.gradleProperty("publish.modrinth").orNull
        if (!modrinthId.isNullOrEmpty()) {
            modrinth {
                projectId.set(modrinthId)
                accessToken.set(providers.environmentVariable("MODRINTH_TOKEN"))
                minecraftVersions.addAll(compatibleVersions)
                requires { slug = "P7dR8mSH" } // Fabric API
                optional { slug = "mOgUt4GM" } // ModMenu
                embeds   { slug = "codAaoxh" } // MidnightLib
            }
        }

        val curseforgeId = providers.gradleProperty("publish.curseforge").orNull
        if (!curseforgeId.isNullOrEmpty()) {
            curseforge {
                projectId.set(curseforgeId)
                accessToken.set(providers.environmentVariable("CURSEFORGE_TOKEN"))
                minecraftVersions.addAll(compatibleVersions)
                client.set(true)
                requires { slug = "fabric-api" } // Fabric API
                optional { slug = "modmenu" } // ModMenu
                embeds   { slug = "midnightlib" } // MidnightLib
            }
        }
    }
}
