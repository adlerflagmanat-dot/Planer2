package com.example.planer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object TaskStore {
    private const val PREFS = "planer"
    private const val KEY = "tasks"

    fun load(context: Context): List<Task> {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        val arr = JSONArray(json)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Task(
                id = o.getInt("id"),
                title = o.getString("title"),
                dateTime = o.getLong("dateTime"),
                repeatMode = RepeatMode.valueOf(o.optString("repeatMode", "ONCE")),
                done = o.optBoolean("done", false)
            )
        }
    }

    fun save(context: Context, tasks: List<Task>) {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("dateTime", t.dateTime)
                    .put("repeatMode", t.repeatMode.name)
                    .put("done", t.done)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }
}
