package com.brixavier.tskr.scheduler

import android.content.Intent
import android.net.Uri

enum class AlarmPurpose(val stage: String, val bit: Int) {
    ADVANCE_WEEK(ReminderScheduler.STAGE_7_DAYS, 1),
    ADVANCE_DAY(ReminderScheduler.STAGE_24_HOURS, 2),
    DUE(ReminderScheduler.STAGE_DUE_NOW, 4),
    SNOOZE(ReminderScheduler.STAGE_DUE_NOW, 8),
    ACTIVITY_CHECK("ACTIVITY_CHECK", 16)
}

data class AlarmIdentity(val kind: String, val ownerId: String, val purpose: AlarmPurpose) {
    fun uri(): Uri = Uri.Builder().scheme("tskr").authority("alarm").appendPath("v1")
        .appendPath(kind).appendPath(ownerId).appendPath(purpose.name).build()

    companion object {
        fun parse(uri: Uri?): AlarmIdentity? {
            if (uri?.scheme != "tskr" || uri.authority != "alarm") return null
            val parts = uri.pathSegments
            if (parts.size != 4 || parts[0] != "v1" || parts[1] !in setOf("occurrence", "template", "activity")) return null
            val purpose = AlarmPurpose.entries.firstOrNull { it.name == parts[3] } ?: return null
            if ((parts[1] == "activity") != (purpose == AlarmPurpose.ACTIVITY_CHECK)) return null
            return AlarmIdentity(parts[1], parts[2], purpose)
        }
    }
}

data class AlarmDelivery(val identity: AlarmIdentity, val generation: String) {
    fun bind(intent: Intent, route: String): Intent = intent.apply {
        data = identity.uri().buildUpon().appendQueryParameter("generation", generation)
            .appendQueryParameter("route", route).build()
    }

    companion object {
        const val EXTRA_GENERATION = "com.brixavier.tskr.ALARM_GENERATION"
        const val EXTRA_TRIGGER_MS = "com.brixavier.tskr.ALARM_TRIGGER_MS"

        fun read(intent: Intent): AlarmDelivery? {
            val identity = AlarmIdentity.parse(intent.data) ?: return null
            val generation = intent.data?.getQueryParameter("generation")
                ?: intent.getStringExtra(EXTRA_GENERATION) ?: return null
            return AlarmDelivery(identity, generation)
        }
    }
}
