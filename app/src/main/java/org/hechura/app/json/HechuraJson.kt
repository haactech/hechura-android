package org.hechura.app.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

/** API JSON: snake_case, unknown keys ignored, nulls omitted on encode. */
val HechuraJson: Json = Json {
    namingStrategy = JsonNamingStrategy.SnakeCase
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = false
    isLenient = true
}

/**
 * On-device files use camelCase, matching the iOS `JSONEncoder` that writes
 * `saved_looks.json` (no snake_case conversion, ISO-8601 dates).
 */
val StorageJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}
