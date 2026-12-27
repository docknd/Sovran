package com.docknd.sovran
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class Persona(val site:String,val alias:String,val displayName:String,val password:String,val createdAt:Long)
/** Pure, unit-testable generation. An invented email cannot receive verification mail,
 *  so Sovran never fabricates a working alias: the user supplies an alias-service /
 *  catch-all / manual alias, Sovran generates only name + strong password on-device. */
object PersonaGen{
 private val rnd=SecureRandom()
 private val first=listOf("Alex","Jordan","Sam","Taylor","Casey","Robin","Jamie","Morgan")
 private val last=listOf("Reed","Vale","North","Field","Stone","Hart","Lane","Brooke")
 fun displayName()="${first[rnd.nextInt(first.size)]} ${last[rnd.nextInt(last.size)]}"
 fun password(len:Int=20):String{
  val groups=listOf("ABCDEFGHJKLMNPQRSTUVWXYZ","abcdefghijkmnpqrstuvwxyz","23456789","!@#%*-_")
  val all=groups.joinToString("")
  val chars=(groups.map{it[rnd.nextInt(it.length)]}+List(maxOf(0,len-groups.size)){all[rnd.nextInt(all.length)]}).toMutableList()
  for(i in chars.indices.reversed()){val j=rnd.nextInt(i+1);val t=chars[i];chars[i]=chars[j];chars[j]=t}
  return chars.joinToString("")
 }
 fun validAlias(a:String)=a.isBlank()||Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(a.trim())
 fun siteGate(site:String):Gate=if(SafetyGate.check(site)==Gate.REFUSE)Gate.REFUSE else Gate.ALLOW
}
/** Persona Vault: per-site alias identity, AES-GCM Keystore vault, allowBackup=false.
 *  Passwords are reveal/copy only — Sovran never auto-fills a password field. */
object PersonaStore{
 private const val KEY="personas_v1"
 fun list(ctx:Context):List<Persona>{
  val raw=Vault.get(ctx,KEY);if(raw.isBlank())return emptyList()
  return runCatching{val arr=JSONArray(raw);(0 until arr.length()).map{val o=arr.getJSONObject(it)
   Persona(o.optString("site"),o.optString("alias"),o.optString("name"),o.optString("password"),o.optLong("createdAt"))}}.getOrDefault(emptyList())
 }
 private fun save(ctx:Context,list:List<Persona>){
  val arr=JSONArray();list.forEach{arr.put(JSONObject().put("site",it.site).put("alias",it.alias)
   .put("name",it.displayName).put("password",it.password).put("createdAt",it.createdAt))}
  Vault.put(ctx,KEY,arr.toString())
 }
 fun create(ctx:Context,site:String,alias:String):Result<Persona>{
  val s=site.trim();if(s.isBlank())return Result.failure(IllegalArgumentException("Enter a site name"))
  if(PersonaGen.siteGate(s)==Gate.REFUSE)return Result.failure(IllegalArgumentException("Refused: banking/payment/password sites never get a persona"))
  if(!PersonaGen.validAlias(alias))return Result.failure(IllegalArgumentException("Alias must be a real email alias you control (alias service / catch-all), or leave blank"))
  val p=Persona(s,alias.trim(),PersonaGen.displayName(),PersonaGen.password(),System.currentTimeMillis())
  save(ctx,list(ctx).filterNot{it.site.equals(s,true)}+p)
  if(list(ctx).none{it.site.equals(s,true)})return Result.failure(IllegalStateException("Vault save could not be verified"))
  return Result.success(p)
 }
 fun delete(ctx:Context,site:String){save(ctx,list(ctx).filterNot{it.site==site})}
}
