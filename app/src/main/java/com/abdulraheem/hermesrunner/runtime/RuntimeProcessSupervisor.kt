package com.abdulraheem.hermesrunner.runtime

import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns one child process at a time. Output is bounded in memory and stdin can
 * be written to support an interactive guest shell. Invoke callbacks on a
 * background-safe dispatcher; Android UI callers should hop to Main.
 */
class RuntimeProcessSupervisor(
    private val executor: ExecutorService = Executors.newSingleThreadExecutor(),
    private val maxCapturedOutputChars: Int = 256 * 1024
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
        onExit: (ProcessResult) -> Unit,
        onStarted: (() -> Unit)? = null
    ) {
        check(!closed.get()) { "Supervisor is closed" }
        check(activeProcess == null && activeTask?.isDone != false) {
            "A runtime process is already active"
        }
        require(executable.isFile && executable.canExecute()) {
            "Runtime executable is missing or not executable"
        }
        require(workingDirectory.isDirectory) { "Runtime working directory does not exist" }
        require(arguments.none { '\u0000' in it }) { "NUL is not allowed in process arguments" }

        activeTask = executor.submit {
            val output = StringBuilder()
            var exitCode = -1
            var process: Process? = null
            try {
                val builder = ProcessBuilder(listOf(executable.absolutePath) + arguments)
                    .directory(workingDirectory)
                    .redirectErrorStream(true)
                builder.environment().putAll(environment)
                process = builder.start()
                synchronized(this) {
                    if (closed.get()) {
                        process.destroyForcibly()
                        error("Supervisor is closed")
                    }
                    activeProcess = process
                }
                runCatching { onStarted?.invoke() }
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        synchronized(output) {
                            output.append(line).append('\n')
                            if (output.length > maxCapturedOutputChars) {
                                output.delete(0, output.length - maxCapturedOutputChars)
                            }
                        }
                        runCatching { onOutput(line) }
                    }
                }
                exitCode = process.waitFor()
            } catch (interrupted: InterruptedException) {
                Thread.currentThread().interrupt()
                synchronized(output) { output.append("Runtime process interrupted\n") }
            } catch (error: Exception) {
                synchronized(output) {
                    output.append("Runtime launch failed: ")
                        .append(error.message ?: error.javaClass.simpleName)
                        .append('\n')
                }
            } finally {
                process?.let {
                    if (it.isAlive) it.destroyForcibly()
                    runCatching { it.inputStream.close() }
                    runCatching { it.outputStream.close() }
                }
                synchronized(this) {
                    if (activeProcess === process) activeProcess = null
                    activeTask = null
                }
                val captured = synchronized(output) { output.toString() }
                runCatching { onExit(ProcessResult(exitCode, captured)) }
            }
        }
    }

    /** Writes one or more characters to the active process stdin. */
    @Synchronized
    fun writeInput(value: String) {
        require('\u0000' !in value) { "NUL is not allowed in process input" }
        val process = activeProcess ?: error("No interactive runtime process is active")
        check(process.isAlive) { "Runtime process has already exited" }
        process.outputStream.apply {
            write(value.toByteArray(Charsets.UTF_8))
            flush()
        }
    }

    @Synchronized
    fun closeInput() {
        activeProcess?.outputStream?.close()
    }

    @Synchronized
    fun stop() {
        val process = activeProcess
        if (process != null) {
            runCatching { process.outputStream.close() }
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
