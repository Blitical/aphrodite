plugins {
    `java-library`
}

base {
    archivesName = "aphrodite-${project.name}"
}

val libs = the<VersionCatalogsExtension>().named("libs")
val javaVersion = providers.gradleProperty("javaVersion").map(String::toInt)

java {
    toolchain.languageVersion = javaVersion.map(JavaLanguageVersion::of)
}

dependencies {
    compileOnly(libs.findLibrary("paper-api").get())
    compileOnlyApi(libs.findLibrary("jetbrains-annotations").get())

    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = Charsets.UTF_8.name()
    options.release = javaVersion
    options.compilerArgs.addAll(listOf("-parameters", "-Xlint:all,-processing,-serial"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

tasks.withType<Javadoc>().configureEach {
    options.encoding = Charsets.UTF_8.name()
    (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:none", "-quiet")
}
