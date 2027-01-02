# Tsk.R V4 — Master Product Roadmap

**Revision:** 1.1 — consolidated planning and cross-agent handover  
**Date:** 31 December 2026 (Freetown, UTC)  
**Product owner:** Brixavier (Brichel Bindi)  
**Product:** Tsk.R: Task Reminders · `com.brixavier.tskr`  
**Direction:** Intelligent, local-first productivity  
**Status:** Approved strategic direction; implementation and individual technical contracts remain subject to owner approval.  
**Workflow:** Lean Development Workflow 2.2  
**Predecessor:** Tsk.R V3, protected release line

> The friend who finally gets you.
>
> V4 should make Tsk.R smarter, not merely bigger. Remember the user's choices, understand their availability, connect tasks and plans, and offer practical next actions. Keep the witty, slightly annoying but supportive friend personality.

This is the canonical proposed V4 planning document for both Codex and Antigravity. It consolidates the owner's decisions, Codex's V4 strategic audit, the earlier roadmap v1.0 handover, and Antigravity's read-only final V3 handover. It is self-contained; neither agent needs the full historical chat to understand the project. Reported engineering evidence is distinguished from independently verified evidence. This revision does not authorize feature implementation, production release, or irreversible repository changes.

## 1. Product direction and approved decisions

- Make existing Tasks, recurring activities, Activity Mode, Plans, Calendar, Personal Insights and Weekly Review cooperate intelligently.
- Use a shared local Tsk.R Intelligence Engine: transparent rules and bounded historical evidence, not a required external LLM or cloud service.
- Remember explicitly approved Activity durations by task or recurring template. Learn a recurring preference from repeated explicit choices; permit override and reset.
- Allow explicit Skip of a recurring occurrence without completing it or damaging its series. Keep trustworthy skip history and safe recurrence advancement.
- Derive missed/overdue state narrowly; do not automatically skip or advance unattended occurrences.
- Treat Busy Hours, Availability, Quiet Hours and Focus Mode as separate concepts.
- Add optional timed Focus Mode synchronized with Activity Mode, subject to a dedicated Android lifecycle/device gate.
- Add basic next-action recommendations for Plans, conflict-aware suggestions for Calendar, and useful actions in Insights and Weekly Review.
- Preserve and gradually expand Android AppFunctions readiness even if the Gemini private preview remains unavailable.
- Preserve every accepted V3 capability as the Free baseline. Basic V4 intelligence and reliability improvements remain free.
- Use two milestones: native intelligence foundation, then a separate Plus launch decision.
- Retain USD 1.99/month and USD 14.99/year as pricing proposals only; validate value and economics before approving products.
- Defer external AI, full cloud synchronization, and two-way calendar writes. Later consider read-only calendar visibility and cloud backup-only as bounded workstreams.
- Preserve the V3 release line, apply Lean Development Workflow 2.2, and reconcile the authoritative V3 baseline before starting V4.

## 2. Authoritative V3 baseline and release boundary — V4-00

### 2.1 Source and artifact handover

Antigravity's read-only handover reports the following, consistent with Codex's earlier inspection of the final source ref. An initializing agent must verify the relevant repository refs locally before creating the V4 worktree, rather than assume a short SHA or branch name is sufficient.

| Item | Reported value |
|---|---|
| Repository | https://github.com/bbindi/Tsk.R-Procrastinateless.git |
| Final V3 candidate commit | `0ed158245fa8c6b97153a14620d2daa07594ae87` |
| Annotated tag | `v3.0.0-vc17` |
| Final V3 branch | `version_three_worktree` (reported equal to origin) |
| Historical Codex checkpoint | `05c3e63fc3f455e97edf5512b40cce602a87e096` on `v3-development` |
| V2.2 baseline | `8a18c09`, tag `v2.2.0`, 2.2.0 (13), Room 15 |
| Final candidate version | 3.0.0 (17) |
| Room / SDK | Room 22; minSdk 26; compileSdk/targetSdk 37, as reported |
| Production package | `com.brixavier.tskr` |
| DEV package | `com.brixavier.tskr.debug` (preserve existing isolation; verify build configuration) |
| Final production AAB size | 14,794,361 bytes |
| Final production AAB SHA-256 | `CF80498A086147262A9895737A9DFE290E22629193CB0C81484A35701B2A7735` |
| Public upload signer SHA-256 | `802C044658DBA5B3A7C2EA2D98E5EFE5FCFF1DF41384203C5C53DB0083BFE664` |
| Final build evidence | 725/725 reported unit tests, zero lint errors, 79 warnings and 3 hints, release R8 bundle success |

The final signed AAB originally came from the main Windows checkout. REC-002 verified the preserved code-17 copy by size and SHA-256 at the following location.

```text
C:\Users\bindi\Dev\R.Suite\Tsk.R-Private\Releases\V3-code-17\app-release.aab
```

