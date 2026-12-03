package com.artiuillab.tieryourlife.feature.account.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** The rules this app can show, by the version the proxy names them with (CONTRACT.md, "Rules for public content"). */
const val PUBLIC_RULES_VERSION = "2026-12-03"

/**
 * The person's side of the rules for public content: while a public contribution waits for them,
 * [asking] names the version, and a screen shows the rules and gives the [answer].
 */
interface PublicRulesConsent {
    /** The version waiting for an answer, or null when nothing is. */
    val asking: StateFlow<String?>

    fun answer(accepted: Boolean)

    /** A screen that can show the rules while it stays attached; with none, nothing is asked and nothing public goes. */
    fun attach(): AutoCloseable
}
