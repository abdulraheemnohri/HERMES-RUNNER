package com.abdulraheem.hermesrunner.workspace
import java.io.File
/** Bounded UTF-8 file API confined to one workspace. */
class WorkspaceFiles(workspace: File) {
 private val root=workspace.canonicalFile
 init { require(root.isDirectory) }
 data class Entry(val name:String,val directory:Boolean,val size:Long)
 fun list(relative:String=""):List<Entry> { val d=resolve(relative); require(d.isDirectory); return d.listFiles().orEmpty().filter{it.canonicalFile.parentFile==d.canonicalFile}.sortedBy{it.name.lowercase()}.map{Entry(it.name,it.isDirectory,if(it.isFile)it.length() else 0L)} }
 fun read(relative:String,maxBytes:Long=1_000_000):String { val f=resolve(relative);require(f.isFile);require(f.length()<=maxBytes);return f.readText(Charsets.UTF_8) }
 fun write(relative:String,content:String,maxBytes:Int=1_000_000) { require(content.toByteArray(Charsets.UTF_8).size<=maxBytes);val f=resolve(relative);require(!f.exists()||f.isFile);check(f.parentFile?.mkdirs()!=false);val tmp=File(f.parentFile,f.name+".tmp");tmp.writeText(content,Charsets.UTF_8);if(f.exists())check(f.delete());check(tmp.renameTo(f)) }
 fun delete(relative:String):Boolean { require(relative.isNotBlank());val f=resolve(relative);require(f!=root);return f.deleteRecursively() }
 private fun resolve(relative:String):File { require(!relative.startsWith("/")&&!relative.contains('\\'));val f=File(root,relative).canonicalFile;require(f==root||f.path.startsWith(root.path+File.separator));return f }
}