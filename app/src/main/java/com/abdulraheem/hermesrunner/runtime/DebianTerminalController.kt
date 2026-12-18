package com.abdulraheem.hermesrunner.runtime

/**
 * Small interactive-session facade for the Debian terminal UI.
 * Terminal commands are sent to the guest shell's stdin, never interpolated
 * into the PRoot launch command line.
 */
class DebianTerminalController(
    private val runtime: ProotDebianRuntime,
    private val supervisor: RuntimeProcessSupervisor = RuntimeProcessSupervisor()
) : AutoCloseable {
    @Volatile private var running = false

    fun start(
        onStarted: () -> Unit,
        onOutput: (String) -> Unit,
        onExit: (RuntimeProcessSupervisor.ProcessResult) -> Unit
    ) {
        check(!running) { "Debian terminal is already running" }
        runtime.startShell(
            supervisor = supervisor,
            command = listOf("/bin/bash", "--login"),
            onOutput = onOutput,
            onExit = {
                running = false
                onExit(it)
            },
            onStarted = {
                running = true
                onStarted()
            }
        )
    }

    fun sendLine(command: String) {
        require('\u0000' !in command) { "NUL is not allowed in terminal input" }
        check(running) { "Debian terminal is not running" }
        supervisor.writeInput(command + "\n")
    }

    fun sendControlC() {
        check(running) { "Debian terminal is not running" }
        supervisor.writeInput("\u0003")
    }

    fun stop() {
        running = false
        supervisor.stop()
    }

    override fun close() {
        running = false
        supervisor.close()
    }
}
