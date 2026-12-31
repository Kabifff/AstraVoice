package com.kabifff.astravoice

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object CoffeeTalkModelDiscovery {
 data class Model(val id: String, val name: String)
 fun list(context: Context): List<Model> {
  val key = SecureKeys(context).get("CoffeeTalk")
  require(!key.isNullOrBlank()) { "Save CoffeeTalk API key first" }
  val conn = URL("http", "127.0.0.1", 11500, "/v1/models").openConnection() as HttpURLConnection
  conn.connectTimeout = 3000
  conn.readTimeout = 10000
  conn.instanceFollowRedirects = false
  conn.setRequestProperty("Authorization", "Bearer $key")
  try {
   check(conn.responseCode == 200) { "Model discovery HTTP ${conn.responseCode}" }
   val body = conn.inputStream.bufferedReader().use { it.readText().take(100000) }
   val array = JSONObject(body).getJSONArray("data")
   return (0 until array.length()).map { i ->
    val obj = array.getJSONObject(i)
    Model(obj.getString("id"), obj.optString("name", obj.getString("id")))
   }
  } finally { conn.disconnect() }
 }
}
