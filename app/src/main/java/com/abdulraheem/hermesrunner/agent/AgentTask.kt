package com.abdulraheem.hermesrunner.agent

import java.util.UUID

enum class TaskStatus { QUEUED, RUNNING, SUCCEEDED, FAILED, CANCELLED }

data class AgentTask(
    val id: String = UUID.randomUUID().toString(),
    val command: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val status: TaskStatus = TaskStatus.QUEUED,
    val output: String = "",
    val exitCode: Int? = null
) {
    init {
        require(id.isNotBlank())
        require(command.isNotBlank())
        require(command.length <= 16_384)
    }
}
