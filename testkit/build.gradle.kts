import xyz.jpenilla.runpaper.task.RunServer

plugins {
    id("aphrodite.server-plugin")
    alias(libs.plugins.run.paper)
}

val targetMinecraftVersion = providers.gradleProperty("minecraftVersion")

val serverPlugins = configurations.dependencyScope("serverPlugins")
val serverPluginJars = configurations.resolvable("serverPluginJars") {
    extendsFrom(serverPlugins.get())
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
    }
}

dependencies {
    compileOnly(project(":api"))
    compileOnly(libs.packetevents.spigot)
    serverPlugins(project(":plugin"))
}

runPaper.folia.registerTask {
    runDirectory = layout.projectDirectory.dir("run-folia")
}

tasks.withType<RunServer>().configureEach {
    minecraftVersion(targetMinecraftVersion.get())
    javaLauncher = javaToolchains.launcherFor(java.toolchain)
    pluginJars.from(tasks.shadowJar.flatMap { it.archiveFile }, serverPluginJars)
    jvmArgs("-Xms2G", "-Xmx2G")
    systemProperty("com.mojang.eula.agree", true)
    downloadPlugins {
        modrinth("packetevents", "${libs.versions.packetevents.get()}+spigot")
    }
}
