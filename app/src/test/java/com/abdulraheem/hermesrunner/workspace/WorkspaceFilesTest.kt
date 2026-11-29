package com.abdulraheem.hermesrunner.workspace
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
class WorkspaceFilesTest {
 @Test fun writeReadAndDelete(){val root=Files.createTempDirectory("ws").toFile();val api=WorkspaceFiles(root);api.write("notes/a.txt","hello");assertEquals("hello",api.read("notes/a.txt"));assertTrue(api.list().any{it.name=="notes"});assertTrue(api.delete("notes"))}
 @Test fun traversalRejected(){val api=WorkspaceFiles(Files.createTempDirectory("ws").toFile());try{api.write("../escape","x");fail()}catch(_:IllegalArgumentException){}}
 @Test fun sizeLimit(){val api=WorkspaceFiles(Files.createTempDirectory("ws").toFile());api.write("a","123");try{api.read("a",1);fail()}catch(_:IllegalArgumentException){}}
}