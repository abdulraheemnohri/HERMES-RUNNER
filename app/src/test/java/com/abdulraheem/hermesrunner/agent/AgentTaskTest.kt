package com.abdulraheem.hermesrunner.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AgentTaskTest {
    @Test fun rejectsBlankCommands() {
        val result = runCatching { AgentTask(command = " ") }
        assertTrue(result.isFailure)
    }

    @Test fun taskJournalRoundTripsTaskMetadata() {
        val directory = createTempDir(prefix = "hermes-task-test")
        try {
            val repository = TaskRepository(File(directory, "tasks.properties"))
            val task = AgentTask(id = "task-1", command = "status",
                createdAtMillis = 123L, status = TaskStatus.SUCCEEDED,
                output = "done", exitCode = 0)
            repository.save(listOf(task))
            assertEquals(task, repository.load().single())
        } finally {
            directory.deleteRecursively()
        }
    }
}
