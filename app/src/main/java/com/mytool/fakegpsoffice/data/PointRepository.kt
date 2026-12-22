package com.mytool.fakegpsoffice.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class PointRepository(context: Context) {

    private val file = File(context.filesDir, FILE_NAME)
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun loadAll(): MutableList<Point> {
        if (!file.exists()) return mutableListOf()
        return runCatching {
            json.decodeFromString<List<Point>>(file.readText()).toMutableList()
        }.getOrElse { mutableListOf() }
    }

    fun saveAll(points: List<Point>) {
        // Atomic-ish write via temp file prevents partial JSON on sudden kill.
        val tmp = File(file.parentFile, "$FILE_NAME.tmp")
        tmp.writeText(json.encodeToString(points))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }

    fun add(name: String, latitude: Double, longitude: Double): Point {
        val list = loadAll()
        val point = Point(name = name.trim(), latitude = latitude, longitude = longitude)
        list.add(point)
        saveAll(list)
        return point
    }

    fun rename(id: String, newName: String): List<Point> {
        val list = loadAll().map {
            if (it.id == id) it.copy(name = newName.trim()) else it
        }
        saveAll(list)
        return list
    }

    fun delete(id: String): List<Point> {
        val list = loadAll().filterNot { it.id == id }
        saveAll(list)
        return list
    }

    companion object {
        private const val FILE_NAME = "saved_points.json"
    }
}
