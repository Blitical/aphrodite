plugins {
    id("aphrodite.java")
    id("com.gradleup.shadow")
}

tasks {
    jar {
        archiveClassifier = "plain"
    }

    shadowJar {
        archiveClassifier = ""
        mergeServiceFiles()
    }

    assemble {
        dependsOn(shadowJar)
    }

    processResources {
        val properties = mapOf(
                "version" to project.version.toString(),
                "apiVersion" to providers.gradleProperty("minecraftVersion").get(),
        )
        inputs.properties(properties)
        filesMatching("plugin.yml") {
            expand(properties)
        }
    }
}
