package com.fikriardyant.macchanger.core

object InterfaceParser {
    private val LINK_LINE_REGEX = Regex(
        """^\d+:\s+([^:@\s]+)(?:@[^\s:]+)?:\s+<([^>]*)>.*?\bstate\s+(\w+).*?\blink/ether\s+([0-9a-fA-F:]{17})"""
    )
    private val ADDR_LINE_REGEX = Regex(
        """^\d+:\s+([^\s]+)\s+inet\s+(\d+\.\d+\.\d+\.\d+)/\d+"""
    )

    fun parseIpLinkOutput(
        ipLinkOutput: String,
        ipAddrOutput: String = "",
        wifiOnly: Boolean = true
    ): List<NetworkInterfaceInfo> {
        val ipv4ByIface = parseIpAddrOutput(ipAddrOutput)
        val result = mutableListOf<NetworkInterfaceInfo>()

        ipLinkOutput.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { line ->
                val match = LINK_LINE_REGEX.find(line) ?: return@forEach
                val name = match.groupValues[1]
                val flags = match.groupValues[2].split(",")
                val state = match.groupValues[3]
                val mac = match.groupValues[4].uppercase()

                if (name == "lo") return@forEach
                if (wifiOnly && !isWifiInterface(name)) return@forEach

                val isUp = state.equals("UP", ignoreCase = true) || flags.contains("UP")
                result.add(
                    NetworkInterfaceInfo(
                        name = name,
                        currentMac = mac,
                        isUp = isUp,
                        ipv4Address = ipv4ByIface[name]
                    )
                )
            }

        return result.sortedWith(compareByDescending<NetworkInterfaceInfo> { it.name == "wlan0" }.thenBy { it.name })
    }

    private fun parseIpAddrOutput(ipAddrOutput: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        ipAddrOutput.lineSequence()
            .map { it.trim() }
            .forEach { line ->
                val match = ADDR_LINE_REGEX.find(line) ?: return@forEach
                val name = match.groupValues[1]
                val ip = match.groupValues[2]
                map.putIfAbsent(name, ip)
            }
        return map
    }

    private fun isWifiInterface(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith("wlan") || lower.startsWith("wifi") || lower.startsWith("swlan")
    }
}
