package com.mytool.fakegpsoffice.data

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class Point(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val latitude: Double,
    val longitude: Double
)
