package com.artiuillab.tieryourlife.core.network

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/** Its failures name no input: they reach the error reports, and a person's own words must not. */
@OptIn(ExperimentalSerializationApi::class)
val networkJson = Json {
    ignoreUnknownKeys = true
    exceptionsWithDebugInfo = false
}