The pre-reset Antigravity worktree reportedly contained an older code-15 AAB. Do not mistake it for the code-17 candidate. Do not delete or overwrite retained artifacts as part of V4 initialization. Never copy signing secrets or private keys into a roadmap, repository, or agent transcript.

Antigravity continued on `version_three_worktree` rather than advancing `v3-development`. Reported linear history:

```text
05c3e63  Codex: accepted code-14 replacement; AppFunctions metadata fixed
  e8d0c3a  code 14 — M3 polish, Mission Mode, Android guards
  7fc3af3  code 15 — version increment
  fcb856d  code 16 — Insights v2, widgets, sounds, alarm reliability, audits
  0ed1582  code 17 — dialog contrast, privacy documentation, production candidate
```

The original Codex code-14 replacement was accepted in owner-only internal testing (SkyDive report). The later Antigravity tag for code 14 is a different source revision: do not assume uploaded bundles are identical just because their version codes match. Antigravity reports code 16 was the latest published internal release and code 17 was saved as a Production draft, not yet submitted, as of its Dec 31 logs. The owner plans the V3 public launch for January 1, 2027 at noon Freetown time. That is an intention, not proof of live rollout.

### 2.2 Separate release qualifications

Keep these in the V3 maintenance conversation **Branch . Tsk.r** and reflect their dispositions in V4 without reopening accepted work unnecessarily.

| Requirement | Current evidence / disposition |
|---|---|
| Work Period END ledger | Closed, owner accepted PASS WITH OBSERVATIONS. Historical missing row not reproduced; old instrumentation crash cause unknown; timely audible physical reminder confirmed on Pixel 11 Pro. |
| Local populated Room 15→22 upgrade | PASS WITH OBSERVATIONS: host migration and local debug-signed in-place upgrade preserved legacy records; two inexact alarms reconciled. |
| Play-delivered integrated V2→V3 upgrade | Not established for final code 17. Verify existing data, onboarding, preferences, widgets, active legacy alarm retirement, recovery, post-update delivery and audibility. Do not claim that host tests prove OS behavior. |
| Supported upgrade floor / historical Play artifact equivalence | Outstanding qualifications. Retain supported migration chain; do not infer a support promise from a historical schema alone. |
| Upload certificate compatibility | Owner accepted and closed; verified full public SHA-256. No key reset. |
| Code-17 production rollout | Reported draft; live review/approval/rollout unconfirmed. |
| Data safety | Device or other IDs correction reported published Dec 21, 2026 by SkyDive. Reconcile only genuinely new disclosure changes. |
| Hosted privacy policy | Earlier backup/export amendment published and verified (website commit `9e1a79104d5759ae6c8419e836f5329ac806bc6b`). Later V3 local privacy text changed; live parity unconfirmed. |
| Accessibility | NOT PERFORMED — OWNER DEFERRED for final live audit; never claim PASS. Carry into future platform quality work. |
| Latest alarm/audio refinements | Host/source checks reported; physical Doze/locked delivery, cancellation and OEM behavior not exhaustively established. |
| AppFunctions | Code-14 Play metadata rejection resolved; final source retains descriptions. Validate actual future release artifacts and Play separately. Private Gemini preview not confirmed. |
| Native symbols / lint warnings | Recorded non-blocking observations, not automatic cleanup tasks. |

**V4-00 exit:** verify tag/commit, ancestry, branch/worktree state, final source configuration and available artifact evidence without redundant builds. Reconcile this roadmap against final architecture and record release qualifications explicitly. Owner must accept the source boundary before feature work. Worktree/document initialization may be separately authorized; it does not imply production acceptance. No need to wait for a V3 qualification that the owner explicitly dispositions as independent, but do not silently remove or bypass any applicable release gate.

## 3. Protected V3 Free baseline and architectural reuse

Maintain Kotlin, Jetpack Compose / Material 3 / Material You (including dynamic color and existing semantic urgency colors), current navigation and state architecture (BLoC, StateFlow, coroutines), transactional Room persistence, WorkManager, Glance widgets, Android notification channels, AlarmManager and existing backup format. Prefer small additions to the existing architecture over a rewrite.

Preserve:

- Task Library, Quick Capture, search, filters, grouped list, Loose Ends, point reminders and Work Periods, recurrence and snooze, completion/restoration history.
- Mission Mode, Notification actions, Activity single-session lifecycle, countdown, Live Updates with standard fallback, timed/untimed/pending/due states, check-in and sound behaviors.
- Plans, ordered steps, connected tasks, rich notes/documents and protected editor save pipeline.
- Calendar Month/Week/Day views, Weekly Progress, Personal Insights including Insights v2, Weekly Review, contextual Personality Engine, greeting/streak behavior.
- Home order as implemented in the accepted final V3 source, Settings and What's New V3 experience, widgets, ads/consent, review/update, local backup/export/restore.
- Native behavior without external service dependency. Do not paywall previously free V3 functionality.

