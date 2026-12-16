package dev.blitical.aphrodite.gradle

import java.io.ByteArrayOutputStream
import javax.inject.Inject
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations

/**
 * Short hash of the checked-out commit, or `unknown` when there is no commit yet or git is unavailable.
 * As a value source it is re-evaluated on every build without invalidating the configuration cache.
 */
abstract class GitCommit @Inject constructor(
    private val execOperations: ExecOperations,
) : ValueSource<String, GitCommit.Parameters> {

    interface Parameters : ValueSourceParameters {
        val workingDirectory: DirectoryProperty
    }

    override fun obtain(): String {
        val output = ByteArrayOutputStream()
        val result = runCatching {
            execOperations.exec {
                workingDir = parameters.workingDirectory.get().asFile
                commandLine("git", "rev-parse", "--short", "HEAD")
                standardOutput = output
                errorOutput = ByteArrayOutputStream()
                isIgnoreExitValue = true
            }
        }.getOrNull()

        val hash = output.toString(Charsets.UTF_8).trim()
        return if (result?.exitValue == 0 && hash.isNotEmpty()) hash else UNKNOWN
    }

    companion object {
        const val UNKNOWN = "unknown"
    }
}
