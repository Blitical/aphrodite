plugins {
    id("aphrodite.java")
    `maven-publish`
}

java {
    withSourcesJar()
    // Javadoc can't read Kotlin, so a Kotlin module would publish an empty jar. Its sources jar holds the docs.
    if (!pluginManager.hasPlugin("org.jetbrains.kotlin.jvm")) {
        withJavadocJar()
    }
}

publishing {
    publications {
        register<MavenPublication>("maven") {
            artifactId = "aphrodite-${project.name}"
            from(components["java"])
        }
    }
    repositories {
        val repositoryUrl = providers.gradleProperty("aphroditeRepositoryUrl")
        if (repositoryUrl.isPresent) {
            maven {
                name = "aphrodite"
                url = uri(repositoryUrl.get())
                credentials(PasswordCredentials::class)
            }
        }
    }
}
