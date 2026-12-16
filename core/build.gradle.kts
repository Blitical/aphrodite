import dev.blitical.aphrodite.gradle.GenerateBuildConstants
import dev.blitical.aphrodite.gradle.GitCommit

plugins {
    id("aphrodite.publishing")
}

dependencies {
    api(project(":api"))
}

val generateBuildConstants = tasks.register<GenerateBuildConstants>("generateBuildConstants") {
    packageName = "dev.blitical.aphrodite.core"
    className = "AphroditeBuildConstants"
    constants.put("VERSION", project.version.toString())
    constants.put("COMMIT", providers.of(GitCommit::class) {
        parameters.workingDirectory = layout.projectDirectory
    })
    outputDirectory = layout.buildDirectory.dir("generated/sources/buildConstants")
}

sourceSets.main {
    java.srcDir(generateBuildConstants)
}
