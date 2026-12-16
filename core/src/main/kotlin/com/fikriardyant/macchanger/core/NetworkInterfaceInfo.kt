package com.fikriardyant.macchanger.core

data class NetworkInterfaceInfo(
    val name: String,
    val currentMac: String,
    val isUp: Boolean,
    val ipv4Address: String? = null,
    val ssid: String? = null
)
