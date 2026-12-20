plugins {
    id("java-library")
    id("idea")
    id("eclipse")
    id("maven-publish")
    id("net.minecraftforge.gradle") version "[7.0.29,8.0)"
}

val minecraft_version: String by project
val forge_version: String by project
val mod_id: String by project
val mod_version: String by project
val maven_group: String by project
val archives_base_name: String by project

version = "$mod_version-$minecraft_version"
group = maven_group

base {
    archivesName = archives_base_name
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

sourceSets {
    main {
        java {
            srcDirs(
                "common/src/api/java",
                "common/src/vendored/java",
                "common/src/desktop/java",
                "common/src/main/java",
                "neoforge/src/main/java"
            )
            exclude("net/irisshaders/iris/compat/sodium/**")
            exclude("net/irisshaders/iris/vertices/sodium/**")
            exclude("net/irisshaders/iris/pipeline/programs/SodiumPrograms.java")
            exclude("net/irisshaders/iris/pipeline/programs/SodiumShader.java")
            exclude("net/irisshaders/iris/pipeline/programs/GlUniformMatrix3f.java")
        }
        resources {
            srcDirs(
                "src/main/resources",
                "common/src/main/resources",
                "neoforge/src/main/resources"
            )
            exclude("META-INF/neoforge.mods.toml")
            exclude("mixins.iris.compat.sodium.json")
            exclude("interface_injections.json")
        }
    }
}

minecraft {
    useDefaultAccessTransformer()

    runs {
        configureEach {
            workingDir.convention(layout.projectDirectory.dir("run"))
            systemProperty("eventbus.api.strictRuntimeChecks", "true")
            systemProperty("forge.logging.console.level", "info")
        }

        register("client") {
            systemProperty("forge.enabledGameTestNamespaces", mod_id)
        }
    }
}

repositories {
    minecraft.mavenizer(this)
    maven(fg.forgeMaven)
    maven(fg.minecraftLibsMaven)
    maven("https://repo.spongepowered.org/repository/maven-public/")
    mavenCentral()
}

val bundle: Configuration by configurations.creating
configurations.implementation.get().extendsFrom(bundle)

dependencies {
    implementation(minecraft.dependency("net.minecraftforge:forge:$minecraft_version-$forge_version"))

    annotationProcessor("net.minecraftforge:eventbus-validator:7.0.6")

    implementation("io.github.llamalad7:mixinextras-common:${project.properties["mixin_extras_version"]}")

    // Shader transformation & preprocessing libraries (bundled directly, no transitive bloat/split packages)
    bundle("org.antlr:antlr4-runtime:4.13.1") { isTransitive = false }
    bundle("io.github.douira:glsl-transformer:3.0.0-pre3") { isTransitive = false }
    bundle("org.anarres:jcpp:1.4.14") { isTransitive = false }

    // Distant Horizons optional API
    compileOnly(files(rootDir.resolve("DHApi.jar")))
}

tasks.processResources {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    val replaceProperties = mapOf(
        "version" to project.version.toString(),
        "mod_id" to mod_id
    )
    inputs.properties(replaceProperties)

    filesMatching(listOf("META-INF/mods.toml", "pack.mcmeta")) {
        expand(replaceProperties)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "2000"))
}

tasks.named<Jar>("jar") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from("LICENSE")
    from(bundle.map { if (it.isDirectory) it else zipTree(it) }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/MANIFEST.MF")
        exclude("META-INF/versions/**", "module-info.class", "**/module-info.class")
    }
    manifest {
        attributes["MixinConfigs"] = listOf(
            "mixins.iris.json",
            "mixins.iris.vertexformat.json",
            "mixins.iris.compat.dh.json",
            "mixins.iris.forge.json"
        ).joinToString(",")
    }
}