Inspect and reuse established implementations before introducing equivalents:

| Foundation | Relevant source names from handover/audit |
|---|---|
| Task and recurrence mutations | `TaskEditor.kt`, `ReminderDao.kt`, occurrence/template identifiers |
| Scheduling | `ReminderScheduler.kt`, Work Period purpose/generation ledger, boot/foreground recovery |
| Activity | `ActivitySession.kt`, Activity lifecycle, `ActivityModeControls.kt`, `ActivityStatusNotification.kt` |
| Analytics | `HabitAnalytics.kt`, `HabitInsightsCards.kt`, `ReadPersonalInsights.kt` |
| Personality | `MessagePools.kt`, `PersonalityContext.kt`, `PersonalityEngine.kt` |
| Plans and calendar | Plan steps, connected task projections, Work Period/date utilities, period colors |
| Widgets | `WidgetDataResolver.kt`, `WidgetActionCallbacks.kt`, `confirmWidgetOccurrenceCompletion(...)` |
| Presentation | `TskRComponents.kt`, existing shared M3 theme tokens |
| Backup / assistant / ads | existing versioned archive and SAF, Quick Capture AppFunction, AdMob/UMP |

Preserve scheduler as sole AlarmManager owner. Maintain exact occurrence/owner/purpose/generation identity, explicit alarm cancellation and reconciliation, `setAlarmClock` current behavior for due/snooze/END and fallback semantics, notification as single Mission Mode audio owner, `STAGE_DUE_NOW`-only full-screen presentation, revision-aware Activity expiry and check-in. Do not add `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` or reintroduce deprecated `DISABLE_KEYGUARD` speculatively. Protect public intent extras and stage constants. Preserve nonnegative Glance stable IDs, date-keyed midnight refresh with KEEP, transactional widget completion and Outfit OFL license when its font is bundled.

Room remains 22 at entry. V4 may need additive migrations for approved history/preferences; such migrations require explicit contract and owner approval, migration tests on populated databases, backup compatibility and upgrade validation. Never destructive fallback, silent history rewriting or schema bump merely for a feature idea.

## 4. Intelligence architecture

### 4.1 User experience

Intelligence should reduce repeated decisions inside existing flows, not force a new dashboard or chatbot. Start, Task Details, Mission Mode, Home, Plan Detail, Calendar and Weekly Review are the primary surfaces. Keep Quick Capture fast and separate optional suggestions from saving a task.

Three levels:
1. **Remember:** save approved preferences and expose their source, override and reset.
2. **Recognize:** derive tentative patterns from actual eligible history with clear counts/coverage.
3. **Recommend:** rank realistic next actions using availability, work duration, known commitments, deadline slack and preferences. Revalidate on acceptance.

Examples:
- Bible reading: the user selects 10 minutes repeatedly; Tsk.R offers to remember that duration. After approval, Start initiates 10 minutes immediately.
- Exercise: the user explicitly skips two morning occurrences among at least four observed eligible slots; offer an available alternative time for consideration, not a silent schedule change.
- A Plan with an unfinished ordered step: suggest one feasible next action and optionally prepare a connected-task draft, without checking the step off.
- Repeatedly snoozed task: offer a short starting session rather than more pressure.

Use rest-friendly language. Illustrative personality: “You've picked 10 minutes a few times. Want me to remember it?” “Morning exercise hasn't worked out twice this week. Want to try a free evening slot?” Never imply laziness, infer motives from missing history, or count skipped/rested days as failures by default.

### 4.2 Technical boundary

- Reuse HabitAnalytics and the Personality Engine; inspect their final implementations and extract reusable narrow rule/application services only where needed.
- Use injected Clock and ZoneId, deterministic pure-Kotlin evaluation, bounded transactional Room snapshots, stable IDs and revision checks; keep UI state in existing StateFlow architecture.
- Use shared lifecycle commands where app, notification, widget and AppFunction must perform identical mutations. Validate exact IDs and expected state and write essential history atomically. Reconcile scheduler effects after commit.
- Persist approved preferences, explicit availability, necessary action timestamps and immutable duration-choice samples, suggestion dismissal/suppression state. Derive conflict lists, scores, metrics and candidate windows.
- Stable recommendation key + rule version + evidence window; deduplicate, throttle, at most one prominent recommendation per surface initially. Recompute when relevant inputs change; dismiss without penalty. Retire obsolete recommendations and don't expose stale targets.
- Keep sensitive task/calendar titles out of diagnostic logs. Never transmit productivity content to external AI by default. Use no generic event lake, remote analytics, model training or new backend merely to implement local intelligence.
- Distinguish recorded facts, derived statistics, tentative patterns and user-approved actions. Never conflate elapsed session time with concentrated work or alarm delivery with user intent.

