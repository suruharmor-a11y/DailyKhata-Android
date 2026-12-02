package com.dailykhata.app
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
object BackupManager {
 private val gson=Gson()
 fun encryptJson(rows:List<KhataTransaction>,passphrase:String):ByteArray {
  require(passphrase.length>=8)
  val salt=ByteArray(16).also { SecureRandom().nextBytes(it) }; val nonce=ByteArray(12).also { SecureRandom().nextBytes(it) }
  val key=MessageDigest.getInstance("SHA-256").digest(passphrase.toByteArray()+salt)
  val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,nonce))
  return "DKA1".toByteArray()+salt+nonce+c.doFinal(gson.toJson(rows).toByteArray())
 }
 fun decryptJson(data:ByteArray,passphrase:String):List<KhataTransaction> {
  require(data.size>32 && String(data.copyOfRange(0,4))=="DKA1")
  val salt=data.copyOfRange(4,20); val nonce=data.copyOfRange(20,32)
  val key=MessageDigest.getInstance("SHA-256").digest(passphrase.toByteArray()+salt)
  val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,nonce))
  val type=object:TypeToken<List<KhataTransaction>>(){}.type
  return gson.fromJson(c.doFinal(data.copyOfRange(32,data.size)).toString(Charsets.UTF_8),type)
 }
}
