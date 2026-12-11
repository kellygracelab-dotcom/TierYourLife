package com.artiuillab.tieryourlife.feature.push.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.artiuillab.tieryourlife.feature.push.domain.AskMoment
import com.artiuillab.tieryourlife.feature.push.domain.AskRecord
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPushAsks internal constructor(
    private val prefs: PushPreferences,
    private val installedAt: () -> Long,
    private val today: () -> LocalDate,
    private val systemMayAsk: () -> Boolean,
) : PushAsks {

    @Inject
    constructor(@ApplicationContext context: Context, prefs: PushPreferences) : this(
        prefs = prefs,
        installedAt = { installTime(context) },
        today = LocalDate::now,
        systemMayAsk = { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permitted(context) },
    )

    override fun listFinished() {
        prefs.listsFinished += 1
    }

    override fun take(moment: AskMoment): Boolean {
        val day = today().toEpochDay()
        val record = AskRecord(
            dismissed = prefs.asksDismissed,
            lastShownDay = prefs.askShownDay,
            finished = prefs.listsFinished,
            installDay = Instant.ofEpochMilli(installedAt()).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay(),
        )
        if (!PushAsks.offered(moment, record, day, systemMayAsk())) return false
        prefs.askShownDay = day
        return true
    }

    override fun dismiss() {
        prefs.asksDismissed = true
    }

    private companion object {
        fun installTime(context: Context): Long = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        }.getOrDefault(0L)

        fun permitted(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
}