## 5. Milestone 1 — Native intelligence foundation

Sequence below is by dependency. Each implementation increment requires its own bounded prompt and acceptance. IDs are stable planning identifiers; subdivisions may be added without renumbering accepted work.

### V4-A — Recurrence transitions and trustworthy history

**V4-A-00 · COMPLETE WITH FINDINGS · owner accepted.** Each implementation increment requires separate authorization.

- Skip targets one exact pending recurring occurrence in due Mission Mode or Task Details, including advance Skip in Task Details. Exclude one-time tasks and Work Periods. Always confirm initially. Defer Undo.
- Validate occurrence, active template, displayed schedule and recurrence anchor. For a matching Activity, explicitly confirm Stop and Skip and revalidate the session revision. Preserve elapsed evidence without completion credit.
- Atomically settle that session, record SKIPPED, clear snooze and insert one successor. For overdue Skip use the first future slot on the original recurrence grid. Preserve existing late-completion advancement. Retain Plan linkage and local calendar semantics. PERIOD_SKIPPED is unrelated.
- Reconcile alarms, notifications, check-ins and widgets after commit. Duplicate or stale actions earn no completion, workload, streak, review or Plan credit.
- V4-REC-002-C01 PASS AND CLOSED at 1e00cf4, native GitHub write readiness confirmed. V4-A-03 OWNER ACCEPTED — PASS AND CLOSED at 485898efc13ad3f9a27437bbebb6bc7e3d93f43b including 95/95 host tests, atomic Skip, canonical successor, Activity settlement and zero completion credit. Resolve the first original-grid slot strictly after both the nominal slot (nominal date, legacy cutoff, then effective date) and action instant. Verify the confirmed local slot and resolved instant before writes. V4-A-04 OWNER ACCEPTED — PASS WITH OBSERVATIONS AND CLOSED at f76957815bd9ec022a75dfea39ef2205f17b5512. Accepted 63/63 host tests, SkipLifecycle, committed versus recovery-pending outcomes, alarm, snooze, Activity, notification and widget reconciliation, durable host recovery and idempotency. Device qualification remains open. Internal SkipLifecycle coordinates current Room state through ReminderScheduler, Activity status and widget refresh after Applied only. Recover interrupted work from dirty generations and current owners.
- V4-A-05 implemented and technically verified, pending owner visual review and acceptance. Offer Skip this occurrence only on exact eligible recurring Task Details and claimed due Mission Mode deliveries. Advance Skip belongs to Details only. Review the actual slot and canonical successor, explicitly confirm Stop and skip for the matching Activity, and renew changed evidence without resubmission. Keep A-06 gated.
- V4-A-02 authorizes only the Room 22→23 nullable INTEGER skippedAtMs. Record the action instant for new explicit Skip transitions in V4-A-03 only after authorization. Keep missing historical timestamps null. Pending and completed rows have no Skip instant. Skipped rows have no completion instant. Retain existing history.
- Normal series edits update pending schedules. Individual moves retain the nominal date for advancement but replace the local slot. Use the effective scheduled date and time for timing, never the nominal date alone. With a known unambiguous due instant, classify before it as advance, the next 60 seconds as due, and later as overdue. Unknown original zone, travel, DST gaps or overlaps, uncertain legacy slots and cross-device restore can prevent classification. Exclude ambiguous evidence. No original zone or immutable schedule snapshot is stored.
- V4 reads payloads 1 and 2 and exports payload 2 with nullable skippedAtMs per occurrence. Preserve archive envelopes and protections. V1 records have unknown Skip times. V3 readers support only payload 1. Validate before transactional restore. Only pending occurrences can own live occurrence alarms.
- Derive overdue and missed only for materialized unresolved occurrences. For missed, use the end of the applicable local day with active sessions and outstanding snoozes respected. Never advance unattended occurrences, write MISSED, fabricate history or prevent late completion.
- Distinguish scheduled slots from action dates and report observed denominators. Exclude unknown evidence and advance-planned skips from timing-failure recommendations. Test identity, races, DST, rollback, recovery and backup compatibility.

### V4-B — Adaptive Activity durations

**Free:** manual Remember, learned defaults, one-session override, reset.

- Start with a manual Remember for this task/template option in an appropriate duration flow. Approved duration should skip repeated picker on familiar task; picker remains one action away.
- Save duration only by explicit user approval, keyed by stable task/template identity. Do not silently switch timed/untimed.
- Initial learning heuristic (owner approved for testing): last five eligible explicitly selected starts for the same task/template, at least four matching durations across at least three distinct occurrences or days. Exclude app-applied defaults, duplicates, extensions, and imported samples of uncertain origin.
- Ask after a session or later in Task Details, not during urgent Mission Mode. Suppress repetitive offers. Repeat explicit overrides may prompt a new preference; a single override does not modify saved default. Reset clears preference and suppresses old sample relearning.
- Audit whether existing Activity data can support immutable initial choice and choice source; mutable estimatedDurationMs/Continue/Extend cannot be treated as original selection. Capture immutably in the session start transaction if necessary under approved persistence plan.
- Keep existing revision, session replacement, expiry, Live Updates and recovery behavior. Test learning thresholds, cold restart, override/reset, stale/duplicate starts, extend/continue, untimed, restore and time boundaries.

