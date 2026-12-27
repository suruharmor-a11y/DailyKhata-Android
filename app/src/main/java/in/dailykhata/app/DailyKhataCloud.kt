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
    fun phone()=prefs.getString("phone","") ?: ""
    fun signOut(){prefs.edit().clear().apply()}

    private fun normalizePhone(raw:String):String {
        val digits=raw.filter(Char::isDigit)
        val normalized=when {
            digits.length==10 -> "+91$digits"
            digits.length==12 && digits.startsWith("91") -> "+$digits"
            raw.trim().startsWith("+") && digits.length in 11..15 -> "+$digits"
            else -> error("सही मोबाइल नंबर दर्ज करें (भारत में 10 अंक)")
        }
        require(normalized.length in 11..16) { "मोबाइल नंबर सही नहीं है" }
        return normalized
    }

    suspend fun requestPhoneOtp(rawPhone:String):String=withContext(Dispatchers.IO) {
        val normalized=normalizePhone(rawPhone)
        request("POST","/auth/v1/otp",JSONObject().put("phone",normalized).put("create_user",true).toString(),null)
        prefs.edit().putString("pending_phone",normalized).apply()
        "OTP भेजने का अनुरोध सफल: $normalized"
    }

    suspend fun verifyPhoneOtp(rawPhone:String,otp:String):String=withContext(Dispatchers.IO) {
        val normalized=normalizePhone(rawPhone)
        require(otp.trim().length in 4..8 && otp.all(Char::isDigit)) { "SMS में आया सही OTP दर्ज करें" }
        val json=JSONObject(request("POST","/auth/v1/verify",
            JSONObject().put("phone",normalized).put("token",otp.trim()).put("type","sms").toString(),null))
        val token=json.optString("access_token")
        val user=json.optJSONObject("user") ?: error("लॉगिन उपयोगकर्ता नहीं मिला")
        val uid=user.optString("id")
        require(token.isNotBlank() && uid.isNotBlank()) { "OTP सत्यापन पूरा नहीं हुआ" }
        prefs.edit().putString("access_token",token).putString("user_id",uid)
            .putString("phone",normalized).remove("pending_phone").apply()
        "मोबाइल नंबर से लॉगिन सफल: $normalized"
    }

    suspend fun downloadBackupSnapshot():BackupSnapshot=withContext(Dispatchers.IO){
        val token=prefs.getString("access_token",null) ?: error("पहले मोबाइल नंबर से लॉगिन करें")
        val uid=prefs.getString("user_id",null) ?: error("सेशन उपलब्ध नहीं")
        require(uid.matches(Regex("[0-9a-fA-F-]{36}"))) { "क्लाउड उपयोगकर्ता पहचान अमान्य है" }
        val response=request("GET","/rest/v1/user_backups?select=payload&user_id=eq.$uid&limit=1",null,token)
        val rows=org.json.JSONArray(response)
        require(rows.length()>0) { "इस खाते के लिए क्लाउड बैकअप उपलब्ध नहीं है" }
        val payload=rows.getJSONObject(0).optJSONObject("payload") ?: error("क्लाउड बैकअप डेटा अमान्य है")
        val snapshot=requireNotNull(gson.fromJson(payload.toString(),BackupSnapshot::class.java)) { "क्लाउड बैकअप खाली है" }
        snapshot.validate()
        snapshot
    }

    suspend fun sync(repository:KhataRepository):String=withContext(Dispatchers.IO){
        val token=prefs.getString("access_token",null) ?: error("पहले मोबाइल नंबर से लॉगिन करें")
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
