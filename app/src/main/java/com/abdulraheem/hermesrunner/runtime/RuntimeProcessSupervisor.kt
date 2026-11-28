package com.abdulraheem.hermesrunner.runtime

import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Minimal process supervisor for an executable supplied by an installed,
 * verified runtime payload. This class does not assume that a Linux binary
 * can execute on Android; the payload must pass device ABI/linker tests first.
 */
class RuntimeProcessSupervisor(
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
) : AutoCloseable {

    data class ProcessResult(val exitCode: Int, val output: String)

    @Volatile private var activeProcess: Process? = null
    @Volatile private var activeTask: Future<*>? = null
    private val closed = AtomicBoolean(false)

    @Synchronized
    fun start(
        executable: File,
        arguments: List<String>,
        workingDirectory: File,
        environment: Map<String, String> = emptyMap(),
        onOutput: (String) -> Unit,
        onExit: (ProcessResult) -> Unit
    ) {
        check(!closed.get()) { "Supervisor is closed" }
        check(activeProcess == null) { "A runtime process is already active" }
        require(executable.isFile && executable.canExecute()) { "Runtime executable is missing or not executable" }
        require(workingDirectory.isDirectory) { "Runtime working directory does not exist" }

        activeTask = executor.submit {
            var output = StringBuilder()
            var exitCode = -1
            try {
                val builder = ProcessBuilder(listOf(executable.absolutePath) + arguments)
                    .directory(workingDirectory)
                    .redirectErrorStream(true)
                builder.environment().putAll(environment)
                val process = builder.start()
                activeProcess = process
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        output.appendLine(line)
                        onOutput(line)
                    }
                }
                exitCode = process.waitFor()
            } catch (interrupted: InterruptedException) {
                Thread.currentThread().interrupt()
                output.appendLine("Runtime process interrupted")
            } catch (error: Exception) {
                output.appendLine("Runtime launch failed: ${error.message ?: error.javaClass.simpleName}")
            } finally {
                activeProcess?.destroy()
                activeProcess = null
                synchronized(this) { activeTask = null }
                onExit(ProcessResult(exitCode, output.toString()))
            }
        }
    }

    @Synchronized
    fun stop() {
        activeProcess?.let { process ->
            process.destroy()
            if (process.isAlive) process.destroyForcibly()
        }
        activeTask?.cancel(true)
        activeProcess = null
        activeTask = null
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            stop()
            executor.shutdownNow()
        }
    }
}