### V4-C — Busy Hours and Availability

**Free:** user-entered weekly availability and dated exceptions.

- Busy Hours constrain proposed scheduling, not existing commitments. Allow multiple local time ranges (e.g. work 08:00–12:00 and 13:00–17:00), including intentionally free/rest periods; support exceptions.
- Decide home-zone vs follow-device preference before implementation. Use half-open time ranges, explicit overnight splitting, overlap normalization, exception precedence, and documented DST gap/overlap handling.
- Use existing local commitments for suggestions. Point reminders require explicit duration or a clearly labeled default buffer. A multi-day Work Period is an eligible window/deadline, not a reservation of every minute.
- Offer candidate windows, no automatic rescheduling or cancellation. Distinguish uncertain/incomplete availability from known free time.
- Revalidate when accepting a suggested slot. Test overnight, DST, zone changes, overlap/exception precedence, past slots, all-day and Work Period semantics.

### V4-D — Shared Intelligence Engine and basic Accountability Coach

- Reuse V3 HabitAnalytics and contextual messages; add accurate V4 history and availability inputs.
- First rule: tentative alternative after two explicit skips among at least four recorded eligible slots, if proposed time fits duration, availability and obligations. Keep heuristic configurable internally/testable, not a product promise.
- Offer short start for repeatedly snoozed tasks, one useful next action for Loose Ends, and straightforward explanations.
- Do not assume past-due means missed by user or that missing delivery evidence means procrastination.
- Keep suggestions actionable and sparse; user controls dismiss/reset and explicit apply. No automated changes, negative scores, or guilt-inducing comparisons.
- Verify recommendation identity, ranking, insufficient evidence, cooldown, no conflict at acceptance, and state changes. Avoid building a generalized rule engine beyond actual use cases.

### V4-E — Smart Plans and Calendar

- Plan Detail suggests one next unchecked ordered step or eligible linked task; optional Home cross-plan suggestion after native flow proves useful.
- Scheduling a checklist step offers an explicit connected-task draft; steps remain directly checkable in protected editor. Never automatically mark a step completed because a timer expired.
- Show time left and work remaining; do not invent workload estimates, dependencies, or confidence in completion probability.
- Count each Activity session once. Start with clearly labeled current Plan linkage for reporting; historical attribution snapshot is a later approved data contract if needed.
- Calendar Week/Day displays local availability, conflicts, and suggested versus confirmed windows; Month remains overview. Revalidation before rescheduling. Maintain Work Period visual and reminder semantics.
- Defer automatic scheduling, dependency graphs, complex plan allocation, external calendar writes.

### V4-F — Optional Focus Mode and Smart Reminders

**Separate platform gate:** basic timed Focus is free. Release can proceed without automation if safety/recovery is not proven.

- Optional DND during timed Activity, activated only after session commit and explicit opt-in. Example: ten-minute Bible reading or twenty-five-minute exercise; timer-only remains usable without permission.
- Evaluate owner-approved API29+ app-managed AutomaticZenRule (and API26–28 documented settings/manual fallback) against current Android behavior and min SDK. Request notification policy access contextually. No uncontrolled global DND toggles and no overriding other modes. Verify platform API requirements before implementation.
- Respect user-selected calls, alarms and priority exceptions, manual changes, existing system rules, and denied/revoked access. Untimed sessions default to timer-only.
- Bind owned rule to current session ID, revision and deadline. Clear only Tsk.R rule on expiry, stop, complete, replacement; reconcile reboot/restart, force-stop consequences, permission revocation, rule editing/deletion, extension races. No claim of guaranteed cleanup where platform prevents execution.
- Required real-device verification: DND access granted/denied, start/extend/stop/expiry/replacement, competing user mode, process/reboot recovery, rule change/revocation, alarm and check-in audibility. Owner approves ship gate only after evidence.
- Separate Quiet Hours (optional follow-ups), Busy Hours (suggestion constraints) and Focus (session interruptions). Never silently suppress existing committed Normal/Important alarms or safety-relevant system notifications.
- Basic snooze presets and tone choice first; optional follow-up cap/cancellation; richer advanced reminder profiles later for Plus. Avoid new per-task notification channel proliferation or automatic escalation.

### V4-G — Actionable Insights and Weekly Review

