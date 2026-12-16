package com.fikriardyant.macchanger.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ProfileStoreSerializer {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(profiles: List<MacProfile>): String = json.encodeToString(profiles)

    fun decode(raw: String): Result<List<MacProfile>> {
        if (raw.isBlank()) return Result.success(emptyList())
        return runCatching { json.decodeFromString<List<MacProfile>>(raw) }
    }
}
