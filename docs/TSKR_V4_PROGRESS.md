# Tsk.R V4 progress

## V4-00 · 2026-12-31 · Codex

- V4-00 **OWNER ACCEPTED AND CLOSED**. Source boundary and shared workspace accepted with the V3 release qualifications below. Last agent Codex.
- Shared worktree `C:\Users\bindi\Dev\R.Suite\Tsk.R-V4` on local `v4-development`.
- Source baseline and pre-checkpoint HEAD `0ed158245fa8c6b97153a14620d2daa07594ae87` in bbindi/Tsk.R-Procrastinateless. Local and GitHub version_three_worktree and peeled annotated tag v3.0.0-vc17 agree. Four linear commits after v3-development at 05c3e63fc3f455e97edf5512b40cce602a87e096.
- V4-00-C01 **OWNER ACCEPTED AND CLOSED** at `628331b9abb8037284241de03ad0279c091d845a`, verified on origin/v4-development.
- V4-A-00 **COMPLETE WITH FINDINGS · OWNER ACCEPTED**. See roadmap §5 V4-A for the approved contract.

## V4-A-01 · Codex

- **OWNER ACCEPTED — PASS WITH OBSERVATIONS AND CLOSED** at `5ee58950dfc3a9fc897954692666669f37c44ceb`. Instrumentation and physical-device checks deferred to integrated qualification.
- Exact pending IDs, typed Room outcomes, prevalidated successors, confirmed completion credit and completed-only restoration. Existing recurring successors stay pending. Calendar, Plan and Library actions require an occurrence. Legacy template alarms retain their no-pending guard.
- Offline :app:testDebugUnitTest, 74 passed in 10 selected suites, zero failed or skipped. Seven new Room tests cover identity, duplicate and competing actions, Activity, terminal fixtures, restoration, anchors, inheritance and rollback. Also covered recurrence, Insights, Plan projection, widgets, navigation, alarm and check-in recovery. Git whitespace check passed.
- Reward callbacks remain post-commit and can be lost on process death. Host tests exercised transition and callback gates. No live UI, platform delivery, device, instrumentation or release validation. Two instrumentation fixtures adapted only. Room remains 22. No Skip implementation.

## V4-A-02 · Codex

- **OWNER ACCEPTED — PASS WITH OBSERVATIONS AND CLOSED**. Parent V4-A-01. Checkpoint subject `feat(v4): persist occurrence skip history with compatible backups`. Accepted checkpoint `814412a9b166a025c7b96aef130c08f1422e7a68`.
- Room 22→23 adds nullable skippedAtMs only. Prior exports preserved. Normal edits retain terminal schedules. An instant records the action but cannot restore original zone, DST offset or earlier slots. Exclude ambiguous timing. Never backfill missing actions.
- Write payload 2, read 1 and 2 with unchanged archive protection. Reject contradictory evidence and active scheduled templates with skipped history but no pending owner to prevent fallback replay. V3 source rejects payload 2.
- Initial host run 54/55. Explicit OR ABORT overrode Work Period trigger replacement during restore. Default SQLite conflict handling fixed the collision and retained duplicate-key rollback. Final offline debug JVM run 55/55 across 11 suites, zero failures, errors or skips. Populated 15→23 and 22→23, nine-table preservation, V1/V2 restore, validation, cancellation, rollback, archive protection and affected lifecycle checks passed. No instrumentation, device or Play checks.
- No operational Skip. Recovery disposition follows.

## V4-REC-001 and V4-REC-002 · 2027-01-02 · Codex

- REC-001 found obsolete worktree links after the reset. GitHub and the Drive backup agreed at A-02. REC-002 repeated the tracked comparison with native Git and found no additional implementation files in source, schemas, Gradle or docs.
- Fresh V3 clone at the protected code-17 tag and linked V4 worktree at A-02. Both track their corresponding origin branches. Git fsck passed. The private code-17 AAB and public upload certificate matched the accepted fingerprints. No signing or device checks.
- Gradle 9.5.0 with JBR 25 passed V3 :app:help and V4 :app:compileDebugKotlin. V4 :app:testDebugUnitTest passed 11/11 with zero skips (OccurrenceCompletionHostTest 7, SkipHistoryBackupHostTest 4). The unchanged build script requires release fields during configuration. For DEV only, use session-local TSKR_STOREFILE pointing to a nonexistent file and nonblank dummy TSKR_STOREPASSWORD, TSKR_KEYALIAS and TSKR_KEYPASSWORD. Use Android Studio’s bundled JDK. Never supply production credentials for these checks.
- V4-REC-002-C01 on 814412a9, governance documents only. REC-001 COMPLETE WITH FINDINGS and REC-002 PASS WITH OBSERVATIONS are owner accepted and closed. REC-002 satisfied REC-003 readiness. Owner accepted the canonical R.Suite workspace, reconstructed V3/V4 worktrees, recovered private assets, production AAB and public upload certificate fingerprints, V4 debug compilation and 11/11 representative host tests. Retain session-local DEV placeholders as an observation. Production signing and private-key usability checks remain deferred. Preserve Drive backups. A-01 and A-02 remain accepted and closed. V4-A-03 reauthorized after remote verification of V4-REC-002-C01. Protect Room 23 and backup payload 2.

