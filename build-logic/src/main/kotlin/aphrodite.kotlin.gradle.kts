import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // Applied first, so publishing sees a Kotlin module and leaves out the javadoc jar.
    id("org.jetbrains.kotlin.jvm")
    id("aphrodite.publishing")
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