- Extend existing V3 HabitAnalytics, Insights v2, and review rather than replacing them.
- Report occurrence outcomes, skipped versus overdue, late completion, eligible session choices, elapsed durations, and date-limited metrics only with real coverage and denominators.
- Label incomplete history, avoid reconstructing missing slots. A timestamp-free snooze count cannot imply exact action dates.
- One free weekly actionable suggestion: try another explicitly available time, remember a common duration, or plan the next small action.
- Recognize intentional rest and changing schedules. No opaque productivity score or punitive judgment.
- Advanced routine comparisons, longer-term trends, monthly/yearly summaries and richer planning may be Plus candidates once underlying history supports meaningful reporting.

### V4-H — Android AppFunctions readiness (incremental / later native adapters)

- Preserve `prepareQuickCapture`: trusted access, input validation, one-use native review; mutations only after unlocked resumed user confirmation through existing transaction.
- Previously reported AndroidX AppFunctions 1.0.0, KSP metadata and API 36 gating; inspect actual final configuration and validate official documentation at implementation time.
- Private preview application is pending/unconfirmed. SDK version, platform capability, caller privileges, user enabled state and Gemini enrollment differ. Native intelligence does not depend on approval.
- After corresponding native capability passes: prioritize Today's Agenda and Next Plan Action, then Find Available Time and bounded Find Tasks. Minimize output and titles, respect privacy/entitlements, avoid external event details.
- Start Activity, Reschedule and Skip open explicit native scope/confirmation flows and revalidate exact state. Defer broad productivity summaries and Create Plan until justified. No unsolicited external disclosure.
- Test capability denial, stale tokens, replay, locked context, explicit confirmation and entitlement enforcement. Validate compiled manifest, metadata XML including both description fields/resource resolution, discovered function assets and exact signed bundle. Play server acceptance is separate. Use official local invocation tooling only on authorized target.
- Google/Gemini preview end-to-end acceptance is an external dependency, not a blocker for native V4.

### V4-J — Platform quality (cross-cutting)

- Free Reminder Health Center: useful exact-alarm/channel/notification access and recovery state with settings links; no speculative assertion of delivery. Reuse Settings' Staying on Track controls.
- Preserve dynamic Material You and semantic status tokens. Test compact and expanded windows, foldables/tablets, landscape, keyboard insets, route/draft restoration, enlarged fonts and TalkBack. Consider Tasks/Plans list-detail and Calendar paired agenda through a separately approved visual contract.
- Do not gate accessibility, reminder reliability, data safety, or adaptive layout behind Plus. Record final live accessibility as deferred until actually performed.
- Design changes only as justified by new flow or verified issue, not a wholesale redesign.

## 6. Milestone 2 — Tsk.R Plus (V4-I)

Plus is a separate launch decision. Establish recurring value from actual user benefit before creating billing products. The native milestone is independently releasable.

| Free floor | Proposed Plus candidates (not approved product entitlements) |
|---|---|
| All accepted V3 capabilities including local backup/restore, reports and reliable reminders | Ad-free experience |
| Recall/override/reset, Skip, basic availability and snooze | Rich weekly accountability coach and workload recommendations |
| Basic Focus where verified | Advanced reminder/focus profiles and personalization |
| Basic conflict suggestions, next Plan action, weekly insight | Advanced Plan allocation, routine comparisons and long-term insights |
| Accessibility and data portability | Future connected value only after individual feasibility approval |

Proposed test prices: USD 1.99/month and USD 14.99/year (~37% below 12 monthly payments). Not established launch prices. Use localized Play prices; consider market willingness, taxes/fees, support, backend costs, refunds and sustained subscription value. Consider a separately approved one-time ad-removal/static personalization product if recurring benefit is insufficient.

Before implementing: approve exact Free/Plus contract including downgrade, trials, products, backend and budget. Verify current Play Billing/Subscriptions policies against official documentation. Implement supported Billing client and secure verified entitlements: server-side purchase token validation, ownership/product matching, idempotent acknowledgment, authoritative lifecycle reconciliation and RTDN where applicable. No entitlement on pending purchase. Handle restore, account change, renewal, paid-through cancellation, grace/hold, refund/revocation/expiry, offline bounded last-verified cache. Do not rely on an untrusted local purchase flag alone.

Preserve existing data, reminders, documents, reports and local export during billing outage/downgrade. Premium-created settings remain readable and safely controllable; approve behavior for disabled premium automation before launch. Centralize entitlement checks for UI and AppFunctions; suppress ad requests/rendering centrally for entitled users, including ads in-flight. Verify release consent, privacy and data disclosures. Test purchase, restore, lifecycle and ad gating in an authorized Play environment; no production payments or products without separate authorization.

## 7. Later connected work — V4.x / V4-K

