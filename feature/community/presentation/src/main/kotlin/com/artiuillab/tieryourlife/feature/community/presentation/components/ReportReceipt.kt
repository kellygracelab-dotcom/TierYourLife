package com.artiuillab.tieryourlife.feature.community.presentation.components

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Told whether the server took a report: true once it did, false when it would not or could not. */
typealias OnFiled = (Boolean) -> Unit

/** A report on its way: what it is about, and whether the server took it yet (Codex AU16). */
@Stable
class ReportReceipt<T>(val about: T) {
    var sent by mutableStateOf(false)
        internal set
}

/**
 * Sends a report through [send] and keeps its receipt here: on its way until
 * the server answers, then sent; gone if the server would not take it, the
 * reason said where the screen says such things.
 */
internal fun <T> MutableState<ReportReceipt<T>?>.file(about: T, send: (OnFiled) -> Unit) {
    val receipt = ReportReceipt(about)
    value = receipt
    send { filed ->
        if (filed) {
            receipt.sent = true
        } else if (value === receipt) {
            value = null
        }
    }
}
