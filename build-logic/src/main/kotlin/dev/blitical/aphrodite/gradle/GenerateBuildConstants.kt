package dev.blitical.aphrodite.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

/**
 * Generates a Java class of string constants, so build metadata survives shading and relocation.
 */
@CacheableTask
abstract class GenerateBuildConstants : DefaultTask() {

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val className: Property<String>

    @get:Input
    abstract val constants: MapProperty<String, String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val packageName = packageName.get()
        val className = className.get()
        val fields = constants.get().entries.joinToString("\n") { (name, constant) ->
            "    public static final String $name = \"${escape(constant)}\";"
        }

        val outputRoot = outputDirectory.get().asFile
        outputRoot.deleteRecursively()
        val sourceFile = outputRoot.resolve(packageName.replace('.', '/')).resolve("$className.java")
        sourceFile.parentFile.mkdirs()
        sourceFile.writeText(
            """
            |package $packageName;
            |
            |public final class $className {
            |
            |$fields
            |
            |    private $className() {
            |    }
            |}
            |""".trimMargin()
        )
    }

    private fun escape(text: String): String = text.replace("\\", "\\\\").replace("\"", "\\\"")
}
