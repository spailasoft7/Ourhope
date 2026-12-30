package com.spaila.ourhope.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class WishCategory(val key: String, val label: String) {
    PLACE("place", "Place"),
    ACTIVITY("activity", "Activity"),
    EVENT("event", "Event"),
    GOAL("goal", "Goal");

    companion object {
        fun fromKey(key: String): WishCategory = values().firstOrNull { it.key == key } ?: GOAL
    }
}

enum class WishStatus(val key: String, val label: String) {
    PLANNED("planned", "Planned"),
    COMPLETED("completed", "Completed");

    companion object {
        fun fromKey(key: String): WishStatus = values().firstOrNull { it.key == key } ?: PLANNED
    }
}

data class LookForwardItem(
    val id: Long,
    val title: String,
    val category: WishCategory,
    val status: WishStatus,
    val notes: String
)

// Saved privately in look_forward.json (never touches journal.json or gallery.json)
object LookForwardStore {
    private fun file(context: Context) = File(context.filesDir, "look_forward.json")

    fun load(context: Context): List<LookForwardItem> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(f.readText())
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                LookForwardItem(
                    id = o.getLong("id"),
                    title = o.optString("title", ""),
                    category = WishCategory.fromKey(o.optString("category", "goal")),
                    status = WishStatus.fromKey(o.optString("status", "planned")),
                    notes = o.optString("notes", "")
                )
            }
        }.getOrElse {
            f.copyTo(File(context.filesDir, "look_forward_damaged_${System.currentTimeMillis()}.json"), true)
            emptyList()
        }
    }

    fun save(context: Context, items: List<LookForwardItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("category", item.category.key)
                    .put("status", item.status.key)
                    .put("notes", item.notes)
            )
        }
        val temp = File(context.filesDir, "look_forward.tmp")
        temp.writeText(array.toString())
        temp.renameTo(file(context))
    }
}
