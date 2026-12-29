package com.kabifff.astravoice

import org.json.JSONArray
import org.json.JSONObject

/** Strict, bounded protocol for the CoffeeTalk Ollama-compatible endpoint. */
object CoffeeTalkProtocol {
 fun request(model: String, question: String): String {
  require(model.isNotBlank() && model.length <= 200) { "Choose a valid CoffeeTalk model" }
  require(question.isNotBlank() && question.length <= 4000) { "Question must be 1 to 4000 characters" }
  return JSONObject().put("model", model.trim()).put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", question))).put("stream", false).toString()
 }
 fun response(body: String): String {
  require(body.length <= 200000) { "Response too large" }
  val json = JSONObject(body)
  if (json.has("error")) throw IllegalStateException("CoffeeTalk returned an error")
  val answer = json.optJSONObject("message")?.optString("content").orEmpty()
  check(answer.isNotBlank()) { "CoffeeTalk returned no answer" }
  return answer.take(3500)
 }
}
