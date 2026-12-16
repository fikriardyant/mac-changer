package com.fikriardyant.macchanger.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
) {
    val isSuccess: Boolean get() = exitCode == 0
}

class RootShellExecutor {

    suspend fun execRoot(command: String, timeoutMs: Long = 5_000L): ShellResult =
        exec(listOf("su", "-c", command), timeoutMs)

    suspend fun execNonRoot(command: String, timeoutMs: Long = 5_000L): ShellResult =
        exec(listOf("sh", "-c", command), timeoutMs)

    private suspend fun exec(args: List<String>, timeoutMs: Long): ShellResult =
        withContext(Dispatchers.IO) {
            try {
                val process = ProcessBuilder(args).start()
                val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    return@withContext ShellResult(
                        exitCode = -1,
                        stdout = "",
                        stderr = "Command timed out after ${timeoutMs}ms"
                    )
                }
                val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
                val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
                ShellResult(
                    exitCode = process.exitValue(),
                    stdout = stdout,
                    stderr = stderr
                )
            } catch (e: Exception) {
                ShellResult(
                    exitCode = -1,
                    stdout = "",
                    stderr = e.message ?: "Failed to execute shell command"
                )
            }
        }
}
