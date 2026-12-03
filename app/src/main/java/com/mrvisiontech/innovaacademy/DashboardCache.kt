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

internal class DashboardCache(context: Context, namespace: String = "dashboard") {
 private val prefs=context.getSharedPreferences("academy_${namespace}_cache",Context.MODE_PRIVATE)
 private val alias="innova_dashboard_v1"
 private fun key(): SecretKey {
  val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
  (store.getKey(alias,null) as? SecretKey)?.let { return it }
  return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
   init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
  }.generateKey()
 }
 private fun scope(host:String,role:String,token:String):String? = runCatching {
  val uid=java.util.UUID.fromString(JSONObject(String(Base64.decode(token.split(".")[1],Base64.URL_SAFE or Base64.NO_WRAP),Charsets.UTF_8)).getString("sub")).toString()
  "$host|$role|$uid"
 }.getOrNull()
 @Synchronized fun read(host:String,role:String,token:String):JSONObject? = runCatching {
  val expected=scope(host,role,token) ?: return null
  val raw=prefs.getString("data",null) ?: return null
  val iv=Base64.decode(prefs.getString("iv",null) ?: return null,Base64.NO_WRAP)
  val cipher=Cipher.getInstance("AES/GCM/NoPadding")
  cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv))
  val value=JSONObject(String(cipher.doFinal(Base64.decode(raw,Base64.NO_WRAP)),Charsets.UTF_8))
  val age=System.currentTimeMillis()-value.getLong("time")
  if(value.getString("scope")==expected && age in 0L..86400000L) value else null
 }.getOrNull()
 @Synchronized fun save(host:String,role:String,token:String,data:JSONObject,time:Long) {
  runCatching {
   val owner=scope(host,role,token) ?: return
   val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key())
   val raw=cipher.doFinal(JSONObject().put("scope",owner).put("time",time).put("metrics",data).toString().toByteArray(Charsets.UTF_8))
   prefs.edit().putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).putString("data",Base64.encodeToString(raw,Base64.NO_WRAP)).commit()
  }
 }
 @Synchronized fun clear() { prefs.edit().clear().commit() }
}
