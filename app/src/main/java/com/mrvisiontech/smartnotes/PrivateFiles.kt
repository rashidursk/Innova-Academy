package com.mrvisiontech.smartnotes

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.*
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class PrivateFiles(private val context: Context) {
    data class Entry(val id: String, val name: String, val size: Long)
    private val dir = File(context.noBackupFilesDir, "private-files-v1").apply { mkdirs() }
    private val limit = 16 * 1024 * 1024
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("mr_private_files_v1", null) as? SecretKey)?.let { return it }
        require(dir.listFiles()?.none { it.extension == "enc" || it.extension == "v2" || it.name == "folders.meta" } != false) { "Vault key unavailable" }
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("mr_private_files_v1", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true).setUserAuthenticationValidityDurationSeconds(30).build())
        }.generateKey()
    }
    private fun file(id: String): File { require(UUID.fromString(id).toString() == id); return File(dir, "$id.enc") }
    private fun decrypt(f: File): ByteArray {
        require(f.length() in 28L..(limit.toLong()+8192)) { "Invalid vault file" }
        val data=f.readBytes()
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data.copyOfRange(0,12)))
        c.updateAAD(f.name.toByteArray(Charsets.UTF_8))
        return c.doFinal(data,12,data.size-12)
    }
    private fun importLegacy(uri: Uri) {
        val name=context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { if(it.moveToFirst()) it.getString(0) else null } ?: "Private file"
        val safeName=name.replace('/','_').replace('\\','_').take(512).ifBlank { "Private file" }
        val payload=ByteArrayOutputStream()
        DataOutputStream(payload).use { out ->
            out.writeUTF(safeName)
            val input=context.contentResolver.openInputStream(uri) ?: error("Cannot open file")
            input.use { stream -> val buf=ByteArray(32768); var total=0; while(true){val n=stream.read(buf); if(n<0)break; total+=n; require(total<=limit){"File exceeds 16 MB limit"};out.write(buf,0,n)} }
        }
        val f=file(UUID.randomUUID().toString())
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key()); require(cipher.iv.size==12)
        cipher.updateAAD(f.name.toByteArray(Charsets.UTF_8))
        val atomic=android.util.AtomicFile(f); val out=atomic.startWrite()
        try { out.write(cipher.iv); out.write(cipher.doFinal(payload.toByteArray())); atomic.finishWrite(out) } catch(e:Exception){atomic.failWrite(out);throw e}
    }
    private fun legacyEntries(): List<Entry> = dir.listFiles()?.filter { it.extension=="enc" }?.sortedByDescending { it.lastModified() }?.map { f ->
        val plain=decrypt(f)
        try { DataInputStream(ByteArrayInputStream(plain)).use { input -> val name=input.readUTF(); Entry(f.nameWithoutExtension,name,input.available().toLong()) } } finally { plain.fill(0) }
    } ?: emptyList()
    private fun exportLegacy(id:String,uri:Uri){
        val plain=decrypt(file(id))
        try { DataInputStream(ByteArrayInputStream(plain)).use { input -> input.readUTF(); val out=context.contentResolver.openOutputStream(uri,"wt") ?: error("Cannot open destination");out.use { input.copyTo(it) } } } finally { plain.fill(0) }
    }
    fun delete(id:String){require((if (modern(id).exists()) modern(id) else file(id)).delete()){ "Could not delete file" }}

    // Folder paths are logical metadata, not filesystem paths.
    private val folderFile = File(dir, "folders.meta")
    private fun folderMap(): org.json.JSONObject {
        if (!folderFile.exists()) return org.json.JSONObject()
        val raw = folderFile.readBytes(); require(raw.size in 28..1048576)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,raw.copyOfRange(0,12)))
        c.updateAAD("MRVaultFolders1".toByteArray())
        val plain=c.doFinal(raw,12,raw.size-12)
        try { return org.json.JSONObject(String(plain,Charsets.UTF_8)) } finally { plain.fill(0) }
    }
    fun folderPaths(): Map<String,String> {
        val map=folderMap(); return map.keys().asSequence().filter { !it.startsWith("folder:") }.associateWith { map.getString(it) }
    }
    fun moveToFolder(id:String,path:String) {
        require(modern(id).exists() || file(id).exists())
        val clean=path.trim().trim('/')
        require(clean.length<=240 && (clean.isEmpty() || clean.split('/').all { it.isNotBlank() && it!="." && it!=".." && it.none { ch -> ch.isISOControl() || ch==92.toChar() } })) { "Invalid folder path" }
        val map=folderMap(); if(clean.isEmpty()) map.remove(id) else map.put(id,clean)
        saveFolderMap(map)
    }
    fun customFolders(): List<String> { val map=folderMap(); return map.keys().asSequence().filter { it.startsWith("folder:") }.map { map.getString(it) }.toList() }
    fun createFolder(path:String) {
        val clean=path.trim().trim('/'); require(clean.isNotEmpty() && clean.length<=240 && clean.split('/').all { it.isNotBlank() && it!="." && it!=".." && it.none { ch -> ch.isISOControl() || ch==92.toChar() } }) { "Invalid folder path" }
        val map=folderMap(); map.put("folder:"+clean,clean); saveFolderMap(map)
    }
    private fun saveFolderMap(map:org.json.JSONObject) {
        val plain=map.toString().toByteArray(Charsets.UTF_8); require(plain.size<=1000000)
        val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key()); c.updateAAD("MRVaultFolders1".toByteArray())
        val atomic=android.util.AtomicFile(folderFile); val out=atomic.startWrite()
        try { out.write(c.iv); out.write(c.doFinal(plain)); atomic.finishWrite(out) } catch(e:Exception){atomic.failWrite(out);throw e} finally {plain.fill(0)}
    }

    private val chunk = 256 * 1024
    private val maxSize = 512L * 1024 * 1024
    private fun modern(id:String):File { require(UUID.fromString(id).toString()==id); return File(dir,"$id.v2") }
    private fun aad(f:File,index:Int)= (f.name+":"+index).toByteArray(Charsets.UTF_8)
    private fun writeRecord(out:DataOutputStream,f:File,index:Int,data:ByteArray,k:SecretKey){
        val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,k); c.updateAAD(aad(f,index)); require(c.iv.size==12)
        val encrypted=c.doFinal(data); out.writeInt(encrypted.size); out.write(c.iv); out.write(encrypted)
    }
    private fun readRecord(input:DataInputStream,f:File,index:Int,k:SecretKey):ByteArray {
        val n=input.readInt(); require(n in 16..(chunk+16)); val iv=ByteArray(12); input.readFully(iv); val data=ByteArray(n); input.readFully(data)
        val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,k,GCMParameterSpec(128,iv)); c.updateAAD(aad(f,index)); return c.doFinal(data)
    }
    fun importFile(uri:Uri, folder:String="", verify:Boolean=false):String{
        val name=context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { if(it.moveToFirst()) it.getString(0) else null } ?: "Private file"
        val safeName=name.replace('/','_').replace(92.toChar(),'_').take(512).ifBlank { "Private file" }
        val f=modern(UUID.randomUUID().toString()); val k=key(); val atomic=android.util.AtomicFile(f); val raw=atomic.startWrite(); var committed=false
        try {
            val out=DataOutputStream(raw); writeRecord(out,f,0,safeName.toByteArray(Charsets.UTF_8),k)
            val input=context.contentResolver.openInputStream(uri) ?: error("Cannot open file")
            val digest=java.security.MessageDigest.getInstance("SHA-256"); var total=0L; var index=1; val buf=ByteArray(chunk)
            try { input.use { stream -> while(true){ val n=stream.read(buf); if(n<0) break; if(n==0) continue; digest.update(buf,0,n); total+=n; require(total<=maxSize){"File exceeds 512 MB limit"}; val part=buf.copyOf(n); try { writeRecord(out,f,index++,part,k) } finally { part.fill(0) } } }; writeRecord(out,f,index,ByteArray(0),k) } finally { buf.fill(0) }
            out.flush(); atomic.finishWrite(raw); committed=true
            if(verify){
                val actual=java.security.MessageDigest.getInstance("SHA-256")
                walk(f,object:OutputStream(){ override fun write(b:Int){actual.update(b.toByte())}; override fun write(b:ByteArray,off:Int,len:Int){actual.update(b,off,len)} })
                require(java.security.MessageDigest.isEqual(digest.digest(),actual.digest())) { "Verification failed" }
            }
            if(folder.isNotEmpty()) moveToFolder(f.nameWithoutExtension,folder)
        } catch(e:Exception){ if(committed) atomic.delete() else atomic.failWrite(raw); throw e }
        return f.nameWithoutExtension
    }
    fun entries():List<Entry> {
        val old=legacyEntries(); val files=dir.listFiles()?.filter { it.extension=="v2" } ?: emptyList()
        return old+files.sortedByDescending { it.lastModified() }.map { f -> DataInputStream(BufferedInputStream(f.inputStream())).use { input -> val name=readRecord(input,f,0,key()); try { Entry(f.nameWithoutExtension,String(name,Charsets.UTF_8),f.length()) } finally { name.fill(0) } } }
    }
    private fun walk(f:File,out:OutputStream?){
        val k=key(); DataInputStream(BufferedInputStream(f.inputStream())).use { input -> readRecord(input,f,0,k).fill(0); var index=1; var total=0L
            while(true){ val data=readRecord(input,f,index++,k); try { if(data.isEmpty()){ require(input.read()==-1); break }; total+=data.size; require(total<=maxSize); out?.write(data) } finally { data.fill(0) } }
        }
    }
    fun exportFile(id:String,uri:Uri){
        val f=modern(id); if(!f.exists()){exportLegacy(id,uri);return}; walk(f,null)
        val out=context.contentResolver.openOutputStream(uri,"wt") ?: error("Cannot open destination"); out.use { walk(f,it) }
    }
    // Bounded, authenticated in-memory preview; never writes a decrypted file.
    fun previewImage(id:String): android.graphics.Bitmap {
        val cap=12*1024*1024
        val bytes=ByteArray(cap); var count=0
        val sink=object:OutputStream(){
            override fun write(b:Int){ require(count<cap){"Preview exceeds 12 MB"}; bytes[count++]=b.toByte() }
            override fun write(b:ByteArray,off:Int,len:Int){ require(len<=cap-count){"Preview exceeds 12 MB"}; b.copyInto(bytes,count,off,off+len);count+=len }
        }
        try {
            val f=modern(id)
            if(f.exists()) walk(f,sink) else {
                val plain=decrypt(file(id));try { DataInputStream(ByteArrayInputStream(plain)).use { it.readUTF();it.copyTo(sink) } } finally { plain.fill(0) }
            }
            val opts=android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds=true }
            android.graphics.BitmapFactory.decodeByteArray(bytes,0,count,opts)
            require(opts.outWidth>0 && opts.outHeight>0){"Unsupported image"}
            var sample=1
            while(maxOf(opts.outWidth,opts.outHeight)/sample>2048) sample*=2
            opts.inJustDecodeBounds=false;opts.inSampleSize=sample
            return android.graphics.BitmapFactory.decodeByteArray(bytes,0,count,opts) ?: error("Cannot decode image")
        } finally { bytes.fill(0) }
    }
    fun openPreviewPdf(id:String): com.tom_roush.pdfbox.pdmodel.PDDocument {
        val cap=12*1024*1024
        val bytes=ByteArray(cap); var count=0
        val sink=object:OutputStream(){
            override fun write(b:Int){ require(count<cap){"PDF preview exceeds 12 MB"}; bytes[count++]=b.toByte() }
            override fun write(b:ByteArray,off:Int,len:Int){ require(len<=cap-count){"PDF preview exceeds 12 MB"}; b.copyInto(bytes,count,off,off+len);count+=len }
        }
        try {
            val f=modern(id)
            if(f.exists()) walk(f,sink) else {
                val plain=decrypt(file(id)); try { DataInputStream(ByteArrayInputStream(plain)).use { it.readUTF();it.copyTo(sink) } } finally { plain.fill(0) }
            }
            return com.tom_roush.pdfbox.pdmodel.PDDocument.load(ByteArrayInputStream(bytes,0,count),com.tom_roush.pdfbox.io.MemoryUsageSetting.setupMainMemoryOnly())
        } finally { bytes.fill(0) }
    }
    private fun backupKey(password: CharArray, salt: ByteArray): SecretKey {
        val spec=javax.crypto.spec.PBEKeySpec(password,salt,600000,256)
        try { return javax.crypto.spec.SecretKeySpec(javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,"AES") } finally { spec.clearPassword() }
    }
    fun backup(uri:Uri,password:CharArray){
        val items=entries(); require(items.size<=10000)
        val paths=folderPaths(); val folders=customFolders(); require(folders.size<=10000)
        val salt=ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }; val k=backupKey(password,salt)
        val marker=File("MRVaultBackup2"); var index=0
        val raw=context.contentResolver.openOutputStream(uri,"wt") ?: error("Cannot open backup")
        DataOutputStream(BufferedOutputStream(raw)).use { out ->
            out.writeUTF("MRVaultBackup2"); out.write(salt)
            fun record(bytes:ByteArray){ writeRecord(out,marker,index++,bytes,k) }
            record(java.nio.ByteBuffer.allocate(4).putInt(items.size).array())
            record(java.nio.ByteBuffer.allocate(4).putInt(folders.size).array())
            folders.forEach { record(it.toByteArray(Charsets.UTF_8)) }
            for(item in items){
                record((paths[item.id] ?: "").toByteArray(Charsets.UTF_8))
                record(item.name.toByteArray(Charsets.UTF_8))
                val f=modern(item.id)
                if(f.exists()){
                    val local=key(); DataInputStream(BufferedInputStream(f.inputStream())).use { input ->
                        readRecord(input,f,0,local).fill(0); var i=1; var total=0L
                        while(true){ val data=readRecord(input,f,i++,local); try { if(data.isEmpty()){ require(input.read()==-1); break }; total+=data.size; require(total<=maxSize); record(data) } finally { data.fill(0) } }
                    }
                } else {
                    val plain=decrypt(file(item.id)); try { DataInputStream(ByteArrayInputStream(plain)).use { input -> input.readUTF(); val b=ByteArray(chunk); try { while(true){val n=input.read(b); if(n<0)break; val part=b.copyOf(n); try { record(part) } finally { part.fill(0) } } } finally { b.fill(0) } } } finally { plain.fill(0) }
                }
                record(ByteArray(0))
            }
            record("COMPLETE".toByteArray(Charsets.UTF_8))
        }
    }
    fun restoreBackup(uri:Uri,password:CharArray){
        val staged=mutableListOf<Pair<File,File>>(); val published=mutableListOf<File>(); var success=false
        val restoredPaths=mutableMapOf<String,String>(); val restoredFolders=mutableListOf<String>()
        fun validPath(path:String):String { require(path.length<=240 && (path.isEmpty() || path.split('/').all { it.isNotBlank() && it!="." && it!=".." && it.none { ch -> ch.isISOControl() || ch==92.toChar() } })); return path }
        try {
            val raw=context.contentResolver.openInputStream(uri) ?: error("Cannot open backup")
            DataInputStream(BufferedInputStream(raw)).use { input ->
                val format=input.readUTF(); require(format=="MRVaultBackup1" || format=="MRVaultBackup2"){"Invalid backup format"}; val salt=ByteArray(16); input.readFully(salt)
                val k=backupKey(password,salt); val marker=File(format); var index=0
                fun record()=readRecord(input,marker,index++,k)
                val countBytes=record(); require(countBytes.size==4); val count=java.nio.ByteBuffer.wrap(countBytes).int; require(count in 0..10000)
                if(format=="MRVaultBackup2"){ val b=record(); require(b.size==4); val n=java.nio.ByteBuffer.wrap(b).int; require(n in 0..10000); repeat(n){ val path=validPath(String(record(),Charsets.UTF_8)); require(path.isNotEmpty()); restoredFolders.add(path) } }
                val local=if(count>0) key() else null
                repeat(count){
                    val path=if(format=="MRVaultBackup2") validPath(String(record(),Charsets.UTF_8)) else ""
                    val name=record(); require(name.isNotEmpty() && name.size<=2048)
                    val target=modern(UUID.randomUUID().toString()); val temp=File(dir,target.name+".pending"); staged.add(temp to target); if(path.isNotEmpty()) restoredPaths[target.nameWithoutExtension]=path
                    DataOutputStream(BufferedOutputStream(temp.outputStream())).use { out ->
                        var i=0; try { writeRecord(out,target,i++,name,local!!) } finally { name.fill(0) }; var total=0L
                        while(true){val data=record(); try { total+=data.size; require(total<=maxSize); writeRecord(out,target,i++,data,local!!); if(data.isEmpty())break } finally { data.fill(0) } }
                    }
                }
                require(String(record(),Charsets.UTF_8)=="COMPLETE" && input.read()==-1){"Incomplete backup"}
            }
            staged.forEach { (temp,target) -> check(!target.exists() && temp.renameTo(target)){"Cannot publish restored file"}; published.add(target) }; if(restoredPaths.isNotEmpty() || restoredFolders.isNotEmpty()){ val map=folderMap(); restoredPaths.forEach { (id,path)->map.put(id,path) }; restoredFolders.forEach { map.put("folder:"+it,it) }; saveFolderMap(map) }; success=true
        } finally { staged.forEach { it.first.delete() }; if(!success) published.forEach { it.delete() } }
    }
}