- Read-only external calendars: first evaluate Android Calendar Provider for selected calendars, permission-based bounded Instances queries, recurring/all-day/zone handling and busy-only intervals. Label freshness/unavailability, do not expose titles by default. Direct Google free/busy later if justified, with OAuth scope, consent, token lifecycle and verification review. No writes or imported duplicate tasks.
- Cloud backup-only: separate feasibility after local snapshot format, account/recovery, encryption/key strategy, retention, deletion, costs and interruption handling are approved. Preserve local export/restore. Avoid replay of historical reminders on restore.
- Full sync: deferred as a separate large program. Requires ownership/revisions/tombstones, conflict policy, concurrent sessions, occurrence successors, alarm ownership across devices, account switch/delete and offline convergence. Do not accidentally introduce via backup.
- External AI / automatic schedule mutation / two-way calendar writes: deferred. No preview-dependent functionality required for core release.
- Further optional audio packs, static personalization, native symbols and lint cleanup need separate scope if pursued.

## 8. Work sequence and gates

| Order | Identifier / milestone | Minimum outcome | Initial status |
|---|---|---|---|
| 0 | V4-00 | Reconcile final V3 source, evidence, roadmap and isolated workspace | Owner accepted |
| 1 | V4-A | Safe exact occurrence Skip and outcome history contract | Contract accepted, increments gated |
| 2 | V4-B | Remember/reset then reliable immutable learning inputs | Planned |
| 3 | V4-C | Weekly availability and dated exceptions | Planned |
| 4 | V4-D | Bounded local recommendations and basic coach | Planned |
| 5 | V4-E / G | Plan next action, Calendar suggestion, actionable Weekly Review | Planned |
| 6 | V4-F | Safe optional Focus and small reminder enhancements | Planned; dedicated device gate |
| Cross-cutting | V4-J | Platform quality on relevant surfaces | Planned |
| Incremental | V4-H | Preserve metadata; add narrow adapters after native acceptance | Planned; preview external |
| Milestone 2 | V4-I | Approved recurring Plus value, billing and safe downgrade | Deferred until foundation/value gate |
| Later | V4-K / external | Read-only calendars and backup feasibility | Deferred |

No dates, version codes, database schema increases, subscription products, or store releases are implicitly approved by this table. Production code must later exceed the highest used Play code verified at release time. Retain V3 maintenance capacity.

## 9. Shared Windows worktree and agent continuity

**Owner workflow:** Codex is the primary Tsk.R implementation agent. Antigravity may continue the exact same work when Codex limits are exhausted. Both agents must use the same V4 files, branch, progress record and approved scope. Never assume the other agent's chat memory is available.

### 9.1 Canonical Windows workspace after V4-REC-002

- Both Codex and Antigravity open `C:\Users\bindi\Dev\R.Suite\Tsk.R-V4` on `v4-development`, tracking `origin/v4-development`. Only one agent may edit or build at a time. Stop if the path, branch, status or handoff differs from expectations.
- The main checkout at `C:\Users\bindi\Dev\R.Suite\Tsk.R-V3` tracks `origin/version_three_worktree` for separately authorized maintenance. The accepted V3 baseline is `0ed158245fa8c6b97153a14620d2daa07594ae87`. Transfer fixes only under separate review and authorization.
- Keep the Drive recovery tree intact. Keep signing assets outside Git. Do not recreate the branch from V3, force checkout, reset, stash, prune, pull or merge automatically. Leave V2, V3, production artifacts, signing, version configuration and Play untouched unless separately authorized.
- Open that exact shared folder in Codex and Antigravity; any agent-specific default workspace must be redirected. If an agent cannot use the shared Windows worktree, report the limitation before changing code. Do not silently create an alternate copy.

REC-001 COMPLETE WITH FINDINGS and REC-002 PASS WITH OBSERVATIONS are owner accepted and closed. REC-002 satisfied REC-003 readiness. Owner accepted the canonical R.Suite workspace, reconstructed V3/V4 worktrees, recovered private assets, production AAB and public upload certificate fingerprints, V4 debug compilation and 11/11 representative host tests. Retain session-local DEV placeholders as an observation. Production signing and private-key usability checks remain deferred. Preserve Drive backups. A-01 and A-02 remain accepted and closed. V4-A-03 reauthorized after remote verification of V4-REC-002-C01. Protect Room 23 and backup payload 2.

### 9.2 Canonical files (minimal)

- `docs/TSKR_V4_MASTER_PRODUCT_ROADMAP.md` — this product contract, updated only with accepted scope/decision changes.
- `docs/TSKR_V4_PROGRESS.md` — short current state and handoff: baseline, active item, authorization, relevant owner decisions, last agent, HEAD/worktree status, changed scope, tests, findings, next action, evidence references. Keep a concise completed-item ledger.
- A root `AGENTS.md` may already exist. Preserve repository instructions and add or reference a minimal cross-agent workflow only with owner approval; do not replace existing governance. Both agents read these three files (where present) at start.
- Evidence logs, build outputs, credentials, device data and scratch artifacts remain outside Git. Commit useful regression tests with approved scoped implementation, not giant reports.

