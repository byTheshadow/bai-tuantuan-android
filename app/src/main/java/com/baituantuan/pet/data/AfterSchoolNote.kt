package com.baituantuan.pet.data

import android.content.Context
import com.baituantuan.pet.R
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class SchoolNoteEvent(val text: String, val thought: String)

data class AfterSchoolNote(
    val date: LocalDate,
    val greeting: String,
    val events: List<SchoolNoteEvent>,
    val review: String,
    val tomorrow: String,
    val closing: String,
    val touchLines: List<String>
)

/** A date always selects the same fictional school diary, including after an app restart. */
class AfterSchoolNoteRepository(context: Context) {
    private val sections: JSONObject = context.resources.openRawResource(R.raw.after_school_note_v1)
        .bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()).getJSONObject("sections") }

    fun noteFor(date: LocalDate): AfterSchoolNote {
        val seed = date.toEpochDay().toInt()
        fun choose(section: String, salt: Int): String {
            val items = sections.getJSONArray(section)
            return items.getJSONObject(Math.floorMod(seed + salt, items.length())).getString("text")
        }
        val eventItems = sections.getJSONArray("eventCards")
        val first = Math.floorMod(seed, eventItems.length())
        val events = (0 until 3).map { index ->
            val item = eventItems.getJSONObject((first + index * 7) % eventItems.length())
            SchoolNoteEvent(item.getString("text"), item.getString("thought"))
        }
        return AfterSchoolNote(
            date = date,
            greeting = choose("greetings", 0),
            events = events,
            review = choose("gentleReviews", 2),
            tomorrow = choose("tomorrowPromises", 3),
            closing = choose("closings", 5),
            touchLines = sections.getJSONArray("petTouches").texts()
        )
    }

    private fun JSONArray.texts(): List<String> =
        (0 until length()).map { getJSONObject(it).getString("text") }
}
