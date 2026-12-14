package com.eva.lead.capture.data.local.converter

import androidx.annotation.Keep
import androidx.room.TypeConverter
import com.eva.lead.capture.domain.model.LeadFormData
import com.google.gson.Gson

@Keep
class Converters {

    @TypeConverter
    fun fromStringList(value: List<String>?): String {
        return Gson().toJson(value)
    }

    @TypeConverter
    fun toStringList(value: String): List<String>? {
        return Gson().fromJson(value, Array<String>::class.java)?.toList()
    }

    @TypeConverter
    fun fromRoomClass(value: LeadFormData): String {
        return Gson().toJson(value)
    }

    @TypeConverter
    fun toRoomClass(value: String): LeadFormData {
        return Gson().fromJson(value, LeadFormData::class.java)
    }
}