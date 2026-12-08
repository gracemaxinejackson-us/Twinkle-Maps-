package com.example.model

import kotlinx.serialization.Serializable

@Serializable
data class CruisePin(
  val id: String,
  val latitude: Double,
  val longitude: Double,
  val title: String = "Spotted Holiday Lights",
  val addressLabel: String = "",
  val neighborhood: String = "",
  val note: String = "",
  val droppedAtMillis: Long = System.currentTimeMillis(),
  val publishedDisplayId: String? = null,
)
