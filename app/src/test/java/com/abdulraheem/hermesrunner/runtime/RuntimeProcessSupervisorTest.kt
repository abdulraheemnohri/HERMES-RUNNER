package com.abdulraheem.hermesrunner.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RuntimeProcessSupervisorTest {
    @Test
    fun interactiveProcessAcceptsStdinAndReturnsOutput() {
        val supervisor = RuntimeProcessSupervisor()
        val started = CountDownLatch(1)
        val finished = CountDownLatch(1)
        var result: RuntimeProcessSupervisor.ProcessResult? = null
        try {
            supervisor.start(
                executable = File("/bin/sh"),
                arguments = listOf("-c", "read value; printf 'received:%s\\n' \"\$value\""),
                workingDirectory = File(System.getProperty("user.dir")),
                onOutput = {},
                onStarted = { started.countDown() },
                onExit = {
                    result = it
                    finished.countDown()
                }
            )
            assertTrue("Process did not start", started.await(5, TimeUnit.SECONDS))
            supervisor.writeInput("hello\n")
            assertTrue("Process did not finish", finished.await(5, TimeUnit.SECONDS))
            assertEquals(0, result?.exitCode)
            assertTrue(result?.output.orEmpty().contains("received:hello"))
        } finally {
            supervisor.close()
        }
    }

    @Test
    fun outputCaptureIsBounded() {
        val supervisor = RuntimeProcessSupervisor(maxCapturedOutputChars = 128)
        val finished = CountDownLatch(1)
        var result: RuntimeProcessSupervisor.ProcessResult? = null
        try {
            supervisor.start(
                executable = File("/bin/sh"),
                arguments = listOf("-c", "i=0; while [ \$i -lt 100 ]; do echo 1234567890; i=\$((i+1)); done"),
                workingDirectory = File(System.getProperty("user.dir")),
                onOutput = {},
                onExit = {
                    result = it
                    finished.countDown()
                }
            )
            assertTrue(finished.await(5, TimeUnit.SECONDS))
            assertTrue(result?.output.orEmpty().length <= 160)
        } finally {
            supervisor.close()
        }
    }
}
