plugins {
    id("aphrodite.kotlin")
}

dependencies {
    api(project(":kotlin"))
    api(libs.kotlinx.coroutines.core)
}

// Examples only need to compile: they show the DSL, and break the build when it changes under them.
val examples: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
}

tasks.named("check") {
    dependsOn(tasks.named(examples.getCompileTaskName("kotlin")))
}
