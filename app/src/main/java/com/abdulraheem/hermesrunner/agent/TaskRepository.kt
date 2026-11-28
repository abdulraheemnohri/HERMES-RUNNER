package com.abdulraheem.hermesrunner.agent

import java.io.File
import java.util.Properties

/** Atomic app-private task journal. It stores task metadata/output, never credentials. */
class TaskRepository(private val file: File) {
    @Synchronized
    fun load(): List<AgentTask> {
        if (!file.isFile) return emptyList()
        val properties = Properties()
        file.inputStream().use(properties::load)
        val count = properties.getProperty("count")?.toIntOrNull()?.coerceIn(0, 500) ?: 0
        return (0 until count).mapNotNull { index ->
            val prefix = "task.$index."
            val id = properties.getProperty(prefix + "id") ?: return@mapNotNull null
            val command = properties.getProperty(prefix + "command") ?: return@mapNotNull null
            val status = runCatching {
                TaskStatus.valueOf(properties.getProperty(prefix + "status") ?: "QUEUED")
            }.getOrDefault(TaskStatus.FAILED)
            AgentTask(
                id = id,
                command = command,
                createdAtMillis = properties.getProperty(prefix + "created")?.toLongOrNull() ?: 0L,
                status = status,
                output = properties.getProperty(prefix + "output").orEmpty(),
                exitCode = properties.getProperty(prefix + "exit")?.toIntOrNull()
            )
        }
    }

    @Synchronized
    fun save(tasks: List<AgentTask>) {
        require(tasks.size <= 500) { "Task journal limit exceeded" }
        file.parentFile?.let { check(it.mkdirs() || it.isDirectory) }
        val properties = Properties()
        properties.setProperty("count", tasks.size.toString())
        tasks.forEachIndexed { index, task ->
            val prefix = "task.$index."
            properties.setProperty(prefix + "id", task.id)
            properties.setProperty(prefix + "command", task.command)
            properties.setProperty(prefix + "created", task.createdAtMillis.toString())
            properties.setProperty(prefix + "status", task.status.name)
            properties.setProperty(prefix + "output", task.output.takeLast(32_000))
            task.exitCode?.let { properties.setProperty(prefix + "exit", it.toString()) }
        }
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.outputStream().use { properties.store(it, "Hermes Runner task journal") }
        if (file.exists()) check(file.delete()) { "Could not replace task journal" }
        check(temporary.renameTo(file)) { "Could not activate task journal" }
    }
}
