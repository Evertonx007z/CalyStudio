package com.caly.studio.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object CalyProjectSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(project: CalyProject): String = json.encodeToString(project)

    fun decode(rawJson: String): CalyProject = json.decodeFromString(rawJson)
}
