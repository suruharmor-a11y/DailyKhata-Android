package com.dailykhata.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.gson.Gson
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CloudSession(val accessToken:String,val userId:String)

class DailyKhataCloud(private val context:Context) {
    private val base="https://vqxknvxqtykgczqrdduk.supabase.co"
    private val anon="sb_publishable_p9WU9_pPIqiAoG6eK9xMIA_3cXVAOlm"
    private val prefs=context.getSharedPreferences("dailykhata_cloud",Context.MODE_PRIVATE)
    private val gson=Gson()
    fun hasSession()=prefs.getString("access_token",null)!=null
    fun email()=prefs.getString("email","") ?: ""
    fun signOut(){prefs.edit().clear().apply()}
    suspend fun authenticate(email:String,password:String,create:Boolean):String=withContext(Dispatchers.IO){
        require(email.contains("@") && password.length>=6){"ईमेल और कम से कम 6 अक्षर का पासवर्ड दर्ज करें"}
        val endpoint=if(create)"/auth/v1/signup" else "/auth/v1/token?grant_type=password"
        val result=request("POST",endpoint,JSONObject().put("email",email.trim()).put("password",password).toString(),null)
        val json=JSONObject(result)
        val token=json.optString("access_token")
        val user=json.optJSONObject("user") ?: json
        val uid=user.optString("id")
        require(token.isNotBlank() && uid.isNotBlank()){json.optString("msg",json.optString("message","लॉगिन पूरा नहीं हुआ। ईमेल सत्यापन आवश्यक हो सकता है।"))}
        prefs.edit().putString("access_token",token).putString("user_id",uid).putString("email",email.trim()).apply()
        "लॉगिन सफल: ${email.trim()}"
    }
    suspend fun sync(repository:KhataRepository):String=withContext(Dispatchers.IO){
        val token=prefs.getString("access_token",null) ?: error("पहले लॉगिन करें")
        val uid=prefs.getString("user_id",null) ?: error("सेशन उपलब्ध नहीं")
        val snapshot=repository.createBackupSnapshot()
        val payload=gson.toJson(snapshot)
        val body=JSONObject().put("user_id",uid).put("payload",JSONObject(payload)).put("device_updated_at",java.time.Instant.now().toString()).toString()
        request("POST","/rest/v1/user_backups?on_conflict=user_id",body,token,"resolution=merge-duplicates,return=minimal")
        "क्लाउड बैकअप सफल • ${snapshot.transactions.size} लेन-देन • ${snapshot.parties.size} ग्राहक"
    }
    private fun request(method:String,path:String,body:String?,token:String?,prefer:String?=null):String{
        val conn=(URL(base+path).openConnection() as HttpURLConnection).apply{
            requestMethod=method; connectTimeout=15000; readTimeout=20000
            setRequestProperty("apikey",anon); setRequestProperty("Authorization","Bearer ${token ?: anon}")
            setRequestProperty("Content-Type","application/json")
            if(prefer!=null)setRequestProperty("Prefer",prefer)
            if(body!=null){doOutput=true;outputStream.use{it.write(body.toByteArray(Charsets.UTF_8))}}
        }
        val code=conn.responseCode
        val stream=if(code in 200..299)conn.inputStream else conn.errorStream
        val response=stream?.bufferedReader()?.use{it.readText()} ?: ""
        conn.disconnect()
        if(code !in 200..299) error("Cloud error $code: ${runCatching{JSONObject(response).optString("message",response)}.getOrDefault(response)}")
        return response
    }
}
