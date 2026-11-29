package com.abdulraheem.hermesrunner.agent

import com.abdulraheem.hermesrunner.runtime.HermesLauncher
import com.abdulraheem.hermesrunner.runtime.RuntimeProcessSupervisor
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Bridges queued user commands to the real upstream CLI after a compatible
 * runtime has been installed. No shell string is assembled.
 */
class HermesAgentController(
    private val launcher: HermesLauncher,
    private val supervisor: RuntimeProcessSupervisor
) : AutoCloseable {
    private val running = AtomicBoolean(false)

    fun send(
        prompt: String,
        workspace: File? = null,
        onOutput: (String) -> Unit,
        onFinished: (RuntimeProcessSupervisor.ProcessResult) -> Unit
    ) {
        require(prompt.isNotBlank()) { "Message cannot be empty" }
        require(prompt.length <= 32_000) { "Message is too long" }
        check(running.compareAndSet(false, true)) { "An agent request is already running" }
        try {
            // Upstream Hermes chat parser exposes --query and --oneshot.
            // --message is not a supported option.
            val plan = launcher.createPlan(HermesCliCommand.oneShot(prompt), workspace)
            supervisor.start(
                executable = plan.executable,
                arguments = plan.arguments,
                workingDirectory = plan.workingDirectory,
                environment = plan.environment,
                onOutput = onOutput,
                onExit = {
                    running.set(false)
                    onFinished(it)
                }
            )
        } catch (error: Exception) {
            running.set(false)
            throw error
        }
    }

    fun cancel() {
        supervisor.stop()
        running.set(false)
    }

    override fun close() {
        cancel()
        supervisor.close()
    }
}
