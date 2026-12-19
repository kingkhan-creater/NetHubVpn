package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_sharing_settings")
data class CachedSharingSettingsEntity(
    @PrimaryKey val userId: String,
    val sharingEnabled: Boolean = false,
    val dailyCapMb: Long = 2048L,
    val weeklyCapMb: Long = 10240L,
    val monthlyCapMb: Long = 40960L,
    val maxBandwidthMbps: Long = 25L,
    val wifiOnly: Boolean = true,
    val mobileDataAllowed: Boolean = false,
    val chargingOnly: Boolean = false,
    val pauseOnLowBattery: Boolean = true,
    val pauseOnCapReached: Boolean = true,
    val allowedStartHour: Long = 0L,
    val allowedEndHour: Long = 23L,
    val sessionStatus: String = "OFF",
    val consentVersion: String = "",
    val pendingSync: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_telemetry_cache")
data class LocalTelemetryCacheEntity(
    @PrimaryKey val dayKey: String,
    val userId: String,
    val ingressBytes: Long = 0L,
    val egressBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val estimatedCredits: Long = 0L,
    val pendingSync: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)
