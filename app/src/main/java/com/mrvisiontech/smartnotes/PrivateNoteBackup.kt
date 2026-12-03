package com.mrvisiontech.smartnotes

import android.content.Context
import android.net.Uri
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object PrivateNoteBackup {
    const val MAX = 4 * 1024 * 1024
    private const val MAGIC = "MRPrivateNotes1"
    private fun cipher(mode:Int,password:CharArray,salt:ByteArray,iv:ByteArray):Cipher {
        val spec=PBEKeySpec(password,salt,600000,256)
        val bytes=try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
        return try { Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode,SecretKeySpec(bytes,"AES"),GCMParameterSpec(128,iv));updateAAD(MAGIC.toByteArray(Charsets.UTF_8)) } } finally { bytes.fill(0) }
    }
    fun write(context:Context,uri:Uri,password:CharArray,data:ByteArray){
        require(data.size<=MAX){"Private notes exceed 4 MB backup limit"}
        val random=SecureRandom();val salt=ByteArray(16).also{random.nextBytes(it)};val iv=ByteArray(12).also{random.nextBytes(it)}
        val encrypted=cipher(Cipher.ENCRYPT_MODE,password,salt,iv).doFinal(data)
        DataOutputStream(context.contentResolver.openOutputStream(uri,"wt")?:error("Cannot open backup")).use { out -> out.writeUTF(MAGIC);out.write(salt);out.write(iv);out.writeInt(encrypted.size);out.write(encrypted) }
    }
    fun read(context:Context,uri:Uri,password:CharArray):ByteArray = DataInputStream(context.contentResolver.openInputStream(uri)?:error("Cannot open backup")).use { input ->
        require(input.readUTF()==MAGIC){"Invalid private note backup"};val salt=ByteArray(16);input.readFully(salt);val iv=ByteArray(12);input.readFully(iv)
        val size=input.readInt();require(size in 16..(MAX+16));val encrypted=ByteArray(size);input.readFully(encrypted);require(input.read()==-1){"Invalid backup length"}
        cipher(Cipher.DECRYPT_MODE,password,salt,iv).doFinal(encrypted)
    }
}