### 9.3 Single-writer handoff protocol

1. Owner gives **one** agent **one** bounded numbered task at a time. No simultaneous edits or builds by both agents in the same worktree.
2. Receiving agent reads roadmap/progress and actual git branch, HEAD, status and diff before any mutation. Check pending changes from previous agent. If unexpected changes or inconsistencies exist, stop and ask rather than overwrite.
3. Confirm exact authorized behavior, explicitly protected areas, acceptance checks and any excluded actions. Do not expand scope because roadmap lists future ideas.
4. Implement incrementally using existing Kotlin/Compose/Room architecture. Use narrow deterministic tests and risk-based checks. Avoid repeated unrelated suites, emulator setup and bulk documentation. No hidden credential copies.
5. At end update compact progress/handoff record: status, exact HEAD, current staged/unstaged changes, tests and actual results, remaining risks, clean-up, next recommended decision. Distinguish source/host/build/device/Play evidence.
6. When owner authorizes a checkpoint, review scope, git diff --check, commit with clear workstream ID, push only to approved V4 remote branch if separately authorized; verify resulting SHA. Never amend published history speculatively.
7. On limit exhaustion, stop safely and hand off even if incomplete. Do not claim a completed feature or delete pending work. The next agent resumes the same authorized item only after owner direction, using the actual working tree and handoff. Commit/WIP handling needs owner authorization if otherwise outside scope.
8. Owner maintains the new V4 conversation for roadmap decisions; the historical **Branch . Tsk.r** remains the V3 maintenance conversation. When asked to report, use the owner-specified conversation, not a guessed name. If the chat cannot be reached, return a copyable report for the owner.

Suggested progress format:

```markdown
# Tsk.R V4 — Progress
Baseline: 0ed158245fa8c6b97153a14620d2daa07594ae87
Worktree / branch:
Active item / authorization:
Agent / date:
HEAD / worktree state:
Status: PLANNED | IN PROGRESS | PASS | PASS WITH OBSERVATIONS | INCONCLUSIVE | BLOCKED | OWNER ACCEPTED
Implemented:
Verification (actual results):
Outstanding observations / protected boundaries:
Next bounded action / required owner decision:

## Accepted items
- ID | result | checkpoint | qualifications
```

### 9.4 Lean Development Workflow 2.2

- Agree user-visible contract and state transitions before coding. One risk-based, bounded increment; one agent. Owner controls acceptance.
- Use pure Kotlin/JVM tests for rules/time/ranking, focused Room/Robolectric tests for persistence/recovery, Compose tests when needed, normal targeted compilation and git checks.
- Routine visual checks by owner on Pixel 11 Pro. Use Pixel_4 API 35 or other isolated target only by specific authorization; use real hardware for DND, notification audio, Live Updates, TalkBack, and platform/Play recovery when evidence calls for it. Explicit stopping rule for failures. Retain raw diagnostic output before risky instrumentation when necessary.
- Avoid claiming PASS from unexecuted tests. Report remaining qualifications and preserve accepted findings. Do not repeatedly reproduce closed findings without new evidence.
- Release build, production signing, Play upload, tester/track changes, promotion, privacy/store changes and deployment require separate authorization. Verify exact artifact bytes/metadata/signature, Play validation and actual live status separately.
- No discretionary V3 feature development. If a V3 defect is found, raise it in the V3 maintenance conversation, keep fixes separate, and seek approved forward-port into V4. V4 features never flow backwards automatically.
- No unapproved migrations, dependency changes, SDK downgrades, cloud accounts, costs, analytics or external data transmission.

## 10. Owner decisions still needed before relevant workstreams

1. V4-00 and V4-00-C01 accepted. V3 release qualifications remain separate.
2. V4-A-00 contract accepted in §5. Authorize each increment separately, including migration and backup work.
3. Approve placement of Remember/override/reset, preference storage and backup handling, and precise history eligibility (V4-B).
4. Approve Availability timezone defaults, dated exception UI, optional buffers; keep Quiet Hours distinct (V4-C/F).
5. Approve Smart Plan/Calendar and Weekly Review visual/action contracts; set limited recommendation frequency and reset controls (V4-D/E/G).
6. Approve Focus DND permission flow and exceptions, Android fallback/recovery device gate (V4-F).
7. Approve AppFunction result scope and privacy, private-preview validation only when available (V4-H).
8. Approve exact Plus entitlement scope, commercial feasibility, pricing and backend support before billing (V4-I). No payments or products authorized now.
9. Approve expanded-window design and live accessibility work scope; distinguish deferred from passed (V4-J).
10. Approve read-only calendar integration and cloud backup feasibility separately (V4-K).

Follow docs/TSKR_V4_PROGRESS.md for the current checkpoint and next owner decision. The shared workspace and governance are accepted. This roadmap grants no blanket authority to implement, push, release, incur costs or migrate Room.
