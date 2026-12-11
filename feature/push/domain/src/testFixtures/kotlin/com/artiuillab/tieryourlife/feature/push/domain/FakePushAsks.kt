package com.artiuillab.tieryourlife.feature.push.domain

class FakePushAsks(var record: AskRecord = AskRecord(), var today: Long = 1, var systemMayAsk: Boolean = true) : PushAsks {
    override fun listFinished() {
        record = record.copy(finished = record.finished + 1)
    }

    override fun take(moment: AskMoment): Boolean {
        if (!PushAsks.offered(moment, record, today, systemMayAsk)) return false
        record = record.copy(lastShownDay = today)
        return true
    }

    override fun dismiss() {
        record = record.copy(dismissed = true)
    }
}
