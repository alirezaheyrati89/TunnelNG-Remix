package com.v2ray.ang.dto

import java.io.Serializable

data class LiveVpnTelemetry(
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val pingMillis: Long = 0L,
) : Serializable {
    companion object {
        private const val serialVersionUID = 1L
    }
}
