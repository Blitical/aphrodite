import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("aphrodite.publishing")
    id("org.jetbrains.kotlin.jvm")
}

val javaVersion = providers.gradleProperty("javaVersion")

kotlin {
    explicitApi()
    compilerOptions {
        jvmTarget = javaVersion.map(JvmTarget::fromTarget)
        freeCompilerArgs.addAll(javaVersion.map { listOf("-Xjdk-release=$it", "-Xjsr305=strict") })
        allWarningsAsErrors = false
    }
}
