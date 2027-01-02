package com.samiiino.gallery.tools

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class Tagged(val tags: List<String>, val note: String)

/** Labels and notes, kept inside the app and keyed by the file's library address. */
internal class TagStore(context: Context) {
    private val stored = context.getSharedPreferences("gallery_tags", Context.MODE_PRIVATE)

    fun get(uri: String): Tagged = read(stored.getString(uri, null))

    fun set(uri: String, value: Tagged) {
        if (value.tags.isEmpty() && value.note.isBlank()) stored.edit().remove(uri).apply()
        else stored.edit().putString(uri,
            JSONObject().put("tags", JSONArray(value.tags)).put("note", value.note).toString()).apply()
    }

    fun all(): Map<String, Tagged> = stored.all.mapValues { read(it.value as? String) }

    private fun read(text: String?): Tagged {
        if (text == null) return Tagged(emptyList(), "")
        return try {
            val json = JSONObject(text)
            val tags = json.optJSONArray("tags")
            Tagged(List(tags?.length() ?: 0) { tags!!.getString(it) }, json.optString("note"))
        } catch (_: JSONException) {
            Tagged(emptyList(), "")
        }
    }
}
