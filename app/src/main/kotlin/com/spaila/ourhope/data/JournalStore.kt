package com.spaila.ourhope.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class JournalEntry(val id: Long, val text: String)

// Entries are saved on the phone in the app's private journal.json
object JournalStore {
    private fun file(context: Context) = File(context.filesDir, "journal.json")

    fun load(context: Context): List<JournalEntry> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(f.readText())
            List(array.length()) {
                val o = array.getJSONObject(it)
                JournalEntry(o.getLong("id"), o.getString("text"))
            }
        }.getOrElse {
            // Keep a copy of a damaged file so a later save can't destroy it
            f.copyTo(File(context.filesDir, "journal_damaged_${System.currentTimeMillis()}.json"), true)
            emptyList()
        }
    }

    fun save(context: Context, entries: List<JournalEntry>) {
        val array = JSONArray()
        entries.forEach { array.put(JSONObject().put("id", it.id).put("text", it.text)) }
        // Write to a spare file first, so a crash can't leave half a journal
        val temp = File(context.filesDir, "journal.tmp")
        temp.writeText(array.toString())
        temp.renameTo(file(context))
    }
}
