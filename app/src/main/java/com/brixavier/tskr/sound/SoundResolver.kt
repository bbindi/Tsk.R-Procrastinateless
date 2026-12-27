package com.brixavier.tskr.sound

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri

object SoundResolver {

    /**
     * Maps a Tsk.R sound picker category to the Android [RingtoneManager] type constant.
     */
    fun ringtoneManagerType(category: SoundSourceCategory): Int = when (category) {
        SoundSourceCategory.ALARM -> RingtoneManager.TYPE_ALARM
        SoundSourceCategory.RINGTONE -> RingtoneManager.TYPE_RINGTONE
        SoundSourceCategory.NOTIFICATION -> RingtoneManager.TYPE_NOTIFICATION
    }

    /**
     * Resolves default system Uri for the specified SoundType.
     */
    fun getDefaultSystemUri(type: SoundType): Uri {
        val alarmDefault = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        return when (type) {
            SoundType.NORMAL -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: alarmDefault
            SoundType.TIMER_END -> alarmDefault
            SoundType.IMPORTANT -> alarmDefault
            SoundType.MISSION_MODE -> alarmDefault
        }
    }

    /**
     * Resolves sound Uri from stored preferences with fallback to default system Uri.
     */
    fun resolveSoundUri(context: Context, store: SoundPreferenceStore, type: SoundType): Uri {
        val storedUriString = store.getSoundUri(type)
        if (!storedUriString.isNullOrBlank()) {
            try {
                val parsedUri = Uri.parse(storedUriString)
                if (isUriResolvable(context, parsedUri)) {
                    return parsedUri
                }
            } catch (_: Exception) {
                // Fallback to default
            }
        }
        return getDefaultSystemUri(type)
    }

    /**
     * Resolves human-readable title for a sound Uri or fallback.
     */
    fun getSoundTitle(context: Context, uri: Uri?): String {
        if (uri == null) return "System Default"
        return try {
            val ringtone = RingtoneManager.getRingtone(context, uri)
            ringtone?.getTitle(context) ?: "Custom Sound"
        } catch (_: Exception) {
            "Custom Sound"
        }
    }

    private fun isUriResolvable(context: Context, uri: Uri): Boolean {
        return try {
            if (RingtoneManager.isDefault(uri)) {
                val defaultType = RingtoneManager.getDefaultType(uri)
                return RingtoneManager.getActualDefaultRingtoneUri(context, defaultType) != null
            }
            // Directly verify the underlying media/content asset exists rather than relying solely
            // on RingtoneManager.getRingtone(), which can silently substitute a fallback ringtone.
            val accessible = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            if (!accessible) return false
            RingtoneManager.getRingtone(context, uri) != null
        } catch (_: Exception) {
            false
        }
    }
}
