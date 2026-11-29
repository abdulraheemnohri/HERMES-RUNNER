package com.abdulraheem.hermesrunner.agent
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
class ConversationRepositoryTest {
 @Test fun persistenceAndBound(){val f=Files.createTempDirectory("h").resolve("history.properties").toFile();val r=ConversationRepository(f);r.save(listOf("a","b"));assertEquals(listOf("a","b"),r.load());r.save((0..510).map{"line$it"});assertEquals(500,r.load().size)}
}