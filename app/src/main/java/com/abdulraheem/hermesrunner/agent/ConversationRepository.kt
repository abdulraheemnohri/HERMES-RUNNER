package com.abdulraheem.hermesrunner.agent
import java.io.File
import java.util.Properties
/** Persisted bounded chat transcript. */
class ConversationRepository(private val file:File) {
 @Synchronized fun load():List<String>{if(!file.isFile)return emptyList();val p=Properties();file.inputStream().use(p::load);val n=p.getProperty("count")?.toIntOrNull()?.coerceIn(0,500)?:0;return (0 until n).mapNotNull{p.getProperty("line.$it")}}
 @Synchronized fun save(lines:List<String>){val b=lines.takeLast(500);file.parentFile?.let{check(it.mkdirs()||it.isDirectory)};val p=Properties().apply{setProperty("count",b.size.toString());b.forEachIndexed{i,s->setProperty("line.$i",s.take(32_000))}};val t=File(file.parentFile,file.name+".tmp");t.outputStream().use{p.store(it,"Hermes Runner conversation")};if(file.exists())check(file.delete());check(t.renameTo(file))}
}