## V4-A-03 · Codex · Technically verified, pending owner acceptance

- Recovery documentation only at 1e00cf4c235b127d3248f1abd082d14af725c9ee, pushed and verified by git ls-remote before implementation. This checkpoint is its direct child, feat(v4): implement atomic recurring occurrence skip. Resolve HEAD with git rev-parse HEAD. Scope is three production Kotlin files, two test files and both governance documents. No other changes intended.
- Internal SkipCommand uses immutable Room snapshots, explicit confirmation, resolved successor and optional explicit Stop and Skip token. Room rechecks exact pending identity, active series, unique pending row, schedule, snooze, recurrence, preview and matching session revision. STOPPED, timestamped SKIPPED and fresh successor commit together. Storage errors propagate after rollback. No public caller, completion credit or automatic catch-up. Room 23 and payload 2 unchanged.
- Session-local DEV placeholders, debug Kotlin compile passed. Focused testDebugUnitTest 95 passed, 0 failures/errors/skips. OccurrenceSkipHostTest 12, SkipSuccessorTest 5, OccurrenceCompletionHostTest 7, SkipHistoryBackupHostTest 4, RecurringCompletionTest 13, RecurrenceEngineTest 36, HabitAnalyticsTest 13, PersonalInsightsTest 5. Initial fixtures corrected for persisted creation time and SQLite exception wording. Host evidence includes rollback, restored Skip history, zero Plan and Insights completions and dirty alarm owners. Streak, review and personality gates inspected in source.
- Stop for owner acceptance. Recommend separately authorizing V4-A-04. After process death between commit and platform work, recover from Room and dirty generations through ReminderScheduler on restart, foreground and boot. Retire old alarms, snooze and notification ownership, register the pending successor, reconcile stopped Activity checks, timers and Live Updates, refresh widgets and reject stale callbacks. Verify idempotence and interruption recovery separately. No physical alarm, emulator, device, production signing or release verification.

## Approved direction

Keep accepted V3 capabilities free. Build local, explainable recommendations around explicit choices, recurrence outcomes, Activity durations, availability, Plans, Calendar and Weekly Review. Reuse HabitAnalytics, PersonalityEngine, TaskEditor and ReminderScheduler. Keep Room authoritative. Focus requires device evidence. Plus is a separate later decision. External AI, full sync and calendar writes remain deferred.

## Evidence and V3 maintenance

- Source checked at HEAD in app/build.gradle.kts and ReminderDatabase.kt — 3.0.0 (17), Room 22, SDK 26/37/37 (min/compile/target), com.brixavier.tskr and .debug suffix. Main checkout release AAB matched roadmap §2.1 size and SHA-256. Signer acceptance carried forward. Build, lint and 725 tests are handover evidence only. No build, tests, device or Play actions in V4-00.
- Roadmap §2.2 updates older V3 records. Work Period END and local populated 15→22 upgrade passed with observations. Historical crash unexplained. Code 14 metadata issue resolved per handover, Data safety correction reported published. Code 16 reported internal, code 17 reported production draft. Review, rollout, production consent and live privacy parity unconfirmed.
- Keep Play-delivered code 17 upgrade open for data, onboarding, preferences, widgets, legacy alarm retirement, recovery, duplicate prevention and audible delivery. Supported floor and historical Play artifact equivalence unresolved. Locked/Doze/OEM delivery and cancellation incompletely verified. Live accessibility owner-deferred, untested. Future AppFunctions artifact and Play checks remain separate, Gemini preview unconfirmed. Symbols and lint observations nonblocking.
- Keep separately authorized V3 maintenance in Tsk.R-V3 on `version_three_worktree`. Transfer fixes only under separate approval.
