package com.atools.app.data

data class ChargeDevice(
    val id: Long = 0L,
    val name: String,
    val photoPath: String?,
    val createdAt: Long,
    val lastChargedAt: Long?,
)

data class ChargeRecord(
    val id: Long = 0L,
    val deviceId: Long,
    val chargedAt: Long,
)
