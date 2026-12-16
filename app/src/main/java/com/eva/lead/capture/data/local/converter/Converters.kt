package com.eva.lead.capture.data.local.converter

import androidx.annotation.Keep
import androidx.room.TypeConverter
import com.eva.lead.capture.domain.model.LeadFormData
import com.eva.lead.capture.domain.model.LeadQuickNote
import com.eva.lead.capture.domain.model.SavedQuestionAnswer
import com.google.gson.Gson
import org.json.JSONObject

@Keep
class Converters {

    companion object {
        private val gson = Gson()
    }

    @TypeConverter
    fun fromStringList(value: List<String>?): String {
        return gson.toJson(value)
    }

    @TypeConverter
    fun toStringList(value: String): List<String>? {
        return gson.fromJson(value, Array<String>::class.java)?.toList()
    }

    @TypeConverter
    fun fromRoomClass(value: LeadFormData): String {
        return gson.toJson(value)
    }

    @TypeConverter
    fun toRoomClass(value: String): LeadFormData {
        return gson.fromJson(value, LeadFormData::class.java)
    }

    @TypeConverter
    fun fromStringMap(value: Map<String, String>?): String? {
        return value?.let { gson.toJson(it) }
    }

    @TypeConverter
    fun toStringMap(value: String?): Map<String, String>? {
        if (value.isNullOrBlank() || value == "null") return null
        return runCatching {
            val jsonObject = JSONObject(value)
            val result = linkedMapOf<String, String>()
            val keys = jsonObject.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                result[key] = jsonObject.optString(key)
            }
            result
        }.getOrNull()
    }

    @TypeConverter
    fun fromLeadQuickNoteList(value: List<LeadQuickNote>?): String? {
        return value?.let { gson.toJson(it) }
    }

    @TypeConverter
    fun toLeadQuickNoteList(value: String?): List<LeadQuickNote>? {
        if (value.isNullOrBlank() || value == "null") return null
        return runCatching {
            gson.fromJson(value, Array<LeadQuickNote>::class.java)?.toList()
        }.getOrNull()
    }

    @TypeConverter
    fun fromSavedAnswerList(value: List<SavedQuestionAnswer>?): String? {
        return value?.let { gson.toJson(it) }
    }

    @TypeConverter
    fun toSavedAnswerList(value: String?): List<SavedQuestionAnswer>? {
        if (value.isNullOrBlank() || value == "null") return null
        return runCatching {
            gson.fromJson(value, Array<SavedQuestionAnswer>::class.java)?.toList()
        }.getOrNull()
    }
}