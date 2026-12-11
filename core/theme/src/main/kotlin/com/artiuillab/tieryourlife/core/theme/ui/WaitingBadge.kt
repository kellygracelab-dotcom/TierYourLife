package com.artiuillab.tieryourlife.core.theme.ui

import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.artiuillab.tieryourlife.core.theme.R

/**
 * How much waits for staff: provided once at the top of the app, read by the
 * home bar, the rail and Settings. Zero for everyone else, and then no badge.
 */
val LocalAdminWaiting = compositionLocalOf { 0 }

/**
 * Claude Design's counter (11.12): error red, 16 tall, 11 medium, "99+" past 99;
 * nothing at all at zero. Silent: whatever wears it says "3 waiting" in words.
 */
@Composable
fun WaitingBadge(waiting: Int, modifier: Modifier = Modifier) {
    if (waiting <= 0) return
    Badge(
        containerColor = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
        modifier = modifier.testTag(WAITING_BADGE).clearAndSetSemantics {},
    ) {
        Text(
            text = if (waiting > MOST_SHOWN) "$MOST_SHOWN+" else "$waiting",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** "3 waiting", for TalkBack and the Admin row. */
@Composable
fun waitingText(waiting: Int): String = pluralStringResource(R.plurals.admin_waiting, waiting, waiting)

const val WAITING_BADGE = "waiting_badge"
private const val MOST_SHOWN = 99
