package com.docknd.sovran
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Keystore-backed secret storage. Ciphertext+IV live in private prefs; the AES key never leaves Android Keystore. */
object Vault {
 private const val ALIAS="sovran_vault_v1"
 private fun key():SecretKey{
  val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  (ks.getEntry(ALIAS,null) as? KeyStore.SecretKeyEntry)?.let{return it.secretKey}
  val gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
  gen.init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
   .setKeySize(256).build())
  return gen.generateKey()
 }
 fun put(ctx:Context,name:String,value:String){
  val prefs=ctx.getSharedPreferences("sovran_vault",Context.MODE_PRIVATE)
  if(value.isEmpty()){prefs.edit().remove(name).commit();return}
  val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
  val blob=cipher.iv+cipher.doFinal(value.toByteArray(Charsets.UTF_8))
  check(prefs.edit().putString(name,Base64.encodeToString(blob,Base64.NO_WRAP)).commit()){"Vault write failed"}
 }
 fun get(ctx:Context,name:String):String{
  val raw=ctx.getSharedPreferences("sovran_vault",Context.MODE_PRIVATE).getString(name,null)?:return ""
  return runCatching{
   val blob=Base64.decode(raw,Base64.NO_WRAP);require(blob.size>12){"corrupt vault entry"};val iv=blob.copyOfRange(0,12);val data=blob.copyOfRange(12,blob.size)
   val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv))
   String(cipher.doFinal(data),Charsets.UTF_8)}.getOrDefault("")
 }
 /** One-time migration from plaintext prefs; plaintext copy is removed. */
 fun migrate(ctx:Context,legacyName:String,vaultName:String):String{
  val existing=get(ctx,vaultName);if(existing.isNotEmpty())return existing
  val prefs=ctx.getSharedPreferences("sovran",Context.MODE_PRIVATE)
  val legacy=prefs.getString(legacyName,"")?:""
  if(legacy.isNotEmpty()){put(ctx,vaultName,legacy);prefs.edit().remove(legacyName).apply()}
  return legacy
 }
}
