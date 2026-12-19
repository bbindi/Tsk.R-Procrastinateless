package com.brixavier.tskr.ui

import com.brixavier.tskr.data.backup.RecoveryFailure
import com.brixavier.tskr.data.backup.RecoveryResult
import org.junit.Assert.*
import org.junit.Test

class BackupStatusTextTest {
    @Test fun committedPendingRecoveryNeverLooksCancelledOrFullyReconciled() {
        assertEquals("Your data is restored. Some reminders are still being set up.",
            restoreMessage(RecoveryResult.Committed(true, false)))
        assertEquals("Your data is restored. Widgets are still refreshing.",
            restoreMessage(RecoveryResult.Committed(false, true)))
        assertTrue(restoreMessage(RecoveryResult.Failed(RecoveryFailure.NONEMPTY_DESTINATION))
            .contains("existing commitments or plans"))
    }
}
