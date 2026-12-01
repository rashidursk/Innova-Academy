package com.mrvisiontech.innovaacademy

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

internal class SessionVault(context: Context) {
 private val prefs=context.getSharedPreferences("academy_session",Context.MODE_PRIVATE)
 private val alias="innova_session_v1"
 private fun key(): SecretKey {
  val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
  (store.getKey(alias,null) as? SecretKey)?.let { return it }
  return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
   init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
  }.generateKey()
 }
 @Synchronized fun save(host:String,refresh:String) {
  val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key())
  val bytes=cipher.doFinal(JSONObject().put("host",host).put("refresh_token",refresh).toString().toByteArray(Charsets.UTF_8))
  check(prefs.edit().putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).putString("data",Base64.encodeToString(bytes,Base64.NO_WRAP)).commit())
 }
 @Synchronized fun read():JSONObject? = runCatching {
  val data=prefs.getString("data",null) ?: return null
  val iv=Base64.decode(prefs.getString("iv",null) ?: return null,Base64.NO_WRAP)
  val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv))
  JSONObject(String(cipher.doFinal(Base64.decode(data,Base64.NO_WRAP)),Charsets.UTF_8))
 }.getOrElse { clear(); null }
 @Synchronized fun rotate(host:String,old:String,next:String):Boolean {
  val current=read() ?: return false
  if(current.optString("host")!=host || current.optString("refresh_token")!=old) return false
  save(host,next)
  return true
 }
 @Synchronized fun clear() { prefs.edit().clear().commit() }
}
