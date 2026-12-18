import dev.blitical.aphrodite.gradle.GenerateBuildConstants
import dev.blitical.aphrodite.gradle.GitCommit

plugins {
    id("aphrodite.publishing")
}

dependencies {
    api(project(":api"))
    // Optional: only touched once PacketEvents is confirmed to be enabled.
    compileOnly(libs.packetevents.spigot)

    // Bukkit interfaces and fastutil for tests; content in tests stays Bukkit-free, since ItemStack needs a server.
    testImplementation(libs.paper.api)
}

val generateBuildConstants = tasks.register<GenerateBuildConstants>("generateBuildConstants") {
    packageName = "dev.blitical.aphrodite.core"
    className = "AphroditeBuildConstants"
    constants.put("VERSION", project.version.toString())
    constants.put("PACKETEVENTS_VERSION", libs.versions.packetevents.get())
    constants.put("COMMIT", providers.of(GitCommit::class) {
        parameters.workingDirectory = layout.projectDirectory
    })
    outputDirectory = layout.buildDirectory.dir("generated/sources/buildConstants")
}

sourceSets.main {
    java.srcDir(generateBuildConstants)
}
