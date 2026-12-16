plugins {
    id("aphrodite.java")
    `maven-publish`
}

java {
    withSourcesJar()
    withJavadocJar()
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
