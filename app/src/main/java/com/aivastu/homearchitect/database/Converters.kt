package com.aivastu.homearchitect.database

import androidx.room.TypeConverter
import com.aivastu.homearchitect.geometry.HouseDesign
import com.google.gson.Gson

class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromDesign(design: HouseDesign): String = gson.toJson(design)

    @TypeConverter
    fun toDesign(value: String): HouseDesign = gson.fromJson(value, HouseDesign::class.java)
}
