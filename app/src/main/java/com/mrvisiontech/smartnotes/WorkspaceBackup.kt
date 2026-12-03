package com.mrvisiontech.smartnotes

import android.content.Context
import android.content.ContentValues
import android.net.Uri
import java.io.File
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import org.json.JSONArray
import org.json.JSONObject

internal class WorkspaceBackup(private val ctx:Context, private val store:Store) {
 private val appearance=ctx.getSharedPreferences("note_appearance",Context.MODE_PRIVATE)
 private val prefs=ctx.getSharedPreferences("document_folders",Context.MODE_PRIVATE)
 fun export(uri:Uri){ ctx.contentResolver.openOutputStream(uri,"w")!!.use { exportTo(it) } }
 fun exportTo(output:java.io.OutputStream){
  val notes=JSONArray(); var attachmentIndex=0; val docs=JSONArray(); val db=store.readableDatabase
  var totalBytes=0L; var entryCount=0
  fun writeFile(zip:ZipOutputStream, entry:String, file:File){
   require(++entryCount<=10000){"Too many backup entries"}
   zip.putNextEntry(ZipEntry(entry)); file.inputStream().use { input -> val buffer=ByteArray(65536); while(true){ val n=input.read(buffer); if(n<0)break; totalBytes+=n; require(totalBytes<=512L*1024*1024){"Backup exceeds restore limit"}; zip.write(buffer,0,n) } }; zip.closeEntry()
  }
  ZipOutputStream(output).use { zip ->
   db.query("notes",null,null,null,null,null,null).use { c -> while(c.moveToNext()){ val o=JSONObject(); for(k in listOf("title","body","category")) o.put(k,c.getString(c.getColumnIndexOrThrow(k))); for(k in listOf("updated","pinned","deleted","favorite")) o.put(k,c.getLong(c.getColumnIndexOrThrow(k))); val id=c.getLong(c.getColumnIndexOrThrow("id")); val attachments=JSONArray()
    File(ctx.filesDir,"note-attachments/$id").listFiles()?.filter { it.isFile }?.forEach { f ->
     require(f.canonicalFile.parentFile==File(ctx.filesDir,"note-attachments/$id").canonicalFile)
     val entry="att-${attachmentIndex++}"; writeFile(zip,entry,f); attachments.put(JSONObject().put("entry",entry).put("name",f.name))
    }; o.put("attachments",attachments); for(k in listOf("html","plain")) appearance.getString("${k}_$id",null)?.let { o.put(k,it) }; if(appearance.contains("color_$id")) o.put("color",appearance.getInt("color_$id",0)); notes.put(o) } }
   db.query("documents",null,null,null,null,null,null).use { c -> while(c.moveToNext()){ val id=c.getLong(0); val f=File(c.getString(2)); require(f.isFile && f.canonicalFile.parentFile==ctx.filesDir.canonicalFile){"Document missing or outside workspace"}; val entry="doc-$id"; writeFile(zip,entry,f); docs.put(JSONObject().put("entry",entry).put("name",c.getString(1)).put("created",c.getLong(3)).put("folder",prefs.getString("file_$id","") ?: "")) } }
   val manifest=JSONObject().put("format",2).put("notes",notes).put("documents",docs).put("folders",JSONArray(prefs.getStringSet("folders",emptySet())!!.toList())); val manifestBytes=manifest.toString().toByteArray(Charsets.UTF_8); require(manifestBytes.size<=32*1024*1024 && totalBytes+manifestBytes.size<=512L*1024*1024){"Backup exceeds restore limit"}; zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifestBytes); zip.closeEntry()
  }
 }
 @Synchronized fun restore(uri:Uri){
  val temp=File(ctx.cacheDir,"restore-${java.util.UUID.randomUUID()}"); check(temp.mkdir()); val copied=mutableListOf<File>(); var committed=false
  try {
   val seen=mutableSetOf<String>(); var total=0L
   ctx.contentResolver.openInputStream(uri)!!.use { input -> ZipInputStream(input).use { zip -> while(true){ val e=zip.nextEntry ?: break; require(!e.isDirectory && (e.name=="manifest.json" || e.name.matches(Regex("(?:doc|att)-[0-9]+"))) && seen.add(e.name) && seen.size<=10001){"Invalid backup entry"}; File(temp,e.name).outputStream().use { out -> var entryBytes=0L; val b=ByteArray(65536); while(true){val n=zip.read(b); if(n<0)break; entryBytes+=n; require(e.name!="manifest.json" || entryBytes<=32L*1024*1024){"Backup manifest exceeds 32 MB"}; total+=n; require(total<=512L*1024*1024){"Backup exceeds 512 MB restore limit"}; out.write(b,0,n)} }; zip.closeEntry() } } }
   val mf=File(temp,"manifest.json"); require(mf.isFile && mf.length()<=32L*1024*1024); val digest=java.security.MessageDigest.getInstance("SHA-256"); for(name in seen.sorted()){ digest.update(name.toByteArray(Charsets.UTF_8)); digest.update(0.toByte()); val file=File(temp,name); digest.update(java.nio.ByteBuffer.allocate(8).putLong(file.length()).array()); file.inputStream().use { input -> val buffer=ByteArray(65536); while(true){ val n=input.read(buffer); if(n<0) break; digest.update(buffer,0,n) } } }; val fingerprint=digest.digest().joinToString(""){ "%02x".format(it.toInt() and 255) }; val history=ctx.getSharedPreferences("workspace_restore_history",Context.MODE_PRIVATE); require(!history.getBoolean(fingerprint,false)){"This exact backup was already imported"}; val root=JSONObject(mf.readText()); require(root.getInt("format") in 1..2); val notes=root.getJSONArray("notes"); val docs=root.getJSONArray("documents"); val folders=root.getJSONArray("folders"); val folderSet=prefs.getStringSet("folders",emptySet())!!.toMutableSet(); for(i in 0 until folders.length()) folderSet.add(folders.getString(i)); val mapping=mutableMapOf<Long,String>(); val used=mutableSetOf<String>(); val styleEdit=appearance.edit(); val db=store.writableDatabase
   db.beginTransaction(); try {
    for(i in 0 until notes.length()){val o=notes.getJSONObject(i); val v=ContentValues(); for(k in listOf("title","body","category")) v.put(k,o.getString(k)); v.put("updated",o.getLong("updated")); for(k in listOf("pinned","deleted","favorite")){val n=o.getInt(k); require(n in 0..1); v.put(k,n)}; val id=db.insertOrThrow("notes",null,v)
     for(k in listOf("html","plain")) if(o.has(k)) styleEdit.putString("${k}_$id",o.getString(k)); if(o.has("color")) styleEdit.putInt("color_$id",o.getInt("color"))
     val attachments=o.optJSONArray("attachments") ?: JSONArray(); for(j in 0 until attachments.length()) { val a=attachments.getJSONObject(j); val entry=a.getString("entry"); require(entry.matches(Regex("att-[0-9]+")) && used.add(entry)); val source=File(temp,entry); require(source.isFile); val name=a.getString("name"); require(name.isNotBlank() && name==File(name).name && name!="." && name!=".." && !name.contains('\\')); val dir=File(ctx.filesDir,"note-attachments/$id"); require(dir.isDirectory || dir.mkdirs()); val dest=File(dir,name); require(!dest.exists()); copied.add(dest); source.copyTo(dest) }
    }
    for(i in 0 until docs.length()){val o=docs.getJSONObject(i); val entry=o.getString("entry"); require(entry.matches(Regex("doc-[0-9]+")) && used.add(entry)); val source=File(temp,entry); require(source.isFile); val name=o.getString("name"); val f=File(ctx.filesDir,"restored-${java.util.UUID.randomUUID()}-${File(name).name.take(100)}"); copied.add(f); source.copyTo(f); val id=db.insertOrThrow("documents",null,ContentValues().apply { put("name",name);put("path",f.absolutePath);put("created",o.getLong("created")) }); val folder=o.getString("folder"); mapping[id]=folder; if(folder.isNotEmpty()) folderSet.add(folder) }
    require(used==seen.filter { it!="manifest.json" }.toSet()){ "Unreferenced backup entries" }; db.setTransactionSuccessful()
   } finally { db.endTransaction() }; committed=true; check(history.edit().putBoolean(fingerprint,true).commit()){ "Data imported, but restore history could not be saved" }
   check(styleEdit.commit()){ "Data imported, but note appearance could not be saved" }; val edit=prefs.edit().putStringSet("folders",folderSet); mapping.forEach { (id,folder)->edit.putString("file_$id",folder) }; check(edit.commit()){ "Data imported, but folder settings could not be saved" }
  } finally { if(!committed) copied.forEach { it.delete() }; temp.deleteRecursively() }
 }
}
