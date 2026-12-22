# Tsk.R Version 3 master roadmap

Foundation baseline inspected 2026-12-09. The approved Master Implementation Directive governs product direction. The repository establishes implementation facts. Technical proposals below await owner approval where indicated.

## Production baseline

- Tsk.R: Procrastinateless, Android Studio, Google Play, application ID `com.brixavier.tskr`. The owner confirms V2.2.0 (13) is live. Authenticated Play Console verification of track, rollout and uploaded artifact is pending.
- Branch `v2.1-development`, tracking `origin/v2.1-development`, HEAD `6a8cba9e799de564abbe20631190bbc26bf8be8a`. HEAD declares V2.1.1 (12) and Room 14. Latest local tag `v2.1.1` resolves to `d92201851b3f77eb2048ef1d0b7a1839775584b7`. Earlier tags are `v1.0.2`, `v2.0.0-rc01`, `v2.0.0` and `v2.1.0-rc01`. Initial status showed 13 modified tracked files and six untracked entries (eight files when expanded). No local V2.2 release tag or matching release commit was identified.
- The working copy declares V2.2.0 (13), min SDK 26, target/compile SDK 37 and Room 15. The version delta, 14→15 migration, Plan completion and reopening, document recovery changes and populated migration/editor tests are consistent with the described TSK-MAINT-10 scope. These changes are present outside HEAD. An authoritative source snapshot or release build provenance is needed to prove exact equivalence.
- Existing local `app/build/outputs/bundle/release/app-release.aab` SHA-256 `9FDDE152DFA0C15AF3038A788B0BAB274550FF3D673D915C633733DD72244286`. Bundletool 1.18.3 confirmed package, 2.2.0/13, SDK values and validated the bundle. Jarsigner verified the archive signature and emitted a warning. FND-01A matched the supplied AAB SHA-256 and upload certificate SHA-1. Exact correspondence between the reconstructed source, this bundle and the Play upload remains unverified. The separate release APK output metadata describes 2.1.1/12.
- Historical TSK-MAINT-10 results supplied by the owner include 552 JVM tests, six instrumentation tests, zero errors and warnings in debug/release lint, successful production AdMob validation, signed AAB and upload certificate checks, and a populated 14→15 upgrade. FND-01 ran no Gradle build, tests or device verification.
- [Build](../app/build.gradle.kts), [project plugins](../build.gradle.kts), [settings](../settings.gradle.kts) and [wrapper](../gradle/wrapper/gradle-wrapper.properties) declare one module (`:app`), Gradle 9.5.0, AGP 9.3.1, Kotlin/Compose plugin 2.4.20 and KSP 2.3.12. Gradle daemon toolchain is JDK 21. Java source/target and Kotlin JVM target are 17. Build types are debug and release, with release R8 and resource shrinking. Preserve release rules, signing setup and consent configuration.
- Declared dependencies include Compose BOM 2026.06.01 with Material 3 and Expressive UI, Room 2.8.4, Lifecycle 2.7.0, Activity Compose 1.8.2, Coroutines 1.7.3, Glance 1.1.1, WorkManager 2.9.0, rich editor 1.2.0, Google Mobile Ads 25.5.0, UMP 4.0.0, Play Updates 2.1.0 and Play Review 2.0.1. Versions are source declarations. Verify official compatibility and publishing requirements when a work item needs a dependency change.
- Existing docs are root-level README, release checklist, privacy policy and AGENTS.md. This requested roadmap lives under `docs/`. [AGENTS.md](../AGENTS.md) records current Room schema 21. [Database source](../app/src/main/java/com/brixavier/tskr/data/ReminderDatabase.kt) declares 21 after the additive Work Period reminders migration. FND-02 previously corrected the V2.2 reference from 6 to 15.

## Approved product direction

The following requirements are retained from the approved directive. Workstream approval establishes direction. Consequential UX, technical and commercial decisions still require review.

### Core Product Philosophy

Tsk.R is not a generic task management application.

Its identity is that of a persistent, slightly annoying, humorous and supportive friend who helps users remember their intentions and follow through on them.

The original accountability model remains:

Reminder → Attention → Accountability → Action

Version 3 expands this model to:

Intention → Capture → Reminder → Attention → Start → Accountability → Completion

Every feature must contribute to this philosophy.

Do not turn Tsk.R into a general-purpose project management platform, social network, note-taking suite or AI chatbot.

Preserve simplicity, reliability, personality and local-first operation.

### V3-A — Tsk.R Free & Plus

Introduce an optional account system, cloud synchronization and subscription-based premium services.

Proposed introductory pricing:

Tsk.R Free: $0
Tsk.R Plus: USD $1.99/month

Pricing is provisional and subject to operating-cost analysis, Google Play requirements and owner approval.

#### Free Experience

The proposed Free experience includes:

- Local-first operation.
- No mandatory account.
- Unlimited basic tasks.
- Core reminders.
- Recurring reminders.
- Mission Mode.
- Plans.
- Calendar.
- Activity Mode.
- Work periods.
- Quick Capture.
- Flexible snoozing and rescheduling.
- Core Personality Engine.
- Existing core widget functionality.
- Basic personal insights.
- Local backup and restoration.

Preserve existing V2.2 core functionality.

Do not introduce advertisements.

Do not impose artificial restrictions solely to force subscription purchases.

#### Plus Experience

Potential Plus benefits include:

- Cloud synchronization.
- Automatic cloud backup.
- Multi-device access.
- Advanced personal insights.
- Advanced personalization.
- Additional widget customization.
- Future premium experiences.

The exact entitlement matrix must be finalized before production billing implementation.

Gemini integration is not automatically a premium feature. Its entitlement classification depends on technical requirements, operating costs and owner approval.

#### Account and Subscription Requirements

Investigate:

- Optional Google account sign-in using Android Credential Manager and appropriate Google identity APIs.
- Secure account identification.
- Google Play Billing Library.
- Server-side purchase verification.
- Purchase acknowledgment.
- Subscription restoration.
- Subscription cancellation.
- Grace periods.
- Account hold.
- Expiration.
- Refunds and revocations.
- Pending purchases.
- Offline entitlement behavior.
- Account switching.
- Sign-out.
- Account deletion.
- Subscription/account ownership mismatches.

Keep authentication, account identity, cloud synchronization and subscription entitlement as distinct architectural concerns.

Never treat signing in as equivalent to purchasing Plus.

Never treat a client-side Boolean as the authoritative subscription state.

Users must retain access to their existing local personal data when their subscription expires.

An expired subscription must not delete tasks, plans, history, work periods or other personal data.

Define safe behavior for premium-created data when an entitlement is lost and subsequently restored.

Ordinary reminders and existing scheduled commitments must continue functioning offline.

### V3-B — Start Task / Activity Mode

Current reminder behavior primarily offers:

Complete | Snooze

Introduce a third distinct action:

Complete | Start Task | Snooze

Support this experience in Mission Mode and relevant notification actions.

Definitions:

Complete:
The user confirms that the task has actually been completed.

Start:
The user acknowledges the reminder and commits to working on the task.

Snooze:
The user postpones the reminder because they are not ready to begin.

Starting a task must never automatically mark it completed.

When starting a task, allow the user to select an estimated work duration.

Potential presets:

- 5 minutes
- 10 minutes
- 15 minutes
- 30 minutes
- 1 hour
- Custom duration

Create a persisted active task session.

When the selected duration expires, Tsk.R checks whether the task has been completed.

Potential actions:

- Complete.
- Still working.
- Extend duration.
- Stop session or defer.

Define the exact lifecycle and UX before implementation.

Activity Mode requirements:

- Persist active session state in Room.
- Survive process death and device reboot.
- Do not depend on an in-memory countdown.
- Derive remaining time from persisted timestamps.
- Use appropriate Android alarm and notification scheduling.
- Avoid unnecessary continuous foreground services.
- Prevent duplicate completion-check alarms.
- Cancel or reconcile obsolete alarms when sessions end.
- Support recurring task occurrences independently.
- Preserve checklist state.
- Integrate with Tasks, Home, Calendar and Personality Engine.
- Record relevant lifecycle events for future insights.
- Define multi-device behavior before cloud synchronization.

A session duration is not a task deadline and must not be confused with a multi-day work period.

### V3-C — Task Duration / Work Periods

Support two distinct scheduling concepts:

1. Point-in-time tasks.
2. Tasks associated with a work period.

A work period represents a commitment spanning a start and end date/time.

Example:

Finalize bed design
October 5 through October 13

A work-period task may include:

- Start date/time.
- End date/time.
- Optional color.
- Optional start reminder.
- Optional intermediate check-ins.
- End-of-period reminder.
- Completion status.
- Optional Plan association.

Work periods do not imply continuous active work throughout the entire period.

They must remain distinct from Activity Mode sessions.

Calendar requirements:

- Render work periods as connected date-range indicators or bars.
- Support ranges crossing calendar weeks and months.
- Handle overlapping work periods.
- Preserve ordinary point-in-time reminder indicators.
- Use accessible visual distinctions in addition to color.
- Integrate with Material 3 Expressive.
- Maintain dynamic Material You colors where appropriate.

Scheduling requirements:

- Validate start and end boundaries.
- Define date-only versus date-time semantics.
- Handle time zones and daylight-saving changes.
- Support editing and cancellation safely.
- Avoid duplicate start/end alarms.
- Define overdue behavior.
- Support early completion.
- Do not automatically mark tasks complete at the end of a period.

Investigate recurring work periods separately before adding unnecessary recurrence complexity.

### V3-D — Plans + Work Period Integration

Extend the existing Plans system to support tasks associated with work periods.

Plans remain optional.

Tasks may exist independently or belong to a Plan.

Plans may contain:

- Point-in-time tasks.
- Unscheduled tasks.
- Recurring tasks.
- Work-period tasks.

Example:

Plan: Build My Bed

Task 1: Finalize dimensions
October 5–13

Task 2: Finalize materials
October 14–18

Task 3: Obtain estimates
October 19–23

Plan progress must remain based on actual task completion, not merely elapsed time.

Integrate:

- Plan details.
- Task details.
- Calendar.
- Plan deadlines.
- Work-period visualization.
- Personality context.
- Relevant personal insights.

Do not turn Plans into a full Gantt chart, Kanban board or enterprise project management system.

Keep the experience lightweight.

### V3-E — Voice Assistant & Gemini Integration

Investigate official Android technologies that allow external assistants to interact with Tsk.R.

Primary research candidate:

Android AppFunctions.

Official documentation:
https://developer.android.com/ai/appfunctions

Investigate Android App Actions and other officially supported alternatives where appropriate.

Desired initial experience:

"Hey Google, remind me to read at 9 PM using Tsk.R."

"Hey Google, create an important task in Tsk.R for tomorrow."

"Hey Google, add buying wood to my Bed Project."

Potential future capabilities:

- Create tasks.
- Create reminders.
- Create recurring reminders.
- Retrieve upcoming tasks.
- Associate tasks with Plans.
- Create work periods.
- Start Activity Mode.
- Reschedule tasks.
- Complete tasks.

Initial implementation should prioritize task and reminder creation.

Requirements:

- Reuse existing domain use cases and repositories.
- Do not create a second reminder engine.
- Validate all externally supplied parameters.
- Resolve ambiguous dates and times safely.
- Require clarification or confirmation for ambiguous or consequential operations.
- Prevent duplicate task creation.
- Protect private task information.
- Return accurate success or failure results.
- Respect account and entitlement boundaries.
- Preserve local-first operation where supported.

Research current:

- Android version requirements.
- AppFunctions API maturity.
- Gemini integration availability.
- Developer preview or enrollment requirements.
- Google Play publishing requirements.
- Supported devices and regions.
- Testing tools.

Do not claim production Gemini integration is available until verified.

If platform access is unavailable, record the blocker and continue other V3 workstreams.

Do not make the entire V3 release dependent on external Gemini approval.

### V3-F — Quick Capture

Reduce the friction between remembering an intention and recording it.

Allow users to create a task with minimal required input.

A task may initially contain only a title.

Optional scheduling shortcuts:

- Today.
- Tomorrow.
- This weekend.
- Custom date/time.
- Decide later.

Unscheduled tasks should appear in an appropriate Inbox or Unscheduled filter within the existing Tasks experience.

Do not introduce an additional bottom navigation destination unless justified and approved.

Potential entry points:

- In-app Quick Capture.
- Home screen widget.
- Android app shortcuts.
- Android Quick Settings tile.
- Android share target.
- Gemini integration.

Implement entry points incrementally according to feasibility.

Requirements:

- Fast task creation.
- Minimal interaction.
- Support unscheduled tasks.
- No accidental alarm scheduling.
- Reuse the canonical task creation use case.
- Support later scheduling and Plan association.
- Integrate with Personality Engine.
- Preserve data through backup and synchronization.

Avoid implementing a separate database or parallel task model for captured tasks.

### V3-G — Smart Rescheduling & Flexible Snooze

Replace the fixed five-minute-only snooze experience with flexible options.

Potential options:

- 5 minutes.
- 15 minutes.
- 30 minutes.
- 1 hour.
- Later today.
- Tomorrow.
- Custom duration or date/time.

Distinguish:

Snooze:
Temporarily defer a reminder.

Reschedule:
Change the underlying scheduled commitment.

Start:
Begin an active work session.

Define precise behavior for each operation.

Requirements:

- Integrate with Mission Mode.
- Integrate with notification actions.
- Preserve recurring occurrence semantics.
- Avoid unintended changes to recurrence templates.
- Handle work-period start/end reminders appropriately.
- Persist snooze state.
- Cancel obsolete alarms.
- Prevent duplicate alarms.
- Handle reboot and process death.
- Integrate with Personality Engine.
- Record appropriate events for personal insights.

Implement V3-G alongside V3-B where practical.

### V3-H — Personal Insights & Weekly Review

Introduce lightweight, actionable personal insights.

Potential metrics:

- Tasks completed.
- Completion rate.
- Tasks started.
- Tasks started on time.
- Snooze frequency.
- Rescheduling frequency.
- Overdue tasks.
- Recurring task consistency.
- Activity Mode sessions.
- Plan progress.
- Weekly completion patterns.

Do not introduce metrics without clearly defining their semantics.

Define:

- Reporting periods.
- Time-zone behavior.
- Recurring occurrence counting.
- Unscheduled task treatment.
- Deleted task treatment.
- Historical event retention.
- Completion rate denominators.
- Duplicate event prevention.

Basic insights should be available locally.

Advanced insights may become Plus benefits after entitlement decisions are finalized.

The Personality Engine may use insights to generate contextual observations.

Keep messages humorous, supportive and constructive.

Do not shame users or make unsupported psychological or health assessments.

Do not introduce external AI services merely to calculate basic statistics.

### V3-I — Backup, Recovery & Data Ownership

Treat backup, recovery and data ownership as a first-class engineering workstream.

Support:

- Local backup.
- Local restoration.
- Versioned backup formats.
- Data export.
- Optional cloud backup.
- Safe restoration.
- Safe account adoption.
- Account switching.
- Conflict resolution.
- Data migration.
- Account deletion.
- Subscription expiration and restoration.

Distinguish backup from synchronization.

Backup:
A recoverable snapshot of user data.

Synchronization:
Ongoing reconciliation of changes across devices.

Do not treat these as interchangeable systems.

Requirements:

- Preserve existing V2.2 user data.
- Never use destructive Room migrations in production.
- Validate backup integrity and schema compatibility.
- Make restoration transactional where practical.
- Reject invalid or incompatible data safely.
- Preserve stable identifiers and relationships.
- Prevent cross-account data leakage.
- Require explicit confirmation before adopting unbound local data into a cloud account.
- Do not silently overwrite existing local or cloud data.
- Define merge and replacement behavior.
- Handle interrupted operations safely.
- Reconcile reminder scheduling after restoration.
- Prevent duplicate alarms after restore or sync.
- Define device-local versus synchronized data.
- Protect sensitive user information.
- Provide clear account deletion and data export paths.

Users must retain ownership of their personal data regardless of subscription state.

### Critical Implementation Strategy

Apply lessons learned from Budget.R development.

Do not fully implement subscriptions, synchronization and cloud backup before the functional V3 data models are established.

However, do not postpone their architectural design until the end.

Use the following strategy:

Design connected infrastructure early.
Implement functional features next.
Complete connected infrastructure after the functional feature models stabilize.

Every feature implementation must account for:

- Local persistence.
- Stable identifiers.
- Data ownership.
- Future synchronization.
- Future backup and restoration.
- Schema migration.
- Offline operation.
- Account boundaries.
- Free versus Plus entitlement.
- Subscription expiration.
- Subscription restoration.
- Multi-device conflicts.
- Deletion semantics.
- Alarm reconciliation.

Do not implement an entire speculative synchronization framework before it is needed.

Introduce only the foundational contracts and metadata justified by the approved architecture.

Avoid premature abstraction and unnecessary rewrites.

### Proposed Development Sequence

Phase 0 — V3 Foundation

- Inspect the actual V2.2 codebase.
- Establish the current production baseline.
- Identify architecture, modules, data models and dependencies.
- Identify current Room schema and migration history.
- Inspect scheduling and alarm lifecycle.
- Inspect navigation, widgets and Personality Engine.
- Establish future account, entitlement and synchronization boundaries.
- Establish V4 mascot-compatible event boundaries.
- Conduct early technical feasibility research.
- Create the V3 master roadmap document.

Phase 1 — Task Lifecycle

- V3-B: Start Task / Activity Mode.
- V3-G: Smart Rescheduling & Flexible Snooze.

Phase 2 — Extended Scheduling

- V3-C: Task Duration / Work Periods.
- V3-D: Plans + Work Period Integration.

Phase 3 — Productivity Experience

- V3-F: Quick Capture.
- V3-H: Personal Insights & Weekly Review.

Phase 4 — Assistant Integration

- V3-E: Voice Assistant & Gemini Integration.
- Perform research earlier if appropriate.
- Implement only when platform support permits.
- Do not block the remaining V3 roadmap.

Phase 5 — Connected Infrastructure

- V3-A: Optional account, Free and Plus, synchronization and billing.
- V3-I: Backup, recovery and data ownership.
- Finalize the entitlement matrix.
- Implement complete connected behavior against the stabilized data models.

Phase 6 — Production Readiness

- Migration verification.
- Data integrity.
- Reminder reliability.
- Subscription lifecycle verification.
- Security and privacy.
- Performance.
- Accessibility.
- Google Play compliance.
- Controlled release preparation.

The roadmap IDs are permanent feature identifiers, not implementation order.

## Repository architecture

Paths below are relative to `app/src/main/java/com/brixavier/tskr/` unless specified.

| Area | Implementation and reuse |
| --- | --- |
| Startup and composition | `MainActivity.kt` uses splash/onboarding and manual construction through `ReminderViewModelFactory`, a singleton Room database/DAO and `ReminderScheduler`. The manifest declares no app-specific Application subclass or DI framework. MainActivity also wires channels and permission UI, consent, Play update/review and the widget worker. |
| Navigation and state | `MainActivity.kt` and `ui/ReminderScreen.kt` use a Compose Screen enum with Home, Tasks, Plans, Calendar and Settings, locally saved tabs/filters, selection-driven detail sheets and intent entry points. Preserve `EXTRA_OPEN_ADD_SHEET` and `EXTRA_OPEN_REMINDER_ID`. `ReminderBloc` is a ViewModel exposing StateFlow from combined Room flows plus ephemeral messages and UI state, observed via lifecycle-aware collection. Compose owns navigation, editor interaction and transient form state. |
| Domain boundary | Compose dispatches `ReminderEvent` → `ReminderBloc` coordinates DAO/Room writes and alarm, notification and widget side effects → Room Flow updates screen state. `data/ReminderDao.kt` supplies reusable transactional operations and `engine/RecurrenceEngine.kt` supplies recurrence calculations. A separate task repository or use-case layer was not found. Platform entry points construct Room/scheduler directly and share selected DAO operations. |
| Local settings | SharedPreferences (including `tsk_r_prefs` and `sound/SoundPreferences.kt`) carry onboarding, settings, streak and sound preferences. No production DataStore use identified. Permissions, notification channels, audio URI access and widget configuration belong to the device. |
| Plans and editor | `ui/PlanDetailScreen.kt`, `ui/PlanNoteEditorAdapter.kt`, `ui/richeditor/` and `model/document/` project note-section content into structured editable documents with serialization/legacy input handling, editor history, and save callbacks. The per-section coordinator in `bloc/ReminderBloc.kt` orders revisions, overlays pending writes until Room catches up, rejects stale writes and guards deletion/rollback. Editor flushes on relevant navigation and lifecycle events. Failed revisions can retry while the ViewModel lives. **Uncommitted revisions are not guaranteed to survive abrupt process termination.** Runtime revision sequences are neither database revisions nor a sync protocol. |
| Ads and consent | `ad/AdManager` and `AdConsentManager` are interfaces with `AdMobManager` and `UmpConsentManager` implementations. MainActivity wires them, the SDK initializes when consent allows ad requests, and eligibility/native loaders govern in-app placements. Existing production AdMob/UMP and the approved “Do not introduce advertisements” requirement coexist. Retaining or removing existing ads is an open owner decision. |
| Widgets | `widget/WidgetDataResolver.kt` reads Room for upcoming content, filters completed Plans and tracks optimistic completion in memory. Glance renders Next Up with MainActivity intent entry points. Mutations refresh Glance. `WidgetUpdateWorker` provides a unique hourly periodic refresh via WorkManager with KEEP. Time-sensitive reminders use AlarmManager. |

## Data and Room foundation

All five tables use string UUID primary keys. Preserve existing IDs and relations through migration and restore. No account owner, durable change revision or deletion tombstones are present in these entities.

| Entity / table | Current semantics |
| --- | --- |
| `Reminder` / reminders | Task definition and recurrence template in one row. Non-null local date/time strings in `yyyy-MM-dd` / `HH:mm`, active flag, recurrence fields, alert configuration, notes and serialized checklist. Optional indexed `planId` FK sets null on Plan deletion. No creation, modification or completion timestamp. |
| `ReminderOccurrence` / reminder_occurrences | Concrete dated commitment with pending/completed/skipped status, completion epoch, snooze-until epoch and snooze count, copied alert stages and per-occurrence checklist. No created/modified timestamp. Nullable indexed template and Plan FKs set null on deletion. Also indexed by status and date/time. Completed occurrences provide partial history. Delete removes pending occurrences before deleting the definition, preserving detached completed history. |
| `Plan` / plans | Optional grouping and deadline, identity/category/color, active/completed status, created epoch and nullable completion epoch. No updated timestamp. V15 normalizes unsupported legacy status to active. |
| `PlanStep` / plan_steps | Independent Plan checklist with order, created/updated epochs and completion Boolean. No completion timestamp. Required cascading Plan FK, indexed by Plan and Plan/order. No alarms. |
| `PlanNoteSection` / plan_note_sections | Titled serialized document and sort order, created/updated epochs, same FK, cascade and index pattern as steps. Backup should preserve committed raw content and section ordering. |

`ReminderDatabase` opened `reminder_database` at schema 15 in the V2.2 baseline, registering every migration from 6→7 through 14→15. The chain introduces recurrence and backfills occurrences (6→7), adds stage flags (7→8), adds Plans/FKs (8→9), adds notes/steps (9→10), evolves occurrence snooze and recurrence configuration (10→12), adds Plan category and color metadata (12→14), then adds Plan completion timestamps/status normalization (14→15). No production destructive fallback was found. Schema export was disabled in V2.2. B-01 enables export for schema 16. An earlier installed schema below 6 would need separate provenance and upgrade-path evidence before claiming support.

DAO transactions cover completion with single pending successor generation, restore with a pending guard, assignment/detachment, template deletion, Plan deletion and complete/reopen, and editing the template plus pending occurrence. The single-pending rule is enforced by operations, with no unique pending constraint found. The FND-02 fixture plan below specifies a reproducible schema-15 baseline before a schema bump. Test installed-data upgrades with active, snoozed and completed occurrences, checklists, detached history, Plans/steps/notes and document formats. Include clean install and convergence of migrated versus fresh schema. Verify migration from the oldest supported installed starting point using release evidence.

## Lifecycle and scheduler

| Entry or operation | Existing behavior and planning consequence |
| --- | --- |
| Create / edit / activate | BLoC constructs a definition and its first pending occurrence (recurrence via `RecurrenceEngine`), schedules it and refreshes the widget. Edit uses the DAO transaction to update the definition and preserve/reconcile the pending occurrence ID, retaining checklist progress and clearing stale snooze. Toggle handles pending cancellation/deactivation or occurrence restoration/creation. Review the creation write boundary and stage side effects when adding shared commands. |
| Delivery and Mission Mode | `scheduler/ReminderScheduler.kt` owns due, 24-hour and 7-day scheduling. `receiver/AlarmReceiver.kt` asynchronously loads the exact pending occurrence or checks a legacy active reminder, constructs the channel/notification and targets MainActivity or important-task full-screen `AlarmActivity`. The latter renders Mission Mode and processes Complete/Snooze. Delivery depends on platform permission/channel/lock-screen state. |
| Complete / delete | UI, Mission Mode and notification receiver share DAO occurrence completion but orchestrate their own side effects. Completion guards pending status, writes the timestamp, deactivates a one-off definition or creates at most one pending recurrence successor with a reset checklist from its template. Callers cancel obsolete alarms/notifications and schedule the successor. BLoC handles streak messaging and Glance refresh. Template deletion cancels related alarms/notifications, removes pending occurrences and leaves completed history. Plan complete/reopen updates status/timestamp and refreshes views/widgets while preserving tasks, notes, steps, and their schedules. |
| Snooze / reschedule | Five-minute snooze paths in the BLoC, AlarmActivity and NotificationActionReceiver move occurrence date/time and store snooze-until/count. Mission Mode also has a legacy template path. Editing series scheduling uses the template update path. Completion calculates the next recurrence after the occurrence's current date, so a snooze across a day boundary can affect successor choice even while the recurrence rule stays intact. Keep the original scheduled commitment available for recurrence and insights in Phase 1. |
| Reboot / update / process death | `BootReceiver` handles boot, declared quick boot and `ACTION_MY_PACKAGE_REPLACED`. It schedules pending occurrences and separately enumerates active templates for the legacy path. That query returns active templates broadly, so parallel legacy alerts require targeted validation. System-held alarms may fire after the process dies, and receivers reload from Room. Room writes and platform effects occur separately. A crash between them can leave a missed or obsolete alarm until reconciliation. Expired stages are canceled/skipped on scheduling. |
| Identity and permissions | Explicit immutable broadcasts use update-current for setup and no-create for cancellation, with a masked 24-bit ID hash times 10 plus stage offsets. Extras carry IDs and stage but do not distinguish PendingIntent identity. Hash collisions and duplicated legacy/occurrence scheduling can replace or cancel another alarm. Notifications and notification actions have their own identity paths. Exact alarms use allow-while-idle exact when access permits, otherwise inexact. Manifest declares exact alarms, post notifications, full-screen intent and boot permissions. MainActivity coordinates permission UX and channels. AlarmReceiver attaches the full-screen intent for important alerts, with no explicit canUseFullScreenIntent check located there. Verify API 31+ exact access, API 33+ notification denial and API 34+ full-screen eligibility and heads-up fallback in the release matrix. |

For V3, retain one scheduling owner and preserve existing request codes and stage cancellation behavior through rollout. New session checks and period start/check-in/end alerts should have explicit purpose and stable owner identity, replace previous generations idempotently, and validate current persisted status/generation on delivery. Restore and sync should rebuild desired local alarms after a successful Room write and cancel obsolete alarms and active notifications. Add permission changes, time-zone/DST and process-death recovery to coverage. Unscheduled tasks produce zero alarms. WorkManager remains suitable for deferrable reconciliation or refresh, with user-visible time checks owned by the reminder scheduler.

## Proposed decisions and minimum Phase 1 foundation

| Decision | Evidence and recommendation | Alternatives and consequences | Approval |
| --- | --- | --- | --- |
| FND-D01 · Lifecycle ownership | Existing UUID occurrence and completion transaction already isolate recurring work. Reuse that identity for scheduled sessions, including one-offs. Define a future eligible occurrence path for unscheduled tasks before connecting Quick Capture. Persist session identity, state, start/target timestamps and target linkage. Use the approved single-active-session rule with occurrence ownership. | A separate session row keeps checklist and task state independent, allows transactional end/completion and gives backup a stable reference. Define concurrent starts, starting without a schedule, completion while active, extension, stop/defer, missed checks, restart and future cross-device conflicts before coding. | Owner-approved invariant, mechanics in FND-02 |
| FND-D02 · Scheduling semantics and delivery | Date/time mutation on snooze and masked hash identities warrant one narrow shared lifecycle command path across UI, Mission Mode and notification actions. Separate scheduled time from effective snooze, update by exact occurrence, and derive alarm intent from persisted committed state. Use collision-resistant identity for new alarm purposes and preserve legacy cancellation. | Continuing caller-specific writes risks stale notifications and divergent recurrence. Migrating all existing identities at once requires compatibility cancellation and more upgrade risk. Choose duplicate/stale-delivery guards and reconciliation before adding an outbox or any scheduler table. Backups contain commitments and session timing. Device alarms are reconstructed. | Owner-approved operation split and anchors, mechanics in FND-02 |
| FND-D03 · Event semantics | Completion rows and streaks already supply partial history. Reuse contextual Personality inputs; emit transient reactions from lifecycle results. Add only durable, idempotent event records required for insights that cannot be derived, with stable references, event timestamp and retention rules. | Derive metrics from current rows where possible. Full event sourcing would duplicate the Room source of truth. If durable events accompany mutations, commit them in the same transaction, define deletion and occurrence semantics, and export only eligible history. Replayed sync/restore must avoid user-facing reactions or duplicate alarms. | Owner-approved history principle, retention and deletion pending |
| Data evolution and ownership proposal | Preserve UUIDs and explicitly name logical owners for new records. Keep local data unbound by default, design an adoption boundary, and capture schema-15 evidence before a bump. Defer provider-specific IDs, per-entity ownership/revision columns and tombstones until a dataset boundary and conflict model justify them. | Per-row metadata supports mixed ownership at greater query and migration cost. Dataset-scoped ownership simplifies isolation but needs explicit adoption/switch rules and an account-bound routing boundary. Evaluate account switching, conflicts, deletion, backup portability and device alarm rebuild with realistic V2.2 fixtures. | Owner before connected design or destructive replacement semantics |
| Extended scheduling proposal | Reuse task/occurrence and Plan relations. Model a work period as an optional window and define timing and reminder purpose before selecting columns or a related row. | Embedding a single window is simpler. A related row favors independently editable or multiple windows but adds lifecycle/sync complexity. Decide date-only/time-zone/DST behavior, overlaps, early completion, overdue rules, recurrence and backup representation before anything schedules. | Owner before Phase 2 |

Task definition supplies intent and recurrence rules. Occurrence is the instance. Scheduled commitment is the time the user intends to act. An active work session records actual work and a check time. A multi-day period is a planning window. A historical event records a meaningful transition. Existing rows already represent several of these concepts. Phase 1 needs a minimal persisted session model and snooze/commitment semantics, with a targeted schema change only after the contract and migration evidence are approved.

## Connected, backup and entitlement boundaries

- Authentication proves identity via optional Credential Manager Google sign-in. Map verified provider identity to an internal account key. Local ownership controls which dataset can be adopted and accessed. Require explicit confirmation before adopting an unbound dataset and isolate account switches, sign-out, deletion and exports. An Android/Google Play account and a Tsk.R account can differ. Never silently merge, transfer or overwrite across accounts.
- Plus is a server-verified entitlement independent of identity. Verify purchase tokens and account mapping via Play Developer API, process RTDN by fetching authoritative state, acknowledge verified purchases idempotently, and reconcile/query Play upon restoration and account changes. Pending transactions grant no entitlement. Define verified offline cache expiration, grace, hold, cancellation through paid-through date, expiration, refunds/revocations and mismatch recovery. Core offline reminders and local data continue across entitlement loss, including premium-created personal records. Pricing, offline policy, exact tiers, Gemini and existing ads await owner decisions. [Credential Manager](https://developer.android.com/identity/sign-in/credential-manager-siwg) · [Purchase security](https://developer.android.com/google/play/billing/security) · [Subscription lifecycle](https://developer.android.com/google/play/billing/lifecycle/subscriptions)
- Platform backup is enabled through the [manifest](../app/src/main/AndroidManifest.xml). No app-specific extraction rules, custom backup agent or user-controlled backup/export path were identified. Verify platform backup coverage by Android/version/device separately. Local backup is a user-controlled recoverable snapshot, export is portable user data, optional cloud backup stores snapshots, and sync reconciles ongoing changes. Cloud tokens, entitlement cache, alarm handles, permission status, transient editor state and device sound/widget settings need explicit inclusion/exclusion rules.
- Define a versioned payload with stable identifiers and relationships for tasks, recurrence templates/occurrences, Plans, checklist steps, note documents, sessions, periods, durable events and portable preferences. Preserve committed editor revisions and flush where feasible. Stage and validate integrity, version, account ownership and referential consistency before transactional import. Require explicit merge/replacement selection, recover safely from interruption, rebuild alarms and refresh widgets after successful commit. Keep backups and sync separate in storage lifecycle, deletion, consent and recovery policy.

## Personality and V4

`personality/PersonalityEngine.kt`, `PersonalityContext.kt`, `MessagePools.kt` and `BehavioralContextResolver.kt` already separate message generation and pool rotation from Android. The context includes action, intensity, urgency, recurrence, streak, time, overdue and snooze behavior, caught-up state and Plan progress/deadline/status. Friendly/playful/accountability/mission intensities inform tone. BLoC/Compose, reminders, Mission Mode and widgets select contexts and present results. Prefer small semantic event contracts at successful lifecycle boundaries, including task created/due/started/completed/snoozed/rescheduled/overdue, session extended, Plan completed, streak milestone, all caught up and Mission Mode entered. Share contextual meaning between verbal and future visual reactions. Keep ephemeral reactions out of durable history unless the analytics purpose warrants retention. V4 mascot remains **DEFERRED / ON HOLD**, with species, art, animation and framework decisions deferred.

## External feasibility research

- **AppFunctions, 2026-12-09.** Android Developers documents an experimental platform API and Jetpack integration on Android 16+, with authorized callers and privileged cross-app execution. Test registration via ADB and test function behavior independently. Gemini end-to-end testing and publishing require Connected Apps Platform preview access, Google Connected Console, linked Play app, supported mobile device, submitted bundle and matching testers on a testing track. Publishing requires the documented review/metadata process, and availability is tied to listing languages/country targeting. Tsk.R enrollment, test device/market availability and live production use remain unverified. The authorized API 35 emulator cannot exercise Android 16 AppFunctions. [Overview](https://developer.android.com/ai/appfunctions) · [Testing](https://developer.android.com/ai/appfunctions/add-appfunctions) · [Connected Console](https://developer.android.com/ai/appfunctions/create-manage-connected-apps)
- **App Actions.** The documented Google Assistant alternative uses supported built-in intents or app capabilities and intent fulfillment, with an Android Studio test preview and Play review. Confirm task-creation intent fit, supported locales/devices and real Assistant availability before selecting it. It carries no assurance of Gemini support. [App Actions](https://developer.android.com/develop/devices/assistant/overview) · [Test tool](https://developer.android.com/develop/devices/assistant/test-tool)
- **Backend shortlist.** Oracle Cloud Always Free suggests a self-managed runtime with explicit patching and recovery. Firebase warrants review for managed identity/document storage/functions and per-operation billing. Supabase warrants review for relational consistency and row-level access controls. Cloudflare warrants review for edge execution and managed storage with data locality/consistency evaluation. User-owned Google Drive warrants review as an optional snapshot destination with separate authorization, retention and recovery UX. Compare eligibility, regions, free-tier limits, quotas, reclamation, auth, storage/requests, security, monitoring, recovery, maintenance, verifier/RTDN support, reliability, lock-in and scaling against provisional USD $1.99 pricing at several user counts. Current provider terms and comparative economics remain pending a bounded Phase 5 research item. No provider selected or service provisioned.

## Owner-approved foundation decisions

- **FND-D01.** Only one active Activity Mode session at a time. Each session belongs to a specific task occurrence. The FND-02 contract below proposes transitions and enforcement.
- **FND-D02.** Notification snoozing, individual occurrence rescheduling and recurring schedule editing are distinct operations. Preserve recurrence anchors unless the recurring schedule is explicitly edited. The FND-02 contract below proposes alarm identity and reconciliation.
- **FND-D03.** Use existing persistent records and add only essential durable lifecycle events that cannot reliably be reconstructed. Initial retention follows FND-D08. Future deletion controls are pending.
- **FND-D04.** Activity duration is optional. Continue keeps the session active and clears its automatic completion-check deadline. Extend creates a new deadline. Expiry never completes the task.
- **FND-D05.** Use monotonic timing when the stored and current boot identifiers match, with a persisted wall-clock deadline for recovery across reboot.
- **FND-D06.** Preserve an active session while the exact owning occurrence is valid. Schedule changes never restart its timer.
- **FND-D07.** Recover legacy recurrence anchors only when reliable evidence establishes them. B-01 leaves existing recurrence dates and snooze state as stored.
- **FND-D08.** Retain essential local activity history without automatic time-based deletion in initial V3. Provide deletion controls later and retain no unnecessary deleted-task content.

## Preserved baselines

- V2 maintenance remains on `v2.1-development` in `C:\Users\Brix\Desktop\R.Suite\Tsk.R-Procrastinateless`. Annotated tag `v2.2.0` and the GitHub maintenance branch resolve to reconstructed V2.2 source commit `8a18c09491e0606016dd179e2ec26c0380178272`. Exact source-to-upload provenance remains unverified.
- V3 starts from that commit on `v3-development` in `C:\Users\Brix\.codex\worktrees\v3-development\Tsk.R-V3`. Codex worktree placement uses the managed worktree directory. The owner accepted FND-01A with observations and authorized the FND-02 contract and one AGENTS.md correction.

## Work-item register and gates

| Phase | Item / feature | Status | Prerequisite or gate |
| --- | --- | --- | --- |
| 0 | TSKR-V3-FND-01 · Production Baseline Inspection and V3 Master Roadmap | ACCEPTED | Owner accepted FND-01 as complete with open decisions. Exact release provenance remains unverified. |
| 0 | TSKR-V3-FND-01A · V2.2 Baseline Preservation and V3 Worktree Initialization | ACCEPTED | Owner accepted FND-01A with observations. Reconstructed baseline, tag and linked V3 worktree verified. |
| 0 | TSKR-V3-FND-02 · Phase 1 Lifecycle and Alarm Contract | ACCEPTED | Owner accepted FND-02 with open decisions and authorized B-01. |
| 1 | TSKR-V3-B-01 · Persist the Activity Mode session invariant | ACCEPTED | Owner accepted B-01 with observations. |
| 1 | V3-B, V3-G | ACCEPTED | Owner accepted P1-01 integrated Phase 1 verification with observations. |
| 2 | TSKR-V3-C-01 · Work Periods foundation | ACCEPTED | Owner accepted the local range model and focused tests with observations. |
| 2 | TSKR-V3-C-02 · Work Period persistence | ACCEPTED | Owner accepted C-02 with observations. |
| 2 | TSKR-V3-C-03 · Work Period domain and lifecycle integration | ACCEPTED | Owner accepted C-03 with observations. |
| 2 | TSKR-V3-C-04 · Work Period alarms and time-zone reconciliation | ACCEPTED | Owner accepted C-04 with observations and authorized C-05. |
| 2 | TSKR-V3-C-05 · Work Period creation and editing | ACCEPTED | Owner accepted C-05 as PASS WITH OBSERVATIONS and authorized C-06. |
| 2 | TSKR-V3-C-06 · Calendar Work Period range visualization | ACCEPTED | Consolidated Calendar delivery accepted with observations. |
| 2 | TSKR-V3-C-06-UI-01 · Hybrid Calendar visual redesign | ACCEPTED | Hybrid design accepted with observations. |
| 2 | TSKR-V3-C-06-UI-02 · Calendar final polish | ACCEPTED | Final polish accepted with observations. |
| 2 | TSKR-V3-D-01 · Work Period and Plan integration | ACCEPTED | Owner accepted D-01 as PASS WITH OBSERVATIONS. Checkpoint `96cecb5` was verified on `origin/v3-development`. |
| 2 | TSKR-V3-P2-01 · Integrated Phase 2 acceptance | ACCEPTED | Owner accepted the revised PASS WITH OBSERVATIONS verdict and closed Phase 2. The original BLOCKED verdict remains below. |
| 2 | TSKR-V3-P2-01-R01 · Mission Mode voice removal and closure readiness | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS. Full live TalkBack remains a release-readiness requirement. |
| 3 | TSKR-V3-F-01 · Quick Capture domain and persistence foundation | ACCEPTED | Revised PASS WITH OBSERVATIONS accepted. The original schema-21 BLOCKED verdict remains below. |
| 3 | TSKR-V3-F-01-R01 · Room 22 migration and Quick Capture foundation | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS. The consolidated checkpoint `e7b63dd` was verified on `origin/v3-development`. |
| 3 | TSKR-V3-F-02 · In-app Quick Capture | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS. Checkpoint `084dc87` was verified on `origin/v3-development`. |
| 3 | TSKR-V3-F-03 · Home commitment awareness and unscheduled task management | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and authorized the consolidated checkpoint. |
| 3 | TSKR-V3-F-04 · Quick scheduling shortcuts | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and authorized the checkpoint. |
| 3 | TSKR-V3-F-05 · Android capture entry points and Loose Ends widget | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and authorized the checkpoint. |
| 3 | TSKR-V3-F-06 · Integrated Quick Capture acceptance | PASS WITH OBSERVATIONS | Owner accepted PASS WITH OBSERVATIONS. |
| 3 | V3-F · Quick Capture | CLOSED | Owner accepted F-06 as PASS WITH OBSERVATIONS. |
| 3 | TSKR-V3-H-01 · Personal Insights foundation | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and approved decisions for the initial metrics. |
| 3 | TSKR-V3-H-02 · Local metric calculations | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS. |
| 3 | TSKR-V3-H-03 and R01 · Basic Personal Insights | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS. |
| 3 | TSKR-V3-H-04 · Advanced Personal Insights | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS. |
| 3 | V3-H · Personal Insights and Weekly Review | CLOSED | Owner accepted H-07 as PASS WITH OBSERVATIONS. H-08 remains deferred. |
| 3 | TSKR-V3-P3-01 · Phase 3 Integrated Acceptance | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and formally closed Phase 3. |
| 4 | V3-E | PLANNED | Verified platform access and viable creation intents. Access blocks assistant shipping only. |
| 5 | V3-A, V3-I | PLANNED | Stable feature models, ownership/backup design, cost/entitlement decisions and approved provider/account approach. |
| V3-UX | TSKR-V3-UX-02 · Home and primary navigation refinement | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS. Follow-up dispositions are recorded in the UX-02 section. |
| V3-UX | TSKR-V3-UX-03 · Personal Insights and Weekly Review assessment | ACCEPTED | Owner accepted COMPLETE WITH FINDINGS and authorized UX-04. |
| V3-UX | TSKR-V3-UX-04 · Personal Insights and Weekly Review refinement | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and formally closed the refinement scope. |
| V3-UX | TSKR-V3-UX-05 · Task Library and task management assessment | ACCEPTED | Owner accepted COMPLETE WITH FINDINGS and authorized UX-06. |
| V3-UX | TSKR-V3-UX-06 · Task Library and task management refinement | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and closed the refinement scope. |
| V3-UX | TSKR-V3-UX-07 · Task Creation and Editing assessment | ACCEPTED | Owner accepted COMPLETE WITH FINDINGS and authorized UX-08. |
| V3-UX | TSKR-V3-UX-08 · Task Creation and Editing refinement | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and closed the refinement scope. |
| V3-UX | TSKR-V3-UX-09 · Plans and Goal Management assessment | ACCEPTED | Owner accepted COMPLETE WITH FINDINGS and closed the read-only review. |
| V3-UX | TSKR-V3-UX-10 · Plans and Goal Management refinement | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and closed the refinement scope. |
| V3-UX | TSKR-V3-UX-11 · Calendar and Schedule Management review | ACCEPTED | Owner accepted COMPLETE WITH FINDINGS and approved bounded UX-12 implementation. |
| V3-UX | TSKR-V3-UX-12 · Work Period and Calendar refinement | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and closed the Calendar and Work Period UX scope. END ledger gate subsequently closed in Phase 6. |
| V3-UX | TSKR-V3-UX-13 · Activity Mode UX assessment | ACCEPTED | Owner accepted COMPLETE WITH FINDINGS and closed the source assessment. |
| V3-UX | TSKR-V3-UX-14 · Activity Mode management refinement | ACCEPTED | Owner accepted PASS WITH OBSERVATIONS and closed the management popup scope. |
| V3-UX | TSKR-V3-UX-15 · Activity Mode ongoing notifications and Live Updates | ACCEPTED | Owner accepted UX-15A and UX-15B as PASS. Activity Mode UX and notification scope closed. |
| 6 | V3 production readiness | PLANNED | Applicable release acceptance checks and owner approval. |
| V4 | Mascot | DEFERRED | Separate owner authorization. |

Use PLANNED, READY, IN PROGRESS, IMPLEMENTED, VERIFIED, BLOCKED, DEFERRED and ACCEPTED. ACCEPTED requires owner acceptance. Feature IDs are permanent. Each subsequent work item must read the relevant sections, run targeted checks and update this roadmap incrementally for status, consequential decisions, dependencies, blockers and acceptance. Keep one agent, sequential work and separate approval for commits, deployment and publication.

## FND-02 · Phase 1 lifecycle and alarm contract

The owner-approved decisions above govern this contract. Owner decisions FND-D04 through D08 supersede the earlier proposals on optional timing, Continue, clock authority, schedule edits, legacy anchors and retention. B-01 implementation details appear below; future scheduling remains proposed.

### Existing entry points and collision risks

| Entry point | Verified path and consequence |
| --- | --- |
| Tasks, Home and Calendar | `ReminderBloc.handleToggleReminder` calls `ReminderDao.completeOccurrenceTransaction` for completion and applies alarm, widget and UI effects. `handleSnoozeReminder` writes occurrence date/time and snooze fields, then schedules. The detail screen routes Edit through the template ID when present. `handleUpdateReminder` and `updateReminderTransaction` edit the series/template, rebase its pending row from the current local date and clear snooze. A dedicated occurrence move does not exist. |
| Mission Mode and notifications | `AlarmActivity` and `NotificationActionReceiver` call the completion DAO but manage their own platform effects. Both implement a separate five-minute snooze write. Mission Mode also has a legacy template snooze path. The notification receiver checks an exact pending occurrence. The completion DAO can fall back from a missing occurrence ID to a template lookup. Guard new actions by exact occurrence inside the mutation transaction so stale actions cannot reach a successor. |
| Deletion and recovery | BLoC cancels effects for deleted pending occurrences and removes them through `deleteTemplateTransaction`, retaining detached completion history. Boot/package replacement restores pending occurrences and separately schedules active templates, creating a possible second delivery path. Current exact/inexact scheduling lives in `ReminderScheduler`. `AlarmReceiver` reloads Room on delivery. `MainActivity` checks permission state, and WorkManager drives the periodic Glance refresh. Glance projects Room state and should refresh on committed lifecycle changes. |
| Identity | Legacy alarm broadcasts use the same component and masked 24-bit ID hash with stage offsets. Payload extras distinguish rows only after delivery. Existing notification IDs and action PendingIntents also use integer-derived identities. Setup, cancellation, UI action and delivery need independent tests for collisions and stale payloads. |

### Activity Mode

A template supplies task and recurrence data. An occurrence owns the scheduled commitment and checklist. A session tracks work on one occurrence. A completion check prompts for a decision. An explicit Complete command records task completion and invokes the existing single-successor recurrence path.

Propose one Room session table with a unique nullable active-slot column. Assign the single non-null slot to both `WORKING` and `CHECK_DUE`, and clear it for `ENDED`. Enforce the slot/state relationship at the transaction boundary and test it. Validate eligibility and acquire the slot in the same transaction across UI, Mission Mode and notification actions. A uniqueness conflict reloads the current session and returns the appropriate already-working or busy outcome. A singleton active table plus immutable history is an alternative if nullable uniqueness becomes awkward, at the cost of a second table and copy-on-end write. Never replace another active session implicitly.

Persist session UUID, occurrence UUID, phase, started-at epoch, current check deadline epoch, ended-at epoch and terminal outcome, plus a monotonically increasing action generation local to the session. Derive remaining time and the current total planned window from deadline minus start. Store an original estimate only if an approved metric requires it. Keep event identity independent of the mutable session generation. Define the occurrence FK and purge order so deleting an occurrence cannot orphan an active slot, private history or cancellation work.

| Command or observation | Proposed result |
| --- | --- |
| Start eligible occurrence | Only an exact, pending occurrence with an eligible task can acquire the slot. Write `WORKING` with an optional validated future check time. Future scheduling integration can consume snooze and suppress ordinary alerts for that occurrence while its session holds the slot. Leave progress intact. A missing, completed, canceled or superseded row is ineligible. Quick Capture without an eligible occurrence is deferred. |
| Start same occurrence again | Return the existing session and open its current state. Keep its deadline and history. Two concurrent starts yield one session and one start fact. |
| Start a different occurrence | Return busy with the active session. Offer an explicit Stop or Defer for that session. Once the end commits, the user can start the other occurrence; a competing start may acquire the slot first. Canceling the prompt leaves the current session active. |
| Deadline reached | A valid current-generation check changes `WORKING` to `CHECK_DUE` once. It holds the slot, shows an in-app prompt and posts one check notification if allowed. The occurrence stays pending. An early or stale delivery makes no transition. |
| Continue / extend | With the current revision, Continue returns to `WORKING` and clears the timer. Extend sets a new deadline from the action time. Both advance revision so obsolete checks and actions cannot mutate the session. |
| Stop / defer | End explicitly with `STOPPED` or `DEFERRED`, release the slot and withdraw the check. Stop leaves the occurrence pending and restores eligible future ordinary stages without immediately replaying elapsed ones. Defer requires a selected future snooze and writes it in the same transaction. Both preserve checklist progress and can be followed by a later start. |
| Complete explicitly | In one transaction validate the exact occurrence, complete it, end its session with `COMPLETED` if present, clear snooze and reconcile the existing recurrence successor. A racing check either commits before completion and is withdrawn, or sees the terminal state. Repeated Complete produces no second successor or event. |
| Delete/cancel or edit | Delete or deactivate the occurrence atomically ends the session with `CANCELED` before cleanup. For a same-ID edit or explicit schedule move, preserve the session deadline and checklist; reconcile ordinary alerts from the new commitment after the session ends. An edit that removes eligibility ends the session and invalidates its actions. |
| Recover | Reload Room after process death or boot. Re-arm the future deadline once, or move an elapsed `WORKING` deadline to `CHECK_DUE` once. Recovery of an already due session restores its single prompt without extending or completing it. A stopped session stays ended. |

Use monotonic elapsed time during the matching boot where available. Use the persisted recovery deadline otherwise. A committed CHECK_DUE stays due. Time-zone and DST changes affect display and future floating local task commitments. Scheduling, recovery, duration presets, and missed-check notification behavior are follow-up work.

### Snooze, occurrence move and recurring schedule edit

Preserve the series base date/rule in `Reminder` and the nominal recurrence slot for each generated occurrence. Propose a nominal recurrence date for recurring rows alongside the existing visible date/time and snooze epoch. The nominal date isolates successor generation at `ReminderDao.completeOccurrenceTransaction`: pass it as `afterDateStr` to `RecurrenceEngine.calculateNextDueDate` with the template base date and rule. Seed it on generation and change the pending slot only on an explicit recurring schedule edit. A title or Plan edit must not invoke schedule recomputation. Keep one pending successor per series, generate on completion, and use the engine's existing rules for clamped monthly dates. Do not loop through missed nominal dates or start an extra scheduler.

| Operation | Data and user-visible behavior | Alarm and history behavior |
| --- | --- | --- |
| Snooze occurrence notification | Update only the snooze epoch, cumulative count and action generation. Validate a future deadline. Calendar keeps the commitment date/time with an optional snoozed-until indicator. Template, nominal slot, checklist and completion history are preserved. While an Activity session is active, use its explicit Defer choice to snooze. | Dismiss current notification and replace prior snooze with one snooze alert. Suppress remaining advance/due alerts for that occurrence while snoozed, including when the dedicated snooze delivery lands on the same time as a due alert. Give Personality the accepted operation and count. Record an occurrence-scoped snooze event only for per-action timing that the counter cannot recover. |
| Move one occurrence | Update visible date/time on the same pending occurrence, clear snooze and advance generation. Calendar moves the occurrence. Preserve the template, nominal slot, checklist and past completed rows. An active session remains attached at its current deadline. | Cancel prior stage/snooze alarms and notices. Schedule enabled future stages using the new commitment if no session holds the occurrence. Provide occurrence-rescheduled context and persist one accepted move fact with prior/new commitment if needed by insights. |
| Edit recurring schedule | Update template rule/base and reconcile the current pending occurrence to the first slot under the edited schedule, using the agreed effective date and the existing engine first-date behavior. Set the new nominal slot, clear snooze and preserve identity, checklist and completed history. Calendar shows the revised pending commitment. For an ineligible or removed occurrence use cancellation. | Retire obsolete stages/snooze and notices. Schedule valid new stages while respecting an active session. Personality can react to the series edit. An incidental pending-row reposition is not counted as an individual occurrence move. |

- A daily task snoozed two hours or until tomorrow retains its original nominal day. On completion the immediate successor still derives from that original day. Repeated snoozes replace one alarm, each accepted distinct request increments the count once, and retries with stale action tokens do neither.
- Moving a weekly occurrence from Monday to Thursday preserves its Monday nominal slot. A January 31 monthly anchor still produces a clamped February slot followed by March 31 even when the February occurrence is moved. An overdue occurrence moved to the future keeps its ID and checklist.
- Moving or snoozing an occurrence beyond its next nominal slot delays generation until completion. At that point create only the immediate nominal successor, even if already overdue. Existing scheduling ignores past stages and the pending occurrence is visible in the app. Any skipping, forward search from completion time or catch-up policy requires separate approval.
- Explicit series edit while snoozed cancels the snooze and rebases under the edited rule. Under the proposed same-ID session policy it does not change the active check deadline. Completion while a snooze is pending invalidates that snooze atomically and reconciliation removes its alarm and notification.
- Schema-15 snooze overwrote the visible timestamp. The original nominal slot is not reliably recoverable from a saved deadline or count. Preserve the existing effective time and completion history on upgrade. For unresolved rows propose a documented compatibility path using the existing stored date as the legacy completion cutoff until that row is completed or the series is edited, with no inferred backfill. Confirm the fallback and calendar treatment before migration.

### Alarm identity and recovery

Use `ReminderScheduler` as the sole AlarmManager owner. Propose explicit private receiver component, action per purpose and a versioned Intent data URI carrying owner kind and full UUID. Occurrence purposes are 7-day, 24-hour, due and snooze. The session UUID owns the completion check. One stable alarm identity per owner and purpose supports deterministic replace/cancel with immutable PendingIntents. Use a constant request code for the versioned namespace where action and data already provide full identity. Keep full-screen and content intents distinct. Use stable notification tags keyed by owner/purpose, separate from alarm identities. Action PendingIntents should bind action plus occurrence/session, source and expected generation in identity, so updating one action cannot retarget an old notification. Validate generation, type, eligibility and effective due time on delivery and before transactional mutations. If using one stable alarm PendingIntent with updated extras, treat it only as a wake-up to re-read current Room state. An obsolete or early wake-up cannot authorize an operation.

Keep legacy builders and cancellation for the three original stages and hashed notification identifiers during migration. On upgrade replace old occurrence alarms using the known IDs and cancel template alarms where an authoritative occurrence exists. Restore genuine legacy template-only rows once until converted. Match the existing bare component/request code for legacy cancellation. Legacy broadcasts arriving after cutover trigger guarded reconciliation or a no-op; old action buttons must fail closed if their exact target and eligibility cannot be verified. A collision in the historical key can make legacy targeting ambiguous. Rebuild all desired versioned alarms after the compatibility pass and rely on guarded delivery for unmappable leftovers. Reserve new purpose names for future work-period alerts without adding them now.

Propose a small device-local reconciliation queue keyed by owner ID/type, independent of cascading deletes. Persist dirty keys in the same Room transaction as each mutation, with a revision to avoid clearing a newer request. Retain deleted IDs until cancellation succeeds. Serialize reconciliation in one process, derive desired alarms and notices from live state, set/replace desired keys, cancel undesired keys, then acknowledge that revision. If status changes mid-apply, process the new revision and make deliveries revalidate Room. Repeated operations converge. A transient failure keeps the key dirty for startup or a bounded unique WorkManager retry. WorkManager is suitable for retries only; time-sensitive checks remain AlarmManager work. Persist a narrow handled marker for a logical alert generation when repeat delivery would otherwise resurface a dismissed alert. For a crash between logical handling and posting, reconcile the still-current actionable state using its stable notification identity. A best-effort scheduler without durable dirty keys is simpler but can forget cancellation targets after deletion and leave a persisted mutation unscheduled until a full sweep.

| Trigger | Required recovery |
| --- | --- |
| Boot or package replacement | Restore from pending commitments and current sessions, drain dirty/deleted keys, run compatibility cancellation on upgrade, skip elapsed ordinary stages, and surface overdue session/snooze state once under its current generation. |
| Exact alarm access | Recheck on permission grant and foreground/resume. Revocation may invalidate exact alarms before the app can run. Reconcile when execution resumes, and use inexact allow-while-idle fallback when exact access is unavailable. Catch permission races and retain failed keys for retry. |
| Notification permission or channel change | Keep Room and time checks authoritative. Suppress blocked posting, retain a current in-app prompt, and reconcile relevant current, undismissed state when restored. Never replay completed, canceled or obsolete alerts. |
| Process restart, time or zone change | Drain dirty work, recover due sessions and recompute future floating local commitment alarms. Keep absolute snooze/session epochs. No foreground service or assumption of exact Android delivery. |
| Complete/delete, move/snooze or extend | Write state plus affected keys atomically, including old session and successor when relevant. Cancel obsolete intents and active notices. For extension replace the prior check generation. Re-read committed generation at delivery, so an interrupted cancel cannot complete, re-snooze or revive a task. |
| Duplicate/late delivery | Validate exact identity and state. A repeated valid edge is idempotent; stale payloads are dropped. A late current session or snooze may surface once while actionable. Preserve the existing policy of skipping elapsed advance stages in restore. |

### Essential durable history

- Room already has completion time/status, per-occurrence snooze count, Plan completion and checklist state. Use retained session start/end timestamps and outcome for started/ended facts. Preserve the existing completion row as the completion fact. Avoid separate events when a stable row can answer the metric.
- Propose additional records only for per-action facts that would otherwise be overwritten, such as extension decisions and past/new commitment moves. Store per-action snooze times only if weekly frequency or timing is approved and cannot be reconstructed from per-occurrence counters. Persist an opaque stable event ID or a unique owner/operation/generation key, exact occurrence and optional session owner, event type and epoch of the accepted local transaction, plus minimal metric payload. Keep user text and rich documents out of event payloads. Timestamp semantics describe the user transition, not delivery time. Write the event in the same transaction and emit transient Personality reactions only from successful user-visible transitions.
- FND-D08 retains essential initial local activity history without automatic time-based deletion. A deleted occurrence leaves only opaque identity and minimal session metadata. Future deletion controls require their own design. Back up eligible durable records and deduplicate by stable identity on future sync or restore. Exclude device-local alarm queue state and transient reactions.

### Schema-15 fixture and migration plan

The declared production version is 15 with export disabled and no tracked Room schema JSON. Registered migrations cover 6→15; this is a code path, not confirmation of every installed starting version. Historical acceptance includes a populated 14→15 upgrade. The checked-in `PopulatedRoomMigration14To15Test` creates a synthetic v14 database, opens it with actual Room v15 and verifies preserved relationships and Plan transitions. `PlanMigrationTest` exercises SQL for 12→13 and 14→15. FND-02 did not rerun tests or open a real user database.

1. Produce a synthetic schema-15 fixture using Room at tag `v2.2.0` in an isolated test environment. Use fixed UUIDs, epochs, clock/zone and data via DAO inserts. Verify schema metadata, indices, foreign-key actions and `user_version`. Reuse the existing instrumented fixture setup pattern; version a synthetic schema recreation or export only when authorized with the implementation.
2. Seed ordinary active and inactive definitions, recurring daily/weekly/end-of-month anchors, pending future and overdue occurrences, completed history including a detached completion, a snoozed legacy occurrence, mixed checklist state, active and completed Plans, ordered Plan steps and raw rich-text note sections. Include Plan links and null relations. Capture a deterministic expected row/link set, effective snooze and schedule inputs.
3. Open the fixture using the upgraded Room database with registered migrations, verify Room schema and FK integrity, then compare all preserved values and IDs and test the approved legacy-snooze fallback. Assert new fields start in a valid state without fabricated sessions/events, perform new DAO operations and check the next recurrence and desired alarm state. Compare new clean install schema to migrated schema. Keep the 14→15 fixture and chain it through the future migration with product-approved upgrade predecessors. Confirm the installed version floor with owner/release evidence separately. Do not copy user databases or use destructive fallback.

### Targeted Phase 1 verification

| Risk | Future layer and observable result |
| --- | --- |
| Simultaneous same/different starts and duplicate commands | Room DAO instrumentation with competing transactions. One occupied slot and one accepted start. |
| Expiry, late delivery, extend and complete/delete races | JVM transition/time tests, DAO concurrency tests and Android receiver integration. One due transition, obsolete actions ignored, no implicit completion or second successor. |
| Recurrence slot isolation, overdue moves, repeated snooze | JVM recurrence examples plus Room DAO instrumentation. Stable nominal anchor, exactly one successor, replaceable snooze, correct Calendar commitment and preserved checklist. |
| Colliding legacy hash, versioned PendingIntents and stale action IDs | Android integration. Distinct owner/purpose PendingIntents remain independent, compatibility cancellation is bounded, and stale delivery cannot mutate current work. |
| Reboot/package replacement, process death and scheduling failure | Android integration with injected scheduler failure and Pixel_4 API 35 recovery exercises. Durable due/session state, cancellation tombstone survives restart, retry converges without duplicate notices. |
| Exact alarms, notification permissions, clock/zone/DST | JVM timing and Pixel_4 API 35 permission/clock exercises. Validate fallback, restoration, floating local task time and persisted absolute session time. Physical-device coverage only if separately authorized. |
| Checklist and widget projection | DAO and Android/Glance integration. Checklist survives session/snooze/move; widget refresh follows committed state and retains existing refresh fallback. |
| Populated upgrade and clean install | Room migration instrumentation. Fixture data and relationships preserved, schema validated, clean install equivalent and approved predecessor chain covered. |

## B-01 · Activity Mode persistence

Room 16 adds `activity_sessions` with a unique nullable active-slot index. WORKING and CHECK_DUE share slot 1. ENDED frees the slot while preserving a minimal history row. DAO transactions validate the exact pending occurrence, keep duplicate starts idempotent, return a typed conflict for another occurrence and require the current ID and revision to replace it atomically. A failed insertion rolls back replacement. Terminal history keeps the occurrence's opaque ID and timing/outcome metadata after deletion, with no task text or checklist copy. The occurrence ID is intentionally not a cascading foreign key. DAO completion, deactivation and deletion end owned sessions within their existing Room transaction boundaries.

A timed session persists its duration, wall deadline and an optional elapsed-realtime deadline scoped by boot count. Callers supply a time sample. An untimed session stores null timer fields. Continue clears the timer, Extend sets a new future deadline from the supplied sample, and stale revisions cannot mutate newer session state. Check-due, stop, defer and replacement leave the occurrence pending. B-01 records deferral as a terminal session outcome only. Scheduling any follow-up snooze belongs to the later lifecycle integration. Session rows supply the start and end history; B-01 needs no event table.

Additive migration 15→16 creates only the session table and indexes, leaving existing rows and snooze/recurrence fields intact, and starts with no session rows. [Room's exported schema](../app/schemas/com.brixavier.tskr.data.ReminderDatabase/16.json) describes the fresh-install schema. Verification passed with 557 JVM tests (including five timing tests), nine Room instrumentation tests on Pixel_4 API 35, debug app and instrumentation compilation, and debug lint (0 errors, 34 warnings, 3 hints). The instrumentation suite verified populated 15→16, 14→15→16 and fresh database creation, preserved records and empty initial session history, concurrent starts, replacement rollback and atomic termination. The registered 6→16 chain remains available; the installed upgrade floor and exact source-to-Play-upload provenance are still unverified.

OBS-B01-01 is closed for debug lint. See the B-02 comparison below. OBS-B01-02: Completion-check delivery follows canonical alarm infrastructure. Approved sequence: B-02 domain integration, G-01 recurrence anchors, G-02 alarm identity and reconciliation, B-03 check delivery, B-04 Activity Mode UI, G-03 snooze/rescheduling UI, P1-01 integrated acceptance.

## B-02 · Activity lifecycle integration

The owner accepted B-01 with observations. The published checkpoint on v3-development is 60dd7cc2319a96aa60049f1b6399c30e0f1ac8dc.

The owner accepted B-02 as PASS WITH OBSERVATIONS. ActivityLifecycle delegates start, replacement, continue, extend, stop and check-due operations to the Room 16 transactions. Its injected clock supplies wall time and boot-scoped elapsed time. ReminderState observes the persisted active session. Exact-session completion checks the ID and revision in the occurrence completion transaction and uses the existing post-completion effects. A conflicting deactivation edit is rejected before writing. An edit that retains the owning occurrence preserves its session and timer.

Existing occurrence completion and deletion use the DAO ownership guards. Mission Mode, notification actions and checklist completion retain their existing occurrence paths. Widgets retain their existing refresh path. G-01 is next for recurrence anchor isolation. G-02 establishes canonical alarm identity before B-03 adds check delivery. B-04 owns visible session controls. The installed upgrade floor and precise Play-upload source provenance remain open.

B-02 verification passed debug app and instrumentation assembly, 558 JVM tests including the focused lifecycle test (zero failures, errors or skips), and all nine selected Room tests on Pixel_4 API 35. The first combined run lost a temporary JVM results file during overlapping Gradle runs. The isolated full-suite rerun passed.

OBS-B01-01 — RESOLVED: NO NEW DEBUG LINT REGRESSIONS. A fresh offline lintDebug comparison against the archived v2.2.0 tag matched all 37 diagnostics by severity, issue ID, message and relative source file (0 errors, 34 warnings, 3 hints). No Activity Mode lint correction was required. The earlier release report of zero warnings remains unreproduced.

## G-01 · Recurrence anchor isolation

The accepted B-02 checkpoint `beb8dca8f6f4f3c5e04bbef255defc3994bd97c5` was pushed and verified on GitHub's `v3-development`.

Room 17 separates the recurring slot's nominal local date from the effective occurrence date and time and from the notification snooze deadline in epoch milliseconds. Calendar, overdue and widget projections continue reading the effective schedule. Snoozing replaces the deadline on the same pending occurrence. Moving an occurrence updates the effective schedule and clears its snooze. Both preserve checklist progress and Activity Mode ownership, timer and revision. Editing the series date, time or rule uses the existing rebase policy and keeps the pending occurrence ID. Content-only edits preserve its schedule. Completion clears the snooze and advances from the nominal slot under the existing single-successor policy, even when the current occurrence moved past that slot.

Migration 16→17 adds two nullable columns. An unsnoozed recurring row with no stored snooze evidence uses its existing date as the recovered nominal slot. G01-OBS-04. A row carrying a legacy snooze count or deadline keeps its effective date and receives a separate compatibility cutoff. Completion uses that cutoff without inferring an original slot. A future explicit series schedule edit replaces the fallback with a new nominal slot. The migration leaves existing identifiers, deadlines, history and sessions in place.

Delivery reuses the existing due-stage alarm identity for snooze. The receiver checks the persisted deadline and consumes a matching snooze before posting. Boot and package replacement use persisted occurrence timing. G01-OBS-03. A legacy template-only Mission Mode alert uses an AlarmManager deadline without a persisted snooze row if it has no pending occurrence, and its snooze cannot be recovered across reboot. Legacy hashed identities and post-transaction scheduling races remain G-02 work. The installed upgrade floor and precise Play-upload source provenance remain open. G-02 remains the next bounded work item after owner review.

The owner accepted G-01 as PASS WITH OBSERVATIONS. Both debug APKs built, 558 JVM tests passed with zero skips, and 14 Room tests passed on the verified Pixel_4 API 35 emulator. Room tests covered fresh schema creation and populated paths from 14, 15 and 16, including timed and untimed active sessions. Debug lint matched all 37 accepted B-02 diagnostics by severity, issue ID, message and source file (0 errors, 34 warnings, 3 hints). Final Git diff and whitespace checks passed. Calendar projection was covered by the JVM regression suite and source inspection. G01-OBS-01 tracks live alarm delivery. G01-OBS-02 tracks reboot and package-replacement recovery. Both remain pending on-device verification. The optional snooze presentation belongs to G-03.

## G-02 · Canonical alarm identity and durable reconciliation

The accepted G-01 checkpoint `39b291297a4e378217dce0ba6c6a14ef8bfa2c23` was pushed and verified on GitHub's `v3-development`.

Schema 18 adds an indexed alarm ledger. SQLite triggers rotate an opaque generation and record dirty owners and cancellation work in the same transactions as the scheduling mutations. The desired deadlines are derived from the committed occurrence or eligible template and its local schedule. AlarmManager receives immutable intents identified by the explicit receiver, action, and URI containing owner kind, exact ID and purpose. Generation and timestamp validate deliveries independently of logical identity. Notification actions carry generation in their URI and validate it in the same Room transaction as completion or snooze.

Reconciliation serializes platform effects, drains dirty owners in bounded batches, acknowledges only matching state, and uses one-shot WorkManager retry. Startup, boot, package replacement, time changes and exact access recovery can reapply desired state. Delivery claims precede publication. An interrupted publication can retry using the same notification tag. Android notification and full-screen effects are external to Room, so that recovery is idempotent replacement with a possible replay. A delivered snooze is suppressed by its durable claim while its stored deadline still bounds which ordinary stages may resume.

Matching old private receiver alarm tokens can be retired before reapplying canonical state. Legacy deliveries and actions without a canonical generation are ignored. New template-only snoozes use the template ledger row and survive recovery. Historical template-only snooze deadlines cannot be recovered if they were never written. G01-OBS-04 retains the schema-17 compatibility cutoff without reconstructing missing anchors. The installed upgrade floor, exact Play-upload source and historical lint discrepancy remain open observations.

G01-OBS-01 and G01-OBS-02 are resolved for the tested live delivery, reboot and package replacement scenarios on Pixel_4 API 35. An actual G-01→G-02 APK replacement preserved the schema-17 synthetic pending task. The replacement worker ran just after that task's due time. A second in-place install with a future pending task rebuilt its alarm without opening Tsk.R. Revocation plus foreground recovery produced an inexact alarm, and granting access restored exact scheduling. The future alarm survived ordinary process termination, was reconstructed after a kernel reboot with a different boot ID, and posted a visible notification at its deadline. The exact boot and package results apply to credential-encrypted storage after user unlock. Android may delay recovery until the app can run after a force-stop. Ordinary stages already past at first recovery are skipped under the prior scheduling policy.

The owner accepted G-02 as PASS WITH OBSERVATIONS. Both debug APKs built, all 558 JVM tests passed with zero skips, and all 21 selected instrumented tests passed from a clean install on Pixel_4 API 35. The exported schema adds only the alarm ledger. Populated upgrade tests passed from 14, 15, 16 and 17. Live tests observed standard, important, seven-day, 24-hour and snooze notifications. Replacement snooze, reschedule, completion and deletion suppressed the old delivery, and tests covered stale actions, legacy broadcasts, duplicate claims and collision-safe cancellation. Debug lint reported 0 errors, 33 warnings and 3 hints. The only difference from G-01 was removal of the existing Android resource import warning in the edited receiver. Git diff and whitespace checks passed.

G01-OBS-03 is resolved for newly recorded template-only snoozes by the durable template ledger and reapplication test. Historical deadlines that were never persisted remain irrecoverable. A generic AlarmManager failure and bounded retry exhaustion remain open for targeted Phase 1 verification. The next bounded item is B-03 completion-check delivery through the canonical scheduler, pending owner authorization.

## B-03 · Activity Mode completion-check delivery

The accepted G-02 checkpoint `f18714b26ed484de098e4a7db6a90b6146987235` was pushed and verified on GitHub's `v3-development`.

Room 19 installs session triggers and initializes the existing alarm ledger for active timed and CHECK_DUE sessions. The migration adds no columns and changes no task, occurrence, Plan or session records. Activity checks use a dedicated purpose keyed by session ID. Room records the session change and alarm generation together. The scheduler validates exact occurrence ownership, uses elapsed-realtime wakeups within the same boot, and rebases future deadlines from the persisted wall deadline after reboot. It transitions elapsed checks to CHECK_DUE during recovery and leaves the task pending. Wall time across power loss remains the best available reference.

A CHECK_DUE transition creates the durable publication claim. Recovery can retry a failed or interrupted notification using the same tag. A delivered or dismissed notification keeps its acknowledgement while the session remains CHECK_DUE. Permission denial preserves the session and leaves publication unacknowledged for recovery when notifications become available. Direct actions are Complete, Continue and Stop. Opening the notification lets the user select an explicit extension in minutes. Actions validate session ID, occurrence ID, revision and alarm generation in the same Room transaction as the operation. Ordinary reminder scheduling keeps its existing wall-clock and elapsed-stage policy.

The installed upgrade floor, exact Play-upload source, historical unpersisted snoozes and historical lint discrepancy remain open observations. Generic AlarmManager failure and retry exhaustion remain Phase 1 verification items.

Live Pixel_4 API 35 verification recovered an overdue schema-18 timer through an in-place G-02→B-03 install. The app process was absent when the deadline passed. The same session and occurrence IDs appeared in schema 19 as CHECK_DUE and PENDING, and Android posted the check-in. Selecting five minutes in the actual notification surface returned the session to WORKING and scheduled an elapsed wakeup. Exact-access revocation and foreground recovery produced an inexact elapsed wakeup. Regrant restored exact scheduling. A future elapsed alarm survived process termination and in-place replacement. A kernel reboot before its deadline rebased the same session to the new boot count and recovered the future alarm without opening Tsk.R. A second reboot crossed a timer deadline and recovered CHECK_DUE without completing the task. With notifications denied, the ledger retained the claim without acknowledging publication. Regrant and app resume posted the check-in and acknowledged it.

A separate in-place reinstall crossed the deadline during the install while the app process was absent. Android posted the check-in after replacement, and Room preserved the pending task. Android's Clear all dismissed a live check-in. Process recreation reconciled the ledger without reposting it, and the task remained PENDING with the same CHECK_DUE session.

Both debug APKs built. All 558 JVM and 25 selected Pixel_4 API 35 instrumentation tests passed with zero skips. Room checks covered fresh creation and populated upgrades from 14, 15, 16, 17 and 18. The suite exercised same-boot clock changes, premature and duplicate expiry, real Continue, Stop and Complete actions, stale action rejection and ordinary alarm coexistence. Debug lint reported 0 errors, 33 warnings and 3 hints, with all diagnostics matching G-02. An individual swipe did not dismiss the notification in this emulator run, and a transient notification service failure was not injected. The owner accepted B-03 as PASS WITH OBSERVATIONS and authorized B-04 Activity Mode UI.

## B-04 · Activity Mode UI

B-03 was accepted as PASS WITH OBSERVATIONS and checkpointed at `9c11fe1e45d72aae3a4b59470c01557ad6fa2b03` on GitHub's `v3-development`.

Pending task details offer Start Task. Home shows the active task with its current timer or check-in status and a way to manage it. Home and Calendar open the exact occurrence when one is available. Due notifications and Mission Mode open the same duration picker after checking the alert generation. Starting offers five presets, custom minutes, or an untimed session. A busy response names the active task when available and requires explicit confirmation to switch. The management dialog provides Complete, Continue, Extend and Stop. It uses the existing session revision and occurrence ownership checks. The displayed countdown reads persisted session timing while the screen is active. Room remains authoritative for transitions and recovery.

Both debug APKs built. All 558 JVM tests and four selected Pixel_4 API 35 tests passed. The Room-backed Compose test verified untimed start, explicit switching to a timed session, check-in, Continue and Stop. The live smoke test verified Home management and starting from task details. Three existing Activity check delivery tests passed. Debug lint matched B-03 at 0 errors, 33 warnings and 3 hints. Follow-up Pixel_4 API 35 verification exercised Calendar, standard notification and Mission Mode Start end to end. Calendar started the exact pending recurring occurrence without a timer and preserved the completed occurrence. The standard notification started its exact occurrence for five minutes. Mission Mode was reached from a real important reminder and started its exact occurrence for ten minutes. Its Start Task control required scrolling on the test viewport. All three tasks were still pending after Start, and switching tasks required confirmation. The owner accepted B-04 as PASS WITH OBSERVATIONS and authorized G-03 flexible snooze and rescheduling UI.

## G-03 · Flexible snooze and occurrence rescheduling

The accepted B-04 checkpoint `b8171861e916bd2f82213619c63c98ef2351999f` was pushed and verified on GitHub's `v3-development`.

Task details expose separate Snooze and Reschedule controls. Occurrence alerts and Mission Mode open the same options. Snooze offers 5, 15 and 30 minutes, an hour, later today, tomorrow, custom minutes, and custom local date and time. Reschedule asks for a future local date and time for the exact occurrence. Missing local times across daylight-saving transitions are rejected, and ambiguous times use the same earlier offset as ordinary alarms. A reminder opened from an alert validates the alarm generation again inside the transaction before changing its schedule.

Snooze changes the alert deadline while keeping the Calendar commitment. Reschedule moves the commitment and clears its old snooze. Both reuse the existing persistence and reconciliation paths, leaving the series anchor, checklist and any active Activity Mode session in place. Legacy template-only alerts retain their existing five-minute action. No schema migration is needed. The owner accepted G-03 as PASS WITH OBSERVATIONS and authorized P1-01 integrated Phase 1 acceptance.

Both debug APKs built. All 560 JVM tests and three selected Pixel_4 API 35 tests passed. The focused tests cover custom timing, daylight-saving gaps and overlaps, distinct UI actions, stale alarm generations, and an Activity Mode UI regression. Debug lint matched B-04 at 0 errors, 33 warnings and 3 hints. On Pixel_4, a 15-minute snooze kept the recurring occurrence's noon commitment. Rescheduling it moved the commitment to 4 p.m., cleared the snooze and kept the noon series anchor. A real standard notification snoozed for 30 minutes. A real important reminder opened Mission Mode, whose options moved the intended occurrence. Its options required scrolling.

## P1-01 · Integrated Phase 1 acceptance

**PASS WITH OBSERVATIONS.** Verification completed 2026-12-10 on the owner-accepted G-03 checkpoint `4f9f9ddb9647c79db9865989d2aad00d7a7661c0`. The checkpoint was verified on GitHub's `v3-development`. The owner accepted P1-01 as PASS WITH OBSERVATIONS and authorized C-01 Work Periods foundation.

| Area | Acceptance evidence |
| --- | --- |
| Activity Mode lifecycle | Pixel_4 API 35 instrumentation covered concurrent starts, exact occurrence ownership, explicit switch, late and duplicate expiry, Continue, Extend, Stop, Complete, deletion, deactivation and stale action rejection. The elapsed alarm posted a real check-in with scoped notification actions. Prior B-04 live runs covered Calendar, standard notifications and Mission Mode as entry points. |
| Occurrence scheduling | The integrated Room test showed that snooze and reschedule preserve the active session, checklist and nominal recurrence slot. Completing a moved recurring occurrence still creates the successor from the nominal slot. The suite also covered repeated snooze, alternate snooze/move controls, all three reminder stages, legacy hash collisions and suppression of stale alarms after schedule changes. Prior G-03 live runs exercised notification and Mission Mode schedule controls. |
| Reconciliation and failure recovery | Robolectric injected AlarmManager scheduling and cancellation failures. The production worker returned retry on attempts 0 and 4, and failure on attempt 5, with dirty work retained. A fresh attempt after recovery converged without duplicate schedules and cleared the cancellation tombstone. A transient notification post failure left the task pending and its CHECK_DUE claim unacknowledged. Recovery posted and acknowledged one check-in, and repeat reconciliation did not repost. Real reboot, package replacement, process-death and permission recovery evidence comes from the earlier G-02 and B-03 Pixel_4 runs. |
| Time and presentation | JVM coverage exercised daylight-saving gaps and overlaps, floating reminder times, Activity Mode time calculations, and widget projection. Pixel_4 tested check-in rebasing and same-boot wall-clock changes with an injected clock. Launcher-host widget refresh and a live final-checkpoint system time-zone change were not exercised. |
| Data compatibility | Pixel_4 passed clean schema-19 creation and populated migrations from schemas 14 through 18. The installed upgrade floor and exact V2.2 Play upload provenance remain open. Historical template snoozes that were never persisted cannot be reconstructed. |

Both debug APKs built. All 562 JVM tests and 28 selected Pixel_4 API 35 instrumentation tests passed on the final runs with zero skips. One earlier JVM run failed on an existing Plan snackbar Undo assertion, which passed on the full rerun. The fault tests use in-memory Room fixtures after an intermittent Robolectric SQLite connection error with the file-backed fixture. Debug lint reported 0 errors, 33 warnings and 3 hints and matched the existing diagnostic baseline. The discrepancy with historical release lint remains open. The two debug test packages were removed from the emulator after the run.

The gate covers the Phase 1 task lifecycle and local alarm behavior. The owner authorized C-01 as the first bounded Phase 2 work item.

## C-01 · Work Periods foundation

The owner accepted P1-01 as PASS WITH OBSERVATIONS. Its checkpoint `436ab6daf24ffba98e4b2e7af2a6275b19bd1c77` was pushed and verified on GitHub's `v3-development`.

C-01 adds a local Work Period value model. Date-only periods include both calendar dates and support a single day. Timed periods require the end to be strictly after the start and use an exclusive end. A period ending at midnight covers the preceding day through midnight. A timed boundary that falls in a daylight-saving gap is invalid in the supplied zone. Both offsets in a repeated local hour remain available to a future scheduling policy. The owner accepted C-01 as PASS WITH OBSERVATIONS and authorized C-02 Work Period persistence.

The task occurrence remains the authority for completion. A planning window is independent of Activity Mode timing. C-01 scoped its implementation to the value model. It identified that SQLite REPLACE could delete a related period through a cascading foreign key. C-02 implements occurrence ownership and verifies the populated schema-19 upgrade below.

The focused debug Gradle check compiled the app and passed nine JVM tests with zero skips. Seven covered Work Period boundaries, invalid ranges and DST cases. Two exercised the existing point-in-time scheduling helpers.

## C-02 · Work Period persistence

The accepted C-01 checkpoint `1658e701514088778eedb0a7420571fb2e7d79be` was pushed and verified on GitHub's `v3-development`.

Room 19→20 adds an empty `work_periods` table. C-02 stores one period per exact occurrence, with a kind and two ISO local boundaries. The occurrence owns task completion, Plan association and identity. A foreign key rejects an unknown occurrence and removes its period on deletion. An existing occurrence ID is updated in place on an upsert so its period survives. Existing tasks carry no period after migration.

Both debug APKs built. All 569 JVM tests and 25 selected Pixel_4 API 35 checks passed. The exported schema comparison found only the new table. The emulator verified clean schema-20 creation, populated upgrades from schemas 14 through 19, and preservation of existing task, Plan, recurrence, Activity Mode and alarm records. The schema-19 fixture retained its alarm generations and acknowledged check-in. Both range forms survived reopening the database. Tests also verified period replacement, removal, orphan rejection, occurrence upsert, completion retention and cascading deletion.

The owner accepted C-02 as PASS WITH OBSERVATIONS and authorized C-03 domain and lifecycle integration.

### Owner-approved Work Period decisions

- C-D01 · Only non-recurring tasks are eligible initially.
- C-D02 · Preserve local dates and times across time-zone changes.
- C-D03 · A date-only reminder requires an explicit user-selected time. Configuration and delivery follow in C-04 and C-05.
- C-D04 · Reject missing local times in daylight-saving gaps and explain which boundary failed.
- C-D05 · Resolve a repeated hour using the earlier offset and expose the selection.
- C-D06 · An incomplete occurrence becomes overdue at expiry and requires explicit completion.
- C-D07 · Permit early completion and invalidate remaining period alerts when implemented.
- C-D08 · Allow independent timed and untimed Activity Mode sessions.

## C-03 · Work Period domain and lifecycle integration

The owner accepted C-02 as PASS WITH OBSERVATIONS. The remote `v3-development` branch was verified at `77930034335bbb464c1dea581e2f95415ab9f89c` before C-03 work began.

`ReminderBloc.workPeriods` exposes attach, update, remove and exact-occurrence lookup. A joined Room Flow projects eligibility, local range, lifecycle, zone, resolved offsets and validation into `ReminderState.workPeriods` by occurrence ID. An absent period is eligible for attachment only on an active, pending, non-recurring task. Room checks ownership, eligibility and the expected prior range in one transaction. Competing updates and stale removals return a conflict. A missing owner, ineligible owner, invalid range, missing local boundary or failed write has an explicit result. The template edit transaction rejects conversion to recurrence while a period exists. Template upserts preserve the occurrence link. Existing recurrence anchors and legacy cutoffs count as recurrence evidence.

Date-only ranges cover the entire final local date. A timed range includes its start and excludes its end. The earlier offset resolves a repeated hour. If a zone change puts an endpoint in a gap, the original local values stay stored and the projection identifies the unresolved endpoint. Incomplete tasks progress from UPCOMING to IN_PERIOD to OVERDUE. The projection refreshes on Room changes, clock and zone broadcasts, screen wake and the next boundary. Completion takes precedence and retains the original range. Reopening derives status again. Expiry leaves Activity Mode running. Period changes preserve WORKING and CHECK_DUE sessions, while explicit completion or deletion releases ownership.

Room stays at schema 20. The database holds the period with its occurrence. Android backup is enabled and no separate app backup or import path was found. Database reopen and populated upgrades were tested. Platform backup and restore on a new device remain unverified. Earlier Phase 1 observations remain open, including launcher widget refresh, live system zone change, the installed upgrade floor and Play upload provenance.

Verification on 2026-12-11 passed 11 focused Work Period JVM tests, 573 tests in the full JVM suite and 28 selected Room and alarm checks on a disposable Pixel_4 API 35 emulator, with zero failures or skips. The focused tests are included in the full suite. Both debug APKs built. The Room checks included competing edits, injected write failure, recurrence rollback, zone changes via an injected clock, early completion and reopening, timed and untimed sessions, and deletion. Debug lint reported 0 errors, 33 warnings and 3 hints. The diagnostic comparison matched the measured C-02 checkpoint.

The owner accepted C-03 as PASS WITH OBSERVATIONS and authorized C-04.

### Owner-approved Work Period alarm decisions

- C-D09 · Each task has one primary scheduling mode. Activity Mode remains independent.
- C-D10 · Conversion is explicit and preserves task data and valid sessions. Returning to point-in-time requires a new valid schedule.
- C-D11 · Start and one check-in are optional. The end reminder defaults to enabled for new configurations. All reminders may be disabled.
- C-D12 · Timed start and end use period boundaries. Date-only reminders require selected local times and preserve the inclusive final day.
- C-D13 · Recover missed start during the period and missed end while incomplete. Skip obsolete intermediate check-ins.
- C-D14 · Snooze changes only the selected reminder deadline.
- C-D15 · Zone changes preserve local commitments and acknowledgement history, invalidate obsolete generations, and suspend invalid local times.

## C-04 · Work Period alarms and time-zone reconciliation

The C-03 checkpoint `e5ce64ff31f08a5255651b1fda6822beb85d812b` was pushed and verified on the remote `v3-development` branch. C-D09 through C-D15 were approved with that checkpoint.

Work Period ownership determines the primary scheduling mode. Explicit conversions compare the submitted schedule with current Room state and preserve the occurrence, related task data and Activity Mode session. Returning to point-in-time requires a new valid local schedule and updates the task's legacy scheduling fields. A Work Period suppresses ordinary alarm stages and point-only Calendar and widget entries. The task detail shows the period range. The C-03 attach and remove calls cannot bypass explicit conversion.

Room schema 21 adds `work_period_reminders` with a key per occurrence and purpose. Schema-20 ranges migrate without reminder configuration. Each configured purpose keeps its original local time and most recent resolved delivery instant. Timed periods use the start and end boundaries. Date-only periods require selected times. One intermediate check-in is optional and must fit the resulting configuration. New configurations default to enabling an end reminder and can disable all reminders.

The existing reconciliation worker schedules, cancels, claims and acknowledges the three period purposes. Obsolete intermediate reminders are skipped during reconstruction. A missed start can deliver while the period is ongoing. A missed end remains eligible while the task is incomplete. Snooze replaces the delivery of one purpose with an absolute deadline and can outlive the period. Edits, conversion, completion and deletion invalidate stale actions. Notification completion and Start Task use the canonical occurrence and Activity Mode transactions. The notification starts an untimed session.

A zone change re-resolves local times and invalidates obsolete alarm generations. It preserves acknowledgement history, local range and reminder values, and elapsed Activity Mode timing. A gap suspends the affected schedule and exposes validation data. A repeated hour uses the earlier valid offset.

Both debug APKs built. The final focused JVM suite passed 14 tests and the full JVM suite passed 576, with zero failures or skips. The final emulator APKs passed 32 selected checks, including clean schema-21 creation and populated migrations from schemas 14 through 20. The exported schema comparison found only the new table. Debug lint reported 0 errors, 33 warnings and 3 hints. Diagnostic IDs, severities, messages and files matched the accepted C-03 report. A disposable Pixel_4 API 35 emulator moved from Reykjavik to Paris and posted the end notification at the recalculated instant. The stored local range and reminder time were preserved, the epoch shifted by one hour, and the Activity Mode session ID and elapsed deadline were preserved. Returning to Reykjavik rotated the generation and retained the acknowledgement without a new pending alarm. The emulator also posted a scheduled end reminder after in-place APK replacement with its stored configuration and deadline intact. A verified reboot crossed one end deadline and recovered its missed notification. The second end reminder was reconstructed as an RTC wakeup at its original future epoch and later posted. Both were acknowledged after boot.

The owner accepted C-04 as PASS WITH OBSERVATIONS. System time-zone change, delivery recalculation, Activity Mode timer preservation and acknowledgement replay prevention are resolved for the tested scenarios. Device-to-device restore carries forward to recovery verification and launcher-host widget refresh to P2-01. The installed upgrade floor and exact V2.2 Play-upload provenance remain open. The historical lint discrepancy is informational.

## C-05 · Work Period creation and editing

The C-04 checkpoint `91935c04709374c4dbbdcfa8476e2478477ed762` was pushed and verified on `v3-development`. Its owner-approved observation dispositions are recorded under C-04.

The existing task bottom sheet defaults to Single date for new tasks and adds date-only and timed Work Periods. The editor keeps boundary times separate from reminder times, restores draft selections, and hydrates the actual saved reminder configuration. Date-only end reminders require an explicit time. Draft validation uses the canonical range and reminder rules, identifies local times in DST gaps and displays the earlier offset for repeated hours. An existing task requires explicit confirmation to switch modes. Returning to Single date requires a newly selected valid schedule.

Room remains at schema 21. Creation and configuration commit atomically, and saves compare the exact occurrence, task content and schedule to the loaded revision. A repeated submission or stale edit cannot replace newer state. An unchanged period save preserves its reminder acknowledgement. The shared Task Details screen displays range, duration or inclusive day count, lifecycle, reminders and applicable delivery limitations. Home and Task Library use the period range in existing task summaries. The notification Snooze action opens the existing flexible chooser for its exact purpose and generation.

The production editor on Pixel_4 API 35 created a single-day date-only task with an explicit end time. Android posted its notification. The flexible snooze action changed the stored snooze and alarm generation while preserving the local range and reminder time. A timed Activity Mode session retained its ID and elapsed deadline after the editor extended the range to two days. Completing the task retained that range and released the session. Live verification also covered all three explicitly configured date-only reminders, cancellation of a range edit with no persisted change, and reverse conversion. Dismissing the conversion confirmation preserved the period. Confirming saved the newly chosen date and time under the same occurrence ID.

Four focused JVM tests and all 580 JVM regression tests passed. Both debug APKs built successfully, and all nine targeted instrumentation tests passed on the final APKs on Pixel_4 API 35. Debug lint matched C-04 with zero errors, 33 warnings and three hints. Visual checks covered the editor in light and dark themes, including a compact viewport at 1.3× font scale with the keyboard open. The save and cancel actions stayed visible. A full TalkBack review remains open.

The owner accepted C-05 as PASS WITH OBSERVATIONS. Full TalkBack verification and launcher-host widget refresh carry forward to P2-01. Device-to-device restore carries forward to V3-I. The installed upgrade floor and exact V2.2 Play-upload provenance remain open. The historical lint discrepancy is informational. Owner usability review belongs to integrated Phase 2 testing.

The accepted C-05 checkpoint `f8b29bbd1b93f4273460af9212eb00b00091f0d8` was pushed and verified on remote `v3-development`.

### Approved Calendar decisions

- C-D16 · Display Work Periods as connected horizontal bars across the dates they occupy.
- C-D17 · Split visual segments at week and month boundaries while retaining one underlying occurrence.
- C-D18 · Assign overlapping periods to deterministic lanes.
- C-D19 · Limit lanes to available space and expose hidden periods with a +N more indicator.
- C-D20 · Show every intersecting Work Period alongside ordinary tasks for the selected date.
- C-D21 · Open the exact task occurrence when a period is selected.
- C-D22 · Retain completed periods' original ranges and use an accessible completion treatment.
- C-D23 · Use authoritative Work Period boundaries, independently of snooze deadlines and inactive point schedules.
- C-D24 · Preserve existing Calendar navigation and Material 3 Expressive design.

## C-06 · Calendar Work Period range visualization

The existing Calendar queries Room 21 for Work Periods intersecting the visible date window, including adjacent-month cells. Date-only periods include both endpoints. Timed periods end exclusively and use the accepted local zone resolution. A gap-invalid stored time keeps its original local range and shows a validation message. Snooze and reminder settings do not supply Calendar boundaries.

The layout splits visible ranges at week and month boundaries. Deterministic lanes can be reused after the preceding segment ends, and continued segments keep a lane where possible. The month grid reserves separate space for date numbers, ordinary task dots and range bars. Available screen height and font scale determine lane capacity. Each date's overflow counts unique hidden occurrences and brings the complete agenda into view.

The selected-date list combines ordinary tasks with every intersecting period, with the original range and lifecycle. Completed Work Periods keep their range and use a check mark or a text label. Bars and agenda entries open the exact occurrence. Calendar changes neither the underlying task nor an Activity Mode session.

Verification passed for 39 focused Calendar JVM tests and all 587 tests in the full JVM suite. Both debug APKs built, and all three targeted tests passed together on Pixel_4 API 35. Debug lint reported zero errors, 51 warnings and three hints. Comparing diagnostic IDs, messages and source paths with C-05 found that the final differences are dependency-version advisories for the existing build configuration. No dependency versions changed.

On Pixel_4 API 35, the production Calendar verified distinct ordinary dots and range bars, single-day and cross-week periods, overlap lanes, overflow with a complete agenda, exact occurrence routing, and retention of the selected date after closing Task Details. The visual pass covered light theme and a 720 × 1520 compact dark viewport at 1.3× font scale. A dedicated Compose test checked alignment and touch routing with RTL layout direction. App-wide RTL was not verified. Full TalkBack remains with P2-01.

The production lifecycle scenario verified midnight exclusion and no inactive point-date indicator, observed a saved range edit and a Work Period snooze ledger update, and confirmed that conversion and deletion removed their obsolete bars. Completing a cross-month period through Task Details retained its original range, with a visible check mark across December and January. Month navigation preserved the unrelated active Activity Mode session and elapsed deadline. Range edit and conversion used the production TaskEditor through the instrumentation fixture. Live time-zone switching was not repeated for C-06. The focused JVM suite covered DST gaps, repeated offsets and skipped local dates.

D-01 should add Work Period ranges and lifecycle to existing Plan task rows, preserve optional Plan ownership and count only explicit task completion toward Plan progress. Reuse the existing task detail route and Plan association, then verify assignment, movement, completion and removal. Keep Plan deadline policy and broader Plan redesign for separate decisions.

## C-06-UI-01 · Hybrid Calendar visual redesign

The owner approved refined Option C as a visual refinement of C-D16 through C-D19. Each week uses a continuous theme-derived background across occupied dates and slim embedded lanes for individual periods. The selected date has an independent highlight. Ordinary task dots stay distinct, and per-date overflow opens the complete agenda. Range accents are stable per occurrence and match the agenda cards. Completed periods use dashed indicators and an explicit completion treatment.

The Calendar retains its exact-occurrence routes and the accepted C-D01 through C-D24 scheduling semantics. Room remains at schema 21.

The final debug app and instrumentation APKs built. All 41 focused Calendar JVM checks and all 589 full-suite JVM tests passed. Five Pixel_4 API 35 tests passed in the standard light window and again in a 720 × 1520 compact dark window at 1.3× font scale. The production reference fixture also passed in the standard dark window. Captures cover the approved date pattern, six overlapping Work Periods plus one ordinary task, the complete overflow agenda and completed cross-month continuation. The month grid passed a mirrored Compose layout and touch test. Debug lint matched C-06 by diagnostic ID, severity, message and source path, with zero errors, 51 warnings and three hints. The 25 dependency-version advisories were reviewed without changing dependency versions. App-wide RTL and full TalkBack remain open. The owner subsequently accepted the consolidated Calendar delivery.

## C-06-UI-02 · Calendar final polish

The Calendar scroll viewport reserves the measured height of the floating navigation pill and add button, their bottom margin, and the navigation-bar system inset. An eight-dp gap follows the final agenda card. Continued segments keep their lane when it is free and doing so keeps an indicator visible when space permits. Fallback accents account for overlaps and explicit colors in the existing occurrence snapshot, so changing months or view modes preserves the same task accent in the grid and agenda.

The December 12 fixture has four intersecting Work Periods. One visible indicator reaches that date, so the existing per-date counter correctly reports three hidden occurrences. The selected agenda contains all four. Room remains at schema 21. The owner accepted C-06, UI-01 and UI-02 as PASS WITH OBSERVATIONS and authorized their consolidated checkpoint.

Both debug APKs built. All 44 focused Calendar checks and 592 full-suite JVM tests passed. All five targeted Pixel_4 API 35 tests passed in standard light and compact dark at 1.3× font scale. The tests compared actual indicator bounds with the December 12 date cell, verified the four agenda occurrences, and checked that both the final card and its completion button cleared the floating controls. The exact-occurrence and completion actions were exercised by touch. Final screenshots also show same-lane cross-week continuation and matching Calendar and agenda accents. Debug lint matched UI-01 by diagnostic ID, severity, message and source path, with zero errors, 51 warnings and three hints. Git whitespace checks passed. App-wide RTL and full TalkBack remain open under the prior observations.

The consolidated Calendar checkpoint `318e37db6c2bbca3ba6eb5def27eaf79e895dee` was pushed and verified on `origin/v3-development`.

## D-01 · Work Period and Plan integration

### Approved D-01 decisions

- D-D01 · Work Periods may optionally belong to a Plan.
- D-D02 · Plans support ordinary tasks and Work Periods together.
- D-D03 · Plan task cards show the authoritative Work Period range and derived lifecycle.
- D-D04 · Plan progress reflects explicit task completion.
- D-D05 · Expired incomplete Work Periods remain overdue.
- D-D06 · Membership changes preserve identity, reminders and valid Activity Mode sessions.
- D-D07 · Plan membership uses the existing scheduling system.
- D-D08 · Preserve Plan architecture and navigation without Gantt or Kanban views.

Full TalkBack, app-wide RTL, launcher-host widget refresh and targeted live time-zone regression carry forward to P2-01. The C-04 time-zone evidence remains valid for its tested scenarios. Device-to-device restore carries forward to V3-I. The installed upgrade floor is a release-readiness requirement. Exact Play upload provenance remains open. Dependency-version advisories are deferred maintenance.

Plan Details projects one connected task per template, opens the exact occurrence, and shows the existing Work Period range, lifecycle and checklist progress alongside ordinary tasks. The completion controls use the shared occurrence pathway. Work Period completion comes from the occurrence status, so elapsed time and partial checklist progress cannot increase the connected-task count. Plan steps retain their separate progress measure.

Work Periods may remain standalone. A pending Work Period can change or remove its Plan from Task Details. The transaction checks the exact occurrence and the expected membership, then reuses the existing membership transaction without invoking scheduling. Plan deletion still detaches tasks, including their retained ranges. The shared task editor keeps its originating Plan during creation and returns there after creation, editing or cancellation. Room remains at schema 21.

Both debug APKs built. All 10 focused JVM checks and 594 full-suite JVM tests passed. Debug lint matched the consolidated Calendar baseline by diagnostic ID, severity, message and path, with zero errors, 51 warnings and three hints. Six targeted tests passed together on Pixel_4 API 35, including four Room cases and two production UI scenarios. The production Plan scenario passed in standard light and compact dark at 1.3× text. It verified exact task navigation, progress rising from 1 of 5 to 3 of 5 on explicit completion, early historical range retention, Plan-origin creation, and membership updates preserving a valid Activity Mode session and alarm ledger. The Room tests exercised stale requests, Plan deletion, reopening, conversion and assignment without changes to alarm ownership. The isolated standard-viewport Pixel_4 check used physical date-picker input and verified a saved range edit on both Plan Details and Calendar, with the same occurrence and Plan association. Full TalkBack, app-wide RTL, widget refresh and a live time-zone regression remain assigned to P2-01.

The owner accepted D-01 as PASS WITH OBSERVATIONS, authorized the D-01 checkpoint and approved targeted Plan polish and integrated Phase 2 verification. P2-01 should exercise the complete Calendar to Plan to Task Details flow alongside Activity Mode and Work Period reminders. It should verify TalkBack, app-wide RTL, launcher-host widget refresh and live time-zone regression. Keep device-to-device restore with V3-I and the installed upgrade floor with release readiness.

## P2-01 · Integrated Phase 2 acceptance

D-01 was accepted as PASS WITH OBSERVATIONS. Checkpoint `96cecb56a85c54ccef2c80af163ac17ba1895353` was pushed and its SHA was independently verified on `origin/v3-development`. P2-01 remains uncommitted. Room remains at schema 21.

Plan Details stacks the Connected Tasks heading and completion count for narrow layouts, formats date-only ranges with Android ICU using the app locale, and uses the theme error color with explicit overdue text. Timed ranges retain the full date and time information. The existing Complete Plan action updates the Plan status and timestamp while preserving its tasks, steps and progress. Android RTL support was enabled after the production Arabic probe localized weekdays while retaining left-to-right layout.

### Verified integration evidence

| Scenario | Integrated evidence |
| --- | --- |
| A · Standalone date-only period | Fresh editor and persistence coverage exercised explicit reminder time, retained range, and exact completion. Calendar exercised edit, snooze, conversion, deletion and completed history. Reuse C-05 production evidence for date-only creation and C-04 for obsolete delivery cancellation. |
| B · Timed Plan period and Activity Mode | Fresh Plan tests checked originating Plan, exact occurrence navigation, saved range propagation to Calendar, progress and session release. Reuse C-05 production evidence for editing a timed range with the session active and completing it through the authoritative path. |
| C · Expired period | Plan Details showed overdue with unchanged progress until explicit task completion, which advanced the count once. Persistence coverage exercised an expired range independently of Activity Mode. |
| D · Membership and conversion | Production Plan and editor tests exercised assignment, reassignment or removal, confirmation, and exact-item navigation. Room transactions verified retained identity, checklist, Plan, alarm ledger, and Activity Mode session where applicable. |
| E · Mixed Calendar | Fresh production Calendar checks exercised overlap, overflow, complete agenda, final card clearance, midnight exclusion, historical range retention across months and exact-item routing. The Compose RTL range and touch checks passed separately. |

C-04 and accepted Phase 1 evidence cover reboot, package replacement, process death, permission recovery, scheduler failures and DST cases. Those platform transitions were not rerun in P2-01.

The Pixel_4 API 35 populated Room fixture suite passed all eight tests. The fixture set covers schemas 14 through 20, with assertions for the records supported by each source schema, including ordinary and recurring tasks, Plans and membership, checklist and completion history, Activity Mode, alarm acknowledgements and Work Period boundaries. The schema 20 fixture also checks initialization of the new reminder configuration table. This establishes fixture-based upgrade evidence. The installed upgrade floor belongs to release readiness, and exact Play upload provenance remains open.

The Reykjavik-to-Paris system change advanced the reminder instant by one hour and replaced the three alarm generations. Stored dates, local times, occurrence IDs, Calendar placement, Plan association and the active session's elapsed deadline stayed stable. The old 12:56 local end became due in the past. The system showed one active notification for each of the two unacknowledged occurrences and none for the pre-acknowledged occurrence, including after the old due instant. A separate future-due run confirmed two exact RTC wakeups at the new Paris instant. The notification list was empty before that instant and then showed the two expected occurrence identities. The pre-acknowledged occurrence stayed silent. Its acknowledgement, the local coordinates, exact ownership and Activity Mode elapsed deadline persisted. The original time zone was restored and the synthetic records were removed. The first fixture launch failed because JUnit required a void signature. The corrected fixture completed both live runs.

### Regression and responsive layout

Passed 22 focused integration checks, 21 focused widget JVM checks, and all 594 JVM regression tests. Pixel_4 API 35 passed eight populated Room migration tests, 17 lifecycle and alarm tests, seven production Calendar and Plan UI tests, four Work Period editor tests, three compact UI cases, and the live widget observation regression. Both debug APKs built. Debug lint matched the D-01 baseline by diagnostic ID, severity, message and source file, with zero errors, 51 warnings and three hints. The initial lifecycle command included an invalid class selector. The 17 valid cases passed again with the corrected selector.

On the 720 × 1520 dark viewport at 360 dp, Calendar overflow, agenda clearance and Plan interactions passed at 1.3× text. Plan interactions also passed at 1.6×, with a readable Connected Tasks heading and completion count. An exploratory 262 dp viewport at physical density exposed Calendar overflow visibility and Plan interaction failures. The 360 dp results leave the narrower observation open. Keyboard access uses accepted C-05 evidence.

The production Arabic locale check after remediation verified mirrored navigation, Home, Task Library, Calendar Month, Week and Day, Plan, Task Details, the Work Period editor the Plan completion dialog, and the Activity Mode dialog. Mixed-direction date and time text and the tested completion controls were visible. The locale was restored.

### Launcher-host remediation

On the real Pixel Launcher, a widget-created ordinary task rendered and opened its exact Task Details. An editor save updated the title in Task Details while the installed widget retained the previous title. The Glance composition held a snapshot for the lifetime of that session. It now observes the existing Room projection and the existing optimistic-completion state while the session is active. Existing update calls still start an inactive widget session. The new active collector regression passed through creation, edit, schedule change, optimistic completion and conversion. With the fixed APK, the same installed widget reflected two successive saved titles and still opened the exact Task Details. A reschedule from December 12 to December 13 changed the launcher text from overdue to “In 24 hours.” The automation initially expected “Tomorrow,” so the recorded host text and selected date were checked directly. On the fixed APK, explicit completion from the widget and deletion through Task Details each removed the correct task and revealed the other pending task on the launcher. The confirmed date-only conversion left the task accessible from Task Library and changed the launcher to “All clear.” An earlier conversion probe reached the editor’s required reminder-time validation. The final run disabled the optional end reminder before confirming. The post-replacement check used a normal app save to start a fresh host session. [Android GlanceAppWidget reference](https://developer.android.com/reference/kotlin/androidx/glance/appwidget/GlanceAppWidget)

### Observation disposition and recommendation

- **Live time-zone regression · resolved.** Both catch-up and future-due delivery were observed on the authorized emulator. The tested acknowledged reminder did not rearm.
- **App-wide RTL · remediated and verified on representative surfaces.** Android Arabic locale exercised the mirrored production screens and Activity Mode dialog. The Calendar lane and touch checks also ran in Compose.
- **Plan presentation · remediated and verified.** Light and compact dark layouts retained explicit overdue status, readable progress and complete range information. The exploratory 262 dp results remain open.
- **Launcher-host widget refresh · remediated and verified.** The real Pixel Launcher exercised creation, exact navigation, edit, reschedule, conversion, completion and deletion.
- **Full TalkBack · blocked on verification.** Android Accessibility Suite bound the real service and drew its focus outline on Calendar and Home headings. The available injected touch and keyboard inputs did not establish traversal through the critical actions, and the headless run had audio disabled. Spoken labels, action traversal and focus restoration remain unverified. The automated UI checks remain separate evidence.
- **Deferred and open release observations.** Device-to-device restore stays with V3-I. The installed upgrade floor belongs to release readiness. Exact Play upload provenance remains open and dependency-version advisories stay deferred.

**P2-01 verdict · BLOCKED.** Full live TalkBack is a required acceptance criterion. Keep the candidate uncommitted for review and complete the spoken and actionable TalkBack journeys before recommending Phase 2 acceptance. After owner acceptance and separate authorization, recommend a bounded V3-F Quick Capture foundation work item to define the canonical creation path, unscheduled task representation, zero-alarm behavior and Activity Mode eligibility. Phase 3 has not started.

## P2-01-R01 · Mission Mode voice removal and closure readiness

The owner approved permanent removal of Mission Mode automatic speech. The original P2-01 **BLOCKED** verdict above records the earlier acceptance criteria and evidence. Under the revised criteria, the owner deferred full live Android TalkBack verification to release readiness. The outstanding spoken-label, traversal, and focus-restoration checks remain open.

Mission Mode initialized Android `TextToSpeech` in `AlarmActivity` and spoke the opening Personality Engine quote from its initialization callback. R01 removes that engine, callback, utterance request, and speech-only cleanup. The visual quote and existing accessibility semantics stay in place. Source inspection found no dedicated speech preference, voice resources, speech worker, manifest query, or external speech dependency to remove. Existing user settings continue to use their existing paths, and Room stays at schema 21.

### R01 verification and reassessment

The Pixel_4 API 35 tests exercised warning acknowledgement, due Mission Mode, background and resume, activity recreation, exact-occurrence completion, and the enabled Start Task and Snooze or reschedule controls. The targeted suite also exercised Work Period AlarmManager delivery, stale and obsolete alarm handling, snooze and reschedule, and Activity Mode ownership and lifecycle. Android reported active alarm playback under Tsk.R’s UID and the app’s vibration waveform. The headless emulator had audio disabled, so audible output and physical vibration were not directly observed. The earlier P2-01 TalkBack focus smoke remains historical evidence. Full live TalkBack remains a release requirement.

The focused JVM run passed 38 tests and the full JVM run passed all 594. Both debug APKs built. Across the device run and its corrected rerun, all 18 distinct targeted tests passed. The initial warning dismissal assertion attempted to query Compose after its root had closed. Both Mission Mode tests passed after the assertion switched to the activity lifecycle. Debug lint matched P2-01 by diagnostic ID, severity, message and source path, with zero errors, 51 warnings and three hints. Git whitespace checks passed. The emulator’s debug packages and synthetic state were removed.

**R01 verdict · PASS WITH OBSERVATIONS.** The application-controlled voice path is removed and the affected behavior passed targeted regression checks. Direct listening remains outside the headless evidence.

**Revised P2-01 recommendation · PASS WITH OBSERVATIONS, pending owner acceptance.** R01 confirms the voice removal and preserves the evidence for populated migrations, launcher-host widget refresh, representative RTL, and real time-zone reconciliation. The 262 dp Calendar visibility and Plan interaction observation remains open. Device-to-device restore remains with V3-I. The installed upgrade floor and full live TalkBack remain with release readiness. Exact Play upload provenance remains open, and dependency advisories remain deferred maintenance.

The owner accepted R01 and revised P2-01 as PASS WITH OBSERVATIONS and formally closed Phase 2. The historical BLOCKED verdict, the corrected warning-dismissal assertion, and all outstanding observations remain on record. Direct audible alarm verification requires an audio-capable run. The owner authorized the consolidated Phase 2 checkpoint and bounded F-01 Quick Capture foundation.

## F-01 · Quick Capture domain and persistence foundation

Phase 2 is closed by owner acceptance. The consolidated checkpoint `4de39ebd5b921b39584ec6d69abdbc52ebb8ff0b` was pushed and its exact SHA was verified on `origin/v3-development`. Both accepted Phase 2 verdicts and the historical P2-01 BLOCKED verdict remain on record.

**F-01 verdict · BLOCKED.** Schema 21 requires both date and time in the canonical `reminders` and `reminder_occurrences` tables. The app has no explicit unscheduled state. An in-memory SQLite check instantiated the exported Room 21 tables, rejected all four missing date/time probes, and preserved the two scheduled controls with no foreign-key violations. F-01 leaves Room at 21 and adds no capture operation.

### Verified architecture findings

| Path | Current behavior and consequence |
| --- | --- |
| Creation and validation | `ReminderBloc.saveTaskEditor` uses the transactional `TaskEditor` and `createReminderWithOccurrence`. The initial occurrence copies the template date, time and alarm flags. The editor rejects blank titles and ordinarily requires date and time. Inspection found no task-title length cap in this path. The proposed API can share the nonblank validation without rewriting Unicode or imposing a new limit. The older add path also uses `TASK_CREATED` Personality Engine feedback. |
| Alarms and recovery | Room triggers create ledger entries when an active template or pending occurrence is inserted, independent of its enabled reminder stages. The point scheduler parses local date/time before evaluating the stages. Boot, package replacement, time-zone and exact-alarm permission changes use the same durable recovery path. An empty or invented schedule would enter these paths and violate the approved zero-ledger/zero-alarm contract. |
| Projections | Home selects pending items for Coming Up Next. Task Library compares point date/time strings for overdue ordering. Calendar projects an active occurrence or its template into a dated item. Glance’s pending ordinary task projection also sorts/classifies by date/time. Each needs an explicit unscheduled branch or exclusion. The existing Tasks projection is the eventual discovery path. |
| Lifecycle and ownership | Membership writes update the template and pending occurrences. Plan progress follows explicit completion. The nonrecurring completion path writes status and completion time without consulting a schedule, while recurrence requires its existing date anchor. Activity Mode eligibility currently uses an exact pending occurrence and owner activity without testing date/time. Capture should leave the Activity Mode slot empty and any later explicit start should preserve the existing eligibility and single-session rules. |
| Backup and serialization | The manifest enables Android platform backup. Inspection found no application task export, task serializer, or restore path. The existing document serializer handles Plan documents. Preserve Room data through the database upgrade, prove platform restore separately, and encode absent scheduling explicitly when V3-I defines portable task data. |

### Migration proposal for owner approval

- Authorize a bounded Room 21→22 migration that makes `date` and `time` nullable on both canonical tables. Both values absent represent a genuinely unscheduled task and both present retain the existing date/time format. Reject partial points. Newly captured rows would be active, pending, nonrecurring, and have all reminder stages disabled, no snooze or Work Period, and optional Plan membership. Completion time and any future creation metadata remain independent of scheduling.
- Rebuild the two tables transactionally with their existing keys, indexes and relationships. Preserve IDs, recurrence anchors and cutoffs, historical timestamps, checklists and Plan links. Stage dependent `work_periods` and `work_period_reminders` rows safely around the rebuild so their cascading foreign keys cannot erase data. Keep Activity Mode rows and ledger generations, claimed/published bits and snooze deadlines intact. Reinstall trigger definitions and verify row parity, ownership, foreign-key integrity and stale-delivery protection on populated upgrades and clean installs. Keep tests exercising earlier supported upgrade paths through the new migration.
- Gate ordinary ledger creation and invalidation on explicit schedule eligibility across inserts, edits, deletes and template fallback, while retaining cancellation for existing scheduled generations. Guard reconciliation, delivery and recovery before parsing a point. Preserve Work Period and session alarm paths. Use an explicit unscheduled Flow for Tasks, keep such rows out of Home’s upcoming section, Calendar and Glance’s reminder list, and give the existing task/Plan views a schedule-free display.
- Extend canonical creation to accept a typed title-only request. A stable request identity would make repeated submission idempotent while still allowing separate tasks with identical titles. Return the persisted identity after the transaction succeeds. First scheduling should update the same pending occurrence and owner in place, preserving checklist, history and membership, and should only configure the reminder stages the user explicitly selects. Scheduled-to-unscheduled conversion requires a separate product decision if introduced.

### Verification at the blocker

The exported-schema SQLite probe passed. Gradle confirmed the unchanged 594-test JVM baseline and both debug APKs were current. Debug lint matched R01 by ID, severity, message and source path, with zero errors, 51 warnings and three hints. On verified Pixel_4 API 35, the retry passed 10 baseline instrumentation tests, including eight populated Room upgrades and representative Work Period alarm and Activity Mode ownership checks. The first emulator attempt reported an instrumentation process crash before test results were available. The retry waited for full boot, dismissed keyguard and granted exact-alarm access to the disposable install. The synthetic packages and emulator state were removed. These checks establish the current baseline and the blocker. F-01 behavior requires the approved migration.

The next bounded item is **F-01 migration and foundation continuation**, after explicit schema approval. Its acceptance checks are populated upgrade preservation, title-only persistence after reopen, no ordinary ledger or alarms after reconciliation/recovery, exact edit/complete/delete/Plan behavior, and first scheduling under the same identity. After the foundation is accepted, add in-app Quick Capture and the Tasks filter in subsequent increments, then evaluate external Android entry points. F-02 has not started.

## F-01-R01 · Room 22 migration and canonical Quick Capture foundation

The owner accepted the historical F-01 BLOCKED assessment and authorized migration 21→22 and the bounded foundation. The Phase 2 checkpoint remains `4de39ebd5b921b39584ec6d69abdbc52ebb8ff0b`. The original F-01 findings remain above.

### Owner-approved Quick Capture decisions

| ID | Decision |
| --- | --- |
| F-D01 | A title is the sole mandatory user-entered field. |
| F-D02 | Ordinary point dates and times are jointly optional. Date-only and timed Work Period rules remain distinct. |
| F-D03 | Unscheduled tasks have no reminder alarms or active reminder ledger entries. |
| F-D04 | First scheduling updates the existing task and occurrence. |
| F-D05 | Unscheduled tasks support editing, deletion, explicit completion and optional Plan association. |
| F-D06 | Unscheduled tasks have no overdue or upcoming classification and no dated Calendar placement. |
| F-D07 | Migration preserves scheduled commitments, recurrence anchors, Work Periods, history and Activity Mode ownership. |
| F-D08 | Capture is local-first and uses the canonical task model. |
| F-D09 | Outstanding unscheduled commitments remain discoverable on Home. |
| F-D10 | Home presentation uses contextual Personality Engine messages. |
| F-D11 | Existing widgets can show pending unscheduled commitments where practical. |
| F-D12 | Unscheduled commitments generate zero automatic alarms or reminder notifications. |
| F-D13 | Capture age can inform Personality Engine messages while overdue status requires a schedule. |
| F-D14 | Captured tasks can be completed while unscheduled. |
| F-D15 | Personality Engine messages stay supportive, contextual and nonintrusive. |
| F-D16 | Personality Engine modernization is a separate increment. |

F-D09 through F-D16 set product direction. R01 supplies the underlying persistence, creation times and reactive access. “Loose Ends” remains a proposed label. The sequence is F-01 assessment, F-01-R01 migration and foundation, F-02 in-app Quick Capture, F-03 unscheduled management and contextual Home visibility, F-04 scheduling shortcuts, F-05 incremental Android entry points and Glance commitment visibility, and F-06 integrated verification. The downstream V3 workstreams and previously recorded observations retain their existing scope.

### Implementation

Room 22 represents absence with null date and time on both canonical rows. Domain validation and SQLite triggers enforce the paired fields. The migration stages and rebuilds the two canonical tables and their Work Period children, restores their indexes and foreign keys, and leaves existing Activity Mode sessions and ledger records in place. Capture records the actual creation time on the canonical task. Older task rows carry an unknown creation time because schema 21 has no task creation timestamp.

The internal BLoC API routes typed capture and first scheduling through the canonical task editor and Room transactions. The request's stable ID protects against duplicate submissions and independent equal titles remain permitted. First scheduling updates the exact pending occurrence, preserves checklist progress, creation time and Plan membership, and enables only the selected reminder stages. Pending unscheduled commitments and their count are exposed as flows. Existing task editing, completion and deletion use the same lifecycle. Activity Mode keeps its existing eligibility and separate timer ownership.

Ordinary alarm triggers and delivery eligibility require a point schedule, and existing cancellation paths retain their generation fences. Work Period reminders use the existing range-specific path. Home's upcoming lists, Calendar, weekly scheduled progress and Glance reminder selection exclude absent schedules. Existing task content views can display “Unscheduled” while the new capture entry point remains internal. Android platform backup configuration is unchanged. There is no app-owned task serialization or restore pathway to modify. V3-I remains responsible for portable backup and restore validation.

### R01 verification

Both focused JVM checks passed. All 596 JVM tests passed. Both debug APKs built. Debug lint matched the baseline by diagnostic ID, severity, message and path, with zero errors, 51 warnings and three hints. Git whitespace checks passed. The exported Room 22 schema changes only the two canonical task tables. On verified Pixel_4 API 35, all 21 targeted tests passed on the final APKs. That set includes fresh schema-22 capture and reopen, a representative synthetic version-6 database through the declared chain, and populated versions 14–21 through schema 22. Assertions covered the task and occurrence IDs, exact schedule values, Plan and checklist data, recurrence anchors, completion history, Work Period configuration and ledger preservation, active Activity Mode ownership, acknowledged completion checks, foreign keys, paired field constraints, and capture rollback. R01 retains F-01’s initial instrumentation crash as a historical stability observation. The installed upgrade floor remains open.

The AlarmManager integration test verified that capture and reconciliation produce zero ordinary alarm tokens or ledger rows. First scheduling kept the same occurrence and produced the selected due token, which deletion cancelled. A separate live check installed an APK replacement and performed an actual reboot with one captured task and one scheduled control. Android showed one app wakeup for the control at the same epoch before replacement, after replacement and after reboot. Reboot inspection found the same captured task and occurrence IDs, capture time, and absent schedule and reminder ledger. Synthetic records were removed.

**R01 verdict · PASS WITH OBSERVATIONS.** The Room 22 migration and canonical capture foundation are ready for owner review. The populated version-6 fixture is a test of the declared migration chain. Platform device-to-device restore and app-owned portable backup validation remain with the existing V3-I and release-readiness observations.

**Revised F-01 owner verdict · ACCEPTED AS PASS WITH OBSERVATIONS.** The authorized Room 22 migration resolves the schema-21 blocker. The owner accepted F-01-R01 and the revised F-01 verdict as PASS WITH OBSERVATIONS and authorized the consolidated foundation checkpoint and F-02. Legacy creation times remain unknown. Portable backup and device-to-device restore remain with V3-I, and the supported installed upgrade floor and full live TalkBack remain release-readiness checks. The 262 dp layout, audible alarm verification, Play upload provenance, dependency advisories and instrumentation stability observations retain their existing dispositions.

## F-02 · In-app Quick Capture

The owner accepted F-01 and F-01-R01 as PASS WITH OBSERVATIONS and authorized the consolidated checkpoint. Commit `e7b63ddff5aac8efd296c99c361f7f7c6f1b9fc4` was pushed to `origin/v3-development` and its full SHA verified against the remote ref.

Quick Capture sits in the existing + menu beside Task (Reminder) and Plan (Goal). The Material 3 sheet collects one title, explains the unscheduled state and accepts the primary button or keyboard Done action. ReminderBloc retains the draft across activity recreation, uses one canonical request ID through a retry and locks submission and dismissal while saving. A failed save keeps the title and shows a retryable error. A committed save closes the sheet and uses the existing Personality Engine snackbar with capture-specific feedback.

Task Library displays a reactive Unscheduled count and opens the exact captured occurrence. The ordinary editor handles edits and Plan association. Task Details requests an explicit first date and time, leaves all reminder choices off by default and updates the existing occurrence. Completion and deletion use the existing task lifecycle. Captured tasks stay out of scheduled projections until explicitly scheduled. Room stays at 22.

The manifest enables Android platform backup. The app-owned serializer handles Plan notes and no app-owned task export or restore pathway was found. Portable task backup and device-to-device restore verification remain with V3-I. Full live TalkBack and the exploratory 262 dp observation remain release-readiness checks. After owner acceptance and authorization, F-03 covers contextual Home visibility and management for outstanding unscheduled commitments using the existing reactive data and Personality Engine. The approved F-04 through F-06 sequence and downstream V3 workstreams retain their scope.

### Owner-approved F-03 decisions (historical numbering)

| ID | Decision |
| --- | --- |
| F-D17 | Hide Home commitment awareness when no outstanding unscheduled tasks exist. |
| F-D18 | Show a bounded Home preview. |
| F-D19 | Open the existing Task Library Unscheduled filter for full management. |
| F-D20 | Open an individual preview's exact task details. |
| F-D21 | Use accurate counts and known history for personality messages. |
| F-D22 | Keep messages stable through ordinary recomposition. |
| F-D23 | Capture age does not cause alarms, urgency or overdue classification. |

The owner accepted the existing observation dispositions. Unknown creation times remain unknown. The Quick Capture sheet spacing and unscheduled card accent are targeted F-03 review items. The timed Work Period fixture retains its documented dependence on local time and clock format.

### F-02 verification and verdict

Both focused Quick Capture presentation JVM tests and all 598 JVM tests passed. The full suite includes the unscheduled projection and Task Library filter checks. Both debug APKs built. Debug lint exactly matched the F-01 baseline by diagnostic severity, ID, message and file, with zero errors, 51 warnings and three hints. Git whitespace checks passed. The Room schema and exported schemas have no diff.

On verified Pixel_4 API 35, two light-mode production tests and the compact 360 dp dark RTL check at 1.3× font scale passed with the actual Android keyboard. The main flow exercised creation from the + menu, access to the full editor, recreated draft retention, IME submission, the success snackbar, the Unscheduled list, title editing, Plan assignment, first scheduling under the same task and occurrence IDs, completion without scheduling and deletion. Captured tasks had no default reminder stages. Ten focused Room and UI regression tests also passed. They covered atomic persistence and rollback, no ordinary alarm ledger entries or platform tokens for capture, one selected alarm after first scheduling, and the existing snooze, Move, Work Period and Activity Mode flows. The existing timed Work Period editor test timed out under the original clock settings. The regression run passed with a local morning and the 24-hour clock enabled for its fixed noon and 14:00 entries. Both settings were restored after testing. Three emulator screenshots cover keyboard-open capture, successful feedback and the captured Task Library entry.

**F-02 verdict · PASS WITH OBSERVATIONS.** The owner accepted the verified in-app Quick Capture flow as PASS WITH OBSERVATIONS and authorized the F-02 checkpoint and bounded F-03 implementation. Portable backup and device-to-device restore remain with V3-I. Retain the installed upgrade floor, Play upload provenance, audible alarm, live TalkBack, 262 dp layout, dependency advisory and historical instrumentation stability observations in their existing workstreams.

## F-03 · Home commitment awareness and unscheduled task management

The consolidated F-02 checkpoint `084dc8700ea8694049b3910270cc02826f464ebb` was pushed and the full SHA verified on `origin/v3-development` before F-03. F-D17 through F-D23 govern this increment.

The provisional **Loose Ends** section sits after At a Glance and before Coming Up Next. Home and Task Library derive membership and count from one lifecycle-aware snapshot of the canonical Room projection. Zero outstanding commitments hide the entire section. Home presents two previews and the exact remaining count. It uses oldest reliable creation time first, with task ID as a tie-breaker. Unknown, nonpositive and future-looking times sort after reliable timestamps by ID and omit the age label. The database query retains its established ordering. Age uses device-local calendar days and refreshes after system date or time-zone changes.

The existing Personality Engine selects a supportive message for one or multiple commitments. The selected message is retained for the current count during ordinary recomposition and scrolling. The codebase has no separate neutral or reduced-personality setting. The review action opens the existing Unscheduled filter and a preview opens its exact occurrence. The selected Task Library filter is retained when returning from Task Details. Existing editing, Plan assignment, first scheduling, completion and deletion continue to use their established paths.

The orange accent came from the default upcoming-task color. Ordinary unscheduled tasks use a neutral theme outline while explicit priority and scheduled-task semantics retain their colors. The capture sheet removes the extra top content padding between its drag handle and heading. Home accounts for the measured floating controls and the system navigation inset when reserving scroll clearance. The new card takes paragraph direction from its text so mixed-script titles and English fallback punctuation follow their content in an RTL layout.

### F-03 verification and verdict

Three focused JVM tests and all 601 JVM regression tests passed. Both debug APKs built. Final debug lint exactly matched the F-02 baseline by diagnostic severity, ID, message and source file, with zero errors, 51 warnings and three hints. Git whitespace checks passed, including the new source and test files. Room remains at schema 22 and the database source and exported schemas have no diff.

Fourteen targeted checks passed on verified Pixel_4 API 35. The production Home flow verified empty-state hiding, the overall Pending and outstanding counts, bounded preview and remainder, stable messages through scrolling, exact duplicate-title routing, editing, Plan association, activity recreation, the requested Unscheduled filter, first scheduling with the existing identities, completion, deletion and zero scheduler or Activity Mode side effects for unscheduled commitments. The compact 360 dp dark RTL check at 1.3× font scale exercised a long title, omission of unknown capture age, a physical review tap above the floating navigation and the localized count. The tightened capture sheet preserved focus, the actual keyboard and access to the primary action. Eleven additional regression checks covered Quick Capture, Room atomicity, alarm tokens, scheduled interactions, Work Periods and Activity Mode. The timed Work Period fixture ran with a local morning and a 24-hour clock. Temporary emulator settings were restored and the synthetic debug installs were removed.

**F-03 verdict · PASS WITH OBSERVATIONS.** The owner accepted Home commitment awareness and management as PASS WITH OBSERVATIONS and approved the recorded observation dispositions. The existing At a Glance Recurring label can truncate in the compact 1.3× RTL layout. F-03's actions were reachable. Retain the 262 dp and full live TalkBack observations, unknown legacy creation times, the supported installed upgrade floor, direct audible alarm verification, exact Play upload provenance, dependency advisories and instrumentation stability. V3-I retains platform backup-rule review, portable recovery and device-to-device restore.

The next bounded increment is F-04 after owner acceptance and authorization. It covers explicit quick scheduling shortcuts that use the existing first-schedule operation and preserve task and occurrence identity. F-05, F-06 and the downstream workstreams retain their approved scope.

## F-04 · Quick Scheduling Shortcuts

The F-04 brief reuses F-D17 through F-D23 for different decisions. The earlier decisions above retain their original IDs and apply to F-03. References in this section are qualified as F-04, and F-D01 through F-D16 retain their original meanings.

| F-04 decision | Owner-approved requirement |
| --- | --- |
| F-D17 | Support Today, Tomorrow, This weekend, Custom and Decide later. |
| F-D18 | Use canonical scheduling operations. |
| F-D19 | Preserve task and occurrence identity. |
| F-D20 | Require a confirmed valid date and time. |
| F-D21 | Today cannot silently pick a past time. |
| F-D22 | Resolve weekends predictably using reliable local conventions. |
| F-D23 | Separate scheduling from enabling a reminder. |
| F-D24 | Immediately update Loose Ends, Calendar and relevant task projections. |
| F-D25 | Decide later preserves the unscheduled state without alarms. |
| F-D26 | Offer shortcuts from Quick Capture and existing unscheduled-task management. |

The owner-authorized F-03 checkpoint `33cb9bd52566cd82a556356a575d16b0539cc11c` was pushed and verified on `origin/v3-development` before F-04.

Quick Capture retains its title-only Capture it action and adds Scheduling options. Existing unscheduled commitments use Schedule task from their exact details. The same dialog shows the date for Today, Tomorrow and This weekend, offers Custom date and time, and keeps Decide later explicit. Selecting an option has no durable effect. Cancel leaves the task or draft unchanged. A new confirmed scheduled capture writes the canonical template and occurrence together in a single Room transaction. Existing commitments use the accepted first-schedule path and preserve both IDs, creation time, checklist progress, priority and Plan membership.

Today uses the device-local date and only accepts a future time on that date. Tomorrow adds one local calendar day. For This weekend, Android ICU supplies regional whole-day weekend conventions. A partial or unavailable regional definition falls back to Saturday and Sunday. The picker shows the remaining eligible dates of the nearest weekend, excluding dates with no valid future minute. If the current weekend has ended, it shows the next one. Both eligible days are selectable when present. Midnight rollover or a time-zone change requires choosing the date again for presets. The date stays visible and no selection rolls forward automatically. Canonical validation rejects nonexistent local times, uses the earlier offset in repeated hours and checks freshness inside the write transaction.

All three ordinary reminder stages start off. A scheduled task can create internal reconciliation records even when every reminder stage is disabled. Existing reconciliation derives no ordinary reminder deadlines or delivery tokens from that configuration. An opted-in stage is registered only when eligible under the existing scheduler. The success snackbar uses the Personality Engine and confirms the committed schedule. It makes no claim about alarm registration, which remains subject to existing reconciliation and recovery.

### F-04 verification and verdict

Eight focused temporal and draft-state tests passed, and all 607 JVM tests passed. Both debug APKs built. Final debug lint exactly matched the F-03 baseline by diagnostic severity, ID, message and source file, with zero errors, 51 warnings and three hints. Room remains at schema 22 and the database source and exported schemas have no diff. Git whitespace checks passed.

Nineteen targeted checks passed on verified Pixel_4 API 35. The light-mode production flow used Decide later, scheduled an existing commitment for Tomorrow after activity recreation, kept its identity, Plan and checklist, and verified Calendar placement and removal from Loose Ends. It verified zero ordinary PendingIntents with reminders off and one due token for a separate Today capture with the due stage explicitly enabled. Cancel preserved the draft and created no task. Compact dark RTL at 360 dp and 1.3× font scale verified the real keyboard, the weekend choice, picker access, reminder controls and confirmation. The regression set also verified Custom, atomic scheduled insert and rollback, stale and completed or deleted selections, the Unscheduled filter, live normal and important due notifications, advance stages, Work Period delivery and Activity Mode. The timed Work Period fixture ran at a local morning with a 24-hour clock. Emulator settings were restored and the synthetic installs removed. Earlier migration, reboot and APK replacement evidence applies to the unchanged recovery paths.

**F-04 verdict · PASS WITH OBSERVATIONS.** The owner accepted the verified core flow as PASS WITH OBSERVATIONS. Optional scheduling-dialog refinement includes more balanced controls and reduced vertical spacing. F-06 will verify expired advance-reminder eligibility as an open verification item. Retain the existing timed fixture and instrumentation observations, compact RTL Recurring label truncation, optional Loose Ends polish, unknown legacy creation times, 262 dp observation, live TalkBack, direct audible alarm verification, installed upgrade floor, Play provenance and dependency advisories. V3-I retains platform backup-rule review, portable recovery and device-to-device restore.

F-05 is the next bounded increment after owner acceptance and authorization. It covers incremental Android capture entry points and Glance commitment visibility using the existing canonical operations. F-06 and the downstream workstreams retain their approved scope.

## F-05 · Android capture entry points and Loose Ends widget

| ID | Owner-approved decision |
| --- | --- |
| F-D27 | Provide a launcher Quick Capture shortcut. |
| F-D28 | Provide a user-installable Quick Settings capture tile. |
| F-D29 | Share plain text into a reviewable draft. |
| F-D30 | Require explicit confirmation before creating a task. |
| F-D31 | Reuse canonical capture and scheduling. |
| F-D32 | Provide Quick Capture across supported Loose Ends widget layouts. |
| F-D33 | Display authoritative outstanding commitments. |
| F-D34 | Review opens the existing Task Library Unscheduled filter. |
| F-D35 | Use stable, accurate, supportive, privacy-conscious widget messages. |
| F-D36 | Respect validation, device security and reminder consent. |
| F-D37 | Provide two independently installable widgets. |
| F-D38 | Preserve the existing task widget, functionality and installed instances. |
| F-D39 | Specialize the separate Loose Ends widget in unscheduled commitments, capture and review. |
| F-D40 | Adapt Loose Ends content to available dimensions. |
| F-D41 | Share canonical data and Tsk.R visual identity across both widgets. |
| F-D42 | Verify UI and UX proportionately alongside engineering checks. |

F-D37 through F-D42 resolve the earlier combined-widget proposal in favor of two independent widgets. F-D01 through F-D26 retain their recorded meanings.

The accepted F-04 checkpoint `0e6204fc864da7fddf7cf8d131cd82691c7bd568` was pushed and verified on `origin/v3-development` before F-05.

The static launcher shortcut and plain-text Sharesheet target forward sanitized requests to the existing MainActivity and capture draft. The shortcut's separate task preserves warm navigation and the current draft. The tile respects the lock state and uses the platform's PendingIntent launch on API 34 and above. Share accepts plain text only and requires explicit draft replacement when a different nonempty draft already exists. The complete shared title is editable, including Unicode and long text. Very large saved drafts use a temporary app-private cache entry rather than a large state bundle. Canonical Quick Capture and F-04 confirmation still own all task and reminder writes. [Android shortcut task behavior](https://developer.android.com/develop/ui/compose/system/shortcuts/managing-shortcuts) · [TileService API](https://developer.android.com/reference/android/service/quicksettings/TileService)

Loose Ends has its own Glance provider, resources and per-instance title visibility. Titles are hidden by default. Compact keeps the outstanding count and both actions. Medium adds contextual copy and one preview when space permits. Expanded offers up to three exact-task previews depending on bounds and font scale, plus known capture age and remainder. Review opens Task Library's Unscheduled filter. Preview navigation validates the exact pending occurrence and falls back to that filter for stale items. Next Up retains its existing component, resources, resize policy, interaction and projection. Both providers use Room, a shared refresh path after mutations and the existing widget worker, with an event refresh on supported boot and replacement broadcasts. [Glance responsive sizing](https://developer.android.com/develop/ui/compose/glance/build-ui)

### F-05 verification and handoff

**PASS WITH OBSERVATIONS.** The owner accepted F-05 and authorized the consolidated checkpoint and F-06. Locked-tile continuation, stale previews, and the remaining rendered refresh checks proceed to F-06. The approved widget, Quick Capture, and Quick Scheduling visual refinements remain with V3-UX. Pixel_4 API 35 showed both widgets in the native picker and on the same launcher page. The two provider IDs persisted through APK replacement and a cold boot. Next Up displayed the scheduled control, and its native completion action refreshed it to the empty state. Removing Loose Ends left Next Up installed. The three Loose Ends sizes rendered without clipping essential content at the tested launcher settings. Compact showed a count and both actions, medium showed one opted-in preview and the remainder, and expanded showed three previews with known ages and a two-item remainder for five outstanding tasks. Default privacy hid titles, and the opt-in survived resizing. The exact preview opened the matching task despite duplicate titles. Review opened the Unscheduled filter and Capture opened the canonical draft.

The actual launcher shortcut opened cold and warm. Cancel left the count at five. On an empty fixture, one confirmed launcher capture added one canonical task and refreshed the live widget from zero to one. Completing it in Task Library refreshed the widget back to zero. The Quick Settings tile was added and opened the draft on the unlocked emulator. With a temporary PIN, the device remained locked and the tap did not expose a draft. Automatic continuation of that same tap after unlocking was inconclusive. The actual Sharesheet test verified discovery, prefill and cancellation. The focused tests covered invalid or forged requests, configuration changes, Unicode, large saved texts, canonical identity and duplicate protection. The existing scheduling regression verified that only the chosen reminder was registered.

Four focused JVM tests passed within 611 total. All 12 targeted Android integration and regression tests passed on a clean debug test install. The existing F-04 scheduling test assumes an empty Loose Ends list. Earlier runs with synthetic review tasks failed its Home assertions and the clean run passed. Both debug APKs built and Git whitespace checks passed. Debug lint matched the prior diagnostic set exactly (0 errors, 51 warnings, 3 hints). Room remains at schema 22. The original Quick Settings order and lock settings were restored, and the temporary debug installs and synthetic task data were removed.

Retain the prior observations. For F-06, recheck automatic continuation after secure unlock, stale preview fallback through a real launcher, and live widget rendering after the remaining edit, deletion and first-schedule transitions. The fixture verified these Room mutations and requested refresh, while its immediate process exit left the rendered result inconclusive. Broad live TalkBack and large-text launcher coverage remain open. F-06 is the next bounded increment after owner acceptance and authorization.

## F-06 · Integrated Quick Capture acceptance

The owner accepted F-05 as PASS WITH OBSERVATIONS. Its consolidated checkpoint `badb1a3ace4b78259ec431ec8409c0cd88ba8abe` was independently verified on `origin/v3-development` before F-06. The repository is at Room schema 22. `AGENTS.md` still lists schema 21, which is stale documentation. The database declaration and checked-in schema are authoritative for this increment.

| Prior observation | Disposition | Evidence |
| --- | --- | --- |
| F-05 secure tile continuation | RESOLVED | The original Android 15 flow offered PIN authentication but failed to resume. Removing the second lock check alone did not fix it. On API 34 and above the tile now gives System UI the immutable activity PendingIntent, letting the platform own dismissal and launch. Pixel_4 showed the native PIN challenge, no private draft while locked, and exactly one focused draft after successful authentication. The earlier platform versions retain TileService unlock-and-run. |
| F-05 stale widget links | VERIFIED | The real Glance views were deliberately re-delivered to Pixel Launcher after fixture mutations. Tapping the stale second duplicate after scheduling, completion or deletion opened Unscheduled with the other duplicate still present. The same old preview opened the updated exact task after a rename and after moving it into or out of a Plan. |
| F-05 widget refresh and privacy | VERIFIED | The two installed providers rendered simultaneously through package replacement. Native widget checks showed a new commitment, edited title, privacy toggle, retained count during Plan assignment and removal, deletion, and first scheduling removing the commitment from Loose Ends and placing it in Next Up. Next Up completion advanced to the next scheduled task. Zero, one, multiple, and bounded remainder were checked. The unalerted first schedule had no matching AlarmManager token. |
| F-04 elapsed advance reminder selection | RESOLVED | Quick Scheduling disables unavailable advance stages and explains the cutoff. If a selected stage expires while the dialog is open, confirmation removes only elapsed selections and requests a fresh confirmation. The Room write boundary refuses elapsed selected stages atomically, and the existing scheduler still skips elapsed deadlines. The shared resolver preserves the existing wall-clock offsets across DST. |
| F-05 larger-font launcher and full live TalkBack | OPEN | The launcher's complete larger-font and assistive traversal matrix remains for release readiness. F-06 reuses the accepted compact, medium and expanded widget coverage. |
| F-04 and F-05 visual observations | DEFERRED TO APPROVED WORKSTREAM | V3-UX retains the owner-approved screen-by-screen review, with specific refinements recorded below. |

Live in-app capture, editing, Plan changes, scheduling, completion and deletion used the existing task flow. Live launcher, tile, widget, and native Sharesheet verification used the same draft and confirmation. Room and Compose regressions cover durable identity, duplicate submission protection, schedule validity, Plan and checklist preservation, progress on explicit completion, and the selected-reminder ledger and token. Existing accepted recovery and migration evidence applies to unchanged paths. The launcher snapshot procedure used test-only code. It adds no production widget controls, polling or state.

The release-readiness observations retained from earlier increments include unknown legacy creation timestamps, direct audible alarm recovery, portable backup and device-to-device restoration, oldest supported installed upgrade floor, exact Play upload provenance, dependency advisories, historical test-stability findings, the compact RTL Recurring label, and the exploratory 262 dp constraint. Decisions F-D01 through F-D42 and all downstream workstreams retain their scope.

### F-06 verification and closure recommendation

**PASS WITH OBSERVATIONS, owner-accepted.** Both debug APKs built. The focused scheduling JVM tests passed, and all 613 JVM tests passed in the full suite. Pixel_4 API 35 passed 13 targeted Android regressions in its default configuration and one dark, 1.3× RTL test with the app locale set to Arabic. The RTL test initially stopped on its configuration assertion in the default locale and again when the global RTL setting failed to reach the Activity. The per-app locale produced the required configuration and the test passed. The six stale navigation scenarios also passed separately through native Pixel Launcher. Debug lint matched the accepted F-05 diagnostics exactly (0 errors, 51 warnings, 3 hints). Git status, diff, stat and whitespace checks passed. Original emulator appearance, keyguard and Quick Settings were restored, and the temporary debug installs, widgets and synthetic records were removed.

Native Back cancelled the PIN challenge while the emulator stayed locked. A fresh activation then authenticated and opened one draft. Repeating activation while unlocked preserved that draft. Live coverage is limited to API 35. Older-platform tile behavior was inspected in source, and multiple Loose Ends instances and the full large-text launcher matrix were not exercised in this increment. The retained release observations above remain open or deferred as previously recorded. [Android TileService API](https://developer.android.com/reference/android/service/quicksettings/TileService)

The owner formally closed V3-F. Full live TalkBack, multiple Loose Ends instances, direct audible alarms and the oldest installed upgrade floor remain release-readiness checks. Broader launcher font sizes carry into V3-UX and release readiness. Older Android tile behavior remains a release compatibility check. Portable backup and device-to-device restoration carry into V3-I. Unknown legacy creation times remain a historical limitation. Exact Play upload provenance and dependency advisories remain open. Preserve the RTL setup issue as verification history and the approved widget and capture refinements in V3-UX. The Room declaration and export verify schema 22, and AGENTS.md now records 22. The next bounded work item is V3-H Personal Insights foundation. Define the reporting week and time zone, canonical occurrence/event counting, late and unscheduled treatment, deletion and historical-data rules, completion denominators, and deduplication. Audit the existing Room and lifecycle sources against those definitions and obtain owner decisions before deriving metrics. This does not authorize screen implementation, telemetry, new persistence or Personality Engine modernization. Phase 3 remains open.

## H-01 · Personal Insights foundation

**PASS WITH OBSERVATIONS, owner-accepted.** F-06 was owner-accepted, V3-F was formally closed, and checkpoint `198238ca98069a88ef5954a0e7ceb4f44a9a6fde` was verified on `origin/v3-development` before H-01. The F-06 checkpoint corrected the stale `AGENTS.md` reference after checking the Room declaration and schema export. H-01 is documentation-only. The owner approved the applicable decisions for H-M01 and H-M03 through H-M06 and authorized H-02 local calculations and tests only. Approval covers the report boundary, counting, and coverage rules required for those metrics. H-M09 remains optional. Advanced metrics, retention changes, entitlement decisions, and the future sequence retain their recorded proposal status.

### What schema 22 can tell us

| Boundary | Source and consequences |
| --- | --- |
| Task and creation | `reminders.id` is the canonical task ID. `reminder_occurrences.id` identifies a single occurrence. Treat the legacy equal-ID relationship as one task. Standard creation and Quick Capture stamp `reminders.createdAtMs`, migration 21→22 leaves preexisting values null. First scheduling edits the existing pair and preserves creation, checklist and Plan membership. No capture-source field, first-scheduled timestamp, or general task-start event is persisted. |
| Schedule and recurrence | `ReminderDao.rescheduleOccurrence` updates the pending occurrence in place. Its effective date/time, template recurrence seed, nominal occurrence date and current snooze deadline have different meanings. Migration 16→17 gives some older affected rows a legacy recurrence cutoff instead of a known nominal date. Completion generates at most one successor under the current recurrence rule, so absent occurrences are not evidence of misses. Current reminder flags and `alarm_state` generations/bitmasks are delivery configuration and reconciliation, not a dated history. `snoozeCount` tracks supported point-task snoozes on one occurrence without their dates. Work Period and legacy snoozes cannot be folded into that count as a complete series. |
| Completion and restoration | Task Details and other in-app completion paths, notification actions, the Next Up callback and Activity Mode converge on `completeOccurrenceTransaction`. A pending occurrence becomes completed with `completedAtMs`, a repeat delivery against a non-pending occurrence does not count again. Recurring successors have their own IDs. The historical 6→7 backfill derived completed state from inactive templates and assigned null timestamps. Restore can clear the existing timestamp or return an already pending successor to respect recurrence. Recompletion writes a new latest timestamp. Counts of retained completed rows can change, and no append-only records recover earlier cycles or the completion channel. Unscheduled, early, late and Work Period completions use the same occurrence unit. |
| Work Periods | `work_periods` holds one floating local range per exact occurrence. Date-only end is inclusive through the local end date. Timed end is exclusive, resolves repeated local times with the earlier offset and flags gaps or invalid ranges. Overdue begins on the next local date or at the resolved timed end, respectively. No progress is gained by time passing. Range edit/conversion and removal alter the current row, and reminder resolution timestamps are not historical commitment boundaries. A surviving completed occurrence with a surviving range can support restricted descriptive analysis. Multi-day coverage is one commitment and says nothing about time worked. |
| Activity Mode | `activity_sessions` persists a UUID, opaque occurrence ID, epoch start/end, active slot, state, final outcome, estimate, mutable deadline and revision. Repeated start on the same active occurrence returns that session. Replacement ends the old session as `STOPPED`, indistinguishable from explicit stop in an isolated historical row. Deferral and invalidation have separate outcomes. Task completion can end an active session as `COMPLETED` even through another completion path. `CHECK_DUE` is a state rather than a display/delivery record. Extension and untimed continuation overwrite timer configuration, initial timer choice and transition counts cannot reliably be recovered. The same-boot monotonic deadline supports countdown recovery and reboot falls back to epoch deadline. There are no paired monotonic start/end timestamps. Epoch differences for retained ended sessions survive recreation and time-zone changes but can be skewed by wall-clock changes across normal operation or reboot. Active sessions have no final duration. Session elapsed time is not verified work. |
| Plans and deletion | Plan membership is on templates and occurrence rows. Assignment updates the template and pending occurrences, allowing surviving completed occurrences to keep a prior Plan ID while that Plan exists. The Plan UI may fall back to the current template association for display. Neither fact is a full membership history. Completed Plans are a distinct lifecycle, and reopen clears the Plan's completion timestamp. Template deletion removes pending occurrences and leaves completed rows with a nullable template link. Deleting an occurrence removes its row and cascades to Work Period/reminders. Plan deletion nulls associations and cascades to steps and notes. Session rows have no occurrence FK and may retain the opaque ID with no task row. There is no durable deletion ledger or inventory of records never captured. |
| Restore and integration | Android platform backup is enabled. The app's Plan document serializer handles notes, and source inspection found no portable task/history restore or sync contract. Recovery may leave partial coverage, missing associations or conflicts. Use stable IDs and canonical state when a later approved restore/sync contract exists. Equal titles do not identify duplicates. Avoid persisted counter copies or merging independent totals. Keep computation local and offline. Do not include task text, private descriptions, checklists, personal identifiers, device usage, location, or speculative capture-source metadata in analytics. V3-I owns portable history and conflicts, V3-A owns Free/Plus entitlement, V3-E may later consume approved structured facts by authorized interfaces. |

### Existing counters to preserve

- **Home Weekly Progress** is Monday–Sunday, inclusive by stored occurrence **due date**. The BLoC supplies retained pending and completed rows. The numerator is completed rows in the cohort, the denominator includes all those due that week, including future pending rows. Timestamped completion in the week is a different measure. Unscheduled and Work Period rows with null point dates are omitted. The existing empty denominator displays zero. Home daily progress separately uses dated templates and active overdue dates, and excludes Work Periods.
- **Streak** uses a local-day SharedPreferences counter and last date, updated by the BLoC completion-feedback path. It only advances once that local day, resets on the next counted day after a gap, and its saved value is read as-is while inactive. Direct widget and notification completions can bypass the counter. It is not an authoritative historical chain across entry points.
- **Pending, Completed and Recurring** use different units across screens. Home Pending counts pending UI occurrences, including unscheduled and Work Periods. Library Active/Completed count active/inactive templates and do not represent occurrence completion history, particularly for a recurring template or after deletion. Recurring cards count active recurring templates. Library overdue filters active templates projected to an exact pending point schedule where available, or Work Period status. Some Library display and badge paths differ when reading template versus effective dates, a template-based count must not be mixed with occurrence-based overdue. Unscheduled commitments never become overdue from age.
- **Loose Ends** uses the shared canonical Room projection, grouped by active task ID with a pending exact occurrence, both date/time pairs null, and no Work Period. Home, Library and widget use it. **Plan cards** count explicit completed Plan steps divided by Plan steps. **Plan Details connected tasks** count current members once per template, with Work Periods judged by exact occurrence completion. Retained completed occurrences are not a separate addend. No elapsed-time credit. **Activity Mode** renders the active session and timer using the persisted slot, there is no observed aggregate history UI. Personality reads contextual state and selects messages. Its date/snooze helpers and inferred presentation flags are not historical evidence.

### Proposed period and counting contract

Resolve one explicit reporting `ZoneId`, week start and `asOf` instant per report. Default proposal is the device zone when the report opens and Monday week start, matching Home's weekly convention. Calendar already uses locale-aware `WeekFields`, a locale default or a later owner-approved override is possible without changing Home or Calendar. Freeze report inputs while viewed. Regroup retained instants in the new reporting zone on the next refresh following a zone change, with the zone visible where it affects interpretation. Historical event-local zones are absent. Keep floating point schedules and Work Periods under existing scheduler policy.

| Candidate window | Boundaries in the report zone |
| --- | --- |
| Today | Local start of today through start of tomorrow. |
| Current / previous calendar week | Start of the containing week and plus one calendar week. Previous uses the immediately preceding full week. |
| Current / previous calendar month | First local day and first day of next month. Previous uses the preceding calendar month. |
| Rolling seven / thirty days | Proposed local-date form includes today plus the previous six / twenty-nine dates. End is the start of tomorrow. An elapsed 168/720-hour window is a different possible feature. |
| All time | All eligible retained facts up to the report cutoff, with available coverage disclosed. Current snapshots remain snapshots. |

For epoch activity, convert each local boundary independently with `LocalDate.atStartOfDay(zone).toInstant()`, then use `start <= instant < end`. Clip activity at `asOf` for in-progress periods and exclude later timestamps from the observed activity. Retain the full named interval for a deliberately defined scheduled cohort. Calendar arithmetic handles year/month crossings, leap dates and 23/25-hour days. A partial previous-period comparison must match the elapsed local weekdays/day positions and local cutoff, or be withheld if the corresponding interval or coverage is inadequate. Comparing two complete equivalent-size windows is preferable for a first release. Zero recorded actions, no qualifying denominator, incomplete history and unsupported calculation require distinct states. A zero denominator yields no rate. Scope, unit and coverage must accompany comparisons.

Count one retained completed occurrence per exact ID, one canonical task per creation or current commitment, one Activity Mode session per session ID, and one Work Period per owner occurrence. Plans, checklist ticks, reschedules, snoozes, timer checks and generation of successors are never extra task completions. An unscheduled commitment can complete at any time. Keep creation-age and due-date metrics separate.

### Candidate basic metrics

All placements are proposals. Basic local calculations fit Free, comparison and pattern analysis may be considered for Plus under V3-A.

| ID | Meaning, source and reporting rules | Availability |
| --- | --- | --- |
| H-M01 | **Completed commitments.** Distinct retained `COMPLETED` occurrence IDs whose known completion instant belongs to the window. Includes recurring, unscheduled and Work Period completions. Excludes pending/reopened, skipped, missing and unknown-time rows from dated totals. An all-time state count may disclose unknown-time rows separately. | PARTIALLY SUPPORTED. Reliable for retained timestamped rows after owner confirms reopen/recompletion and disclosure. |
| H-M02 | **Scheduled commitments completed.** Proposed explicit point-date due cohort: retained pending and completed exact point occurrences due within the window, with currently completed cohort rows as numerator and all eligible cohort rows as denominator if shown as a rate. Clearly label early/late completions counted for their due-date cohort. Exclude unscheduled, skipped and unresolved historical rows. Work Period cohort needs an explicit end-based policy. No zero denominator rate. | POLICY REQUIRED. Current effective point-date cohort is available. Original schedules and historical denominators are incomplete. |
| H-M03 | **Outstanding commitments.** Current active task IDs with an exact pending occurrence, joining legacy equal-ID rows once. Include unscheduled, point and Work Period, exclude completed/history and skipped. Report an as-of snapshot. Surface anomalous unpaired active templates as coverage gaps. | SUPPORTED for canonical pairs. |
| H-M04 | **Loose Ends.** Current Room unscheduled projection, one active task ID each. Include current Plan membership and known/unknown ages only if relevant. No window or due-date implication. | SUPPORTED. |
| H-M05 | **Scheduled commitments outstanding.** Current H-M03 subset with a valid point date/time or a Work Period. Count the Work Period once, including presently unresolved wall-time ranges as scheduled but not reliably overdue. Exclude unscheduled and completion history. | SUPPORTED as a snapshot. |
| H-M06 | **Overdue commitments.** Current H-M05 subset. Use effective point schedule at local minute precision with the existing strict past comparison, and the Work Period resolver for valid ranges. Exclude unresolved intervals from overdue and disclose any coverage gap. Snooze controls delivery, not the committed date. | SUPPORTED for valid current schedules. Keep existing Home/Library semantics and reconcile their display discrepancies before any replacement. |
| H-M07 | **Commitments created.** Distinct retained canonical task IDs with genuine known `createdAtMs` in the window. Includes genuine creation through normal editor or capture, excludes recurrence generation, first scheduling, failed saves, unknowns and deleted task rows. | PARTIALLY SUPPORTED. No Quick Capture attribution or stable deleted-record totals. |
| H-M08 | **Current weekly progress.** Preserve existing Home Monday–Sunday point-due cohort, with completed cohort rows over all pending/completed cohort rows. Any new Insights presentation should distinguish an empty denominator. | SUPPORTED for the existing calculation, alternate cohorts or changing Home are POLICY REQUIRED. |
| H-M09 | **Activity Mode participation.** Count distinct retained session IDs by start instant, regardless of timed/untimed or current outcome. Reject duplicate delivery of the same session ID and avoid implying all task starts are recorded. Disclose historical coverage and sessions surviving task deletion. | SUPPORTED for recorded starts, subject to the owner-approved retention interpretation. |
| H-M10 | **Plan progress.** Current completed steps over all current steps, or separately current explicitly completed connected members over current connected members. Keep denominators separate. Retain Work Period completion and current Plan assignment rules. Exclude notes/checklist items from task completion, no ratio for an empty set. | SUPPORTED as separate current ratios. Historical Plan progress is unsupported. |

Recommended first release after decisions: H-M03–06 as a current overview, H-M01 as a labelled count of recorded completions, then H-M09 if useful. Keep H-M08 and H-M10 on their existing surfaces until an Insights use is approved. Hold scheduled completion rates and historical comparisons until cohort, coverage and presentation rules are approved.

### Advanced feasibility and Weekly Review

| Candidates | Evidence and disposition |
| --- | --- |
| Week/month comparisons, weekday/hour breakdowns and longer trends | PARTIALLY SUPPORTED from retained dated completion rows in the reporting zone. Use complete equivalent windows or matched partial cutoffs and disclose sparse/partial coverage. Propose patterns only after at least four comparable closed weeks and activity on at least three distinct days in each full window. This is a reviewable threshold rather than a productivity or preferred-work-time claim. |
| On-time/late rates and average completion delay | POLICY REQUIRED, and UNSUPPORTED as a faithful general historical measure. Current effective due date is usable only as a labelled proxy on eligible surviving point rows. Exclude missing completion/due facts and unknown offset context. An original commitment, nominal recurrence anchor and last confirmed deadline are different references. “Original” and a timestamped as-at-completion commitment are not reliably recoverable for all rows. A candidate on-time rate is at/before the chosen boundary over all qualifying completed rows with known boundaries, late uses after over the same denominator. Average delay averages the signed completion-minus-boundary durations for that cohort if policy approves. Work Periods need the chosen inclusive date boundary or exclusive timed boundary and a valid historical range. |
| Capture-to-completion, capture-to-first-scheduling, outstanding age | PARTIALLY SUPPORTED for canonical creation-to-completion when both genuine timestamps and the task link survive, no capture-specific label. Initial completion of a recurring series and later occurrence completions are separate interpretations, so restrict the first duration cohort to non-recurring linked tasks. First-scheduling duration is UNSUPPORTED without a first-scheduling timestamp. Current age is supported for known creation times, with unknown shown separately. |
| Rescheduling frequency, snooze frequency, recurring consistency and on-time starts | Rescheduling frequency and general on-time starts are UNSUPPORTED without dated moves/starts and applicable schedule-at-event. Period snooze frequency is UNSUPPORTED without dated events. The surviving point-occurrence counter is PARTIALLY SUPPORTED as a labelled per-occurrence total only. An idealized recurrence series or hardware alarm activity cannot supply missed occurrences. |
| Activity duration/outcomes, Work Period patterns, Plan follow-through | PARTIALLY SUPPORTED for recorded outcomes and approximate nonnegative epoch elapsed time on ended sessions. Stop versus replacement, old timer settings, notification display and clock-correct work time are unsupported. Work Period completion counts can describe surviving linked ranges and known completion times. Edits, conversions and deletions limit historical classification. Current Plan follow-through sources are available as snapshots, historical membership and progress curves are UNSUPPORTED without prior snapshots or membership transitions. |

Weekly Review can pair dated recorded completions and session starts with clearly labelled current outstanding/Loose Ends and approved comparisons. A current snapshot cannot represent last week's ending backlog. Future Personality integration can consume a typed read-only fact such as metric ID, value, unit, period/zone, coverage and comparison eligibility. Omit private content and pass only validated facts. Suppress conclusions about motivation, procrastination, productivity and focused time. The core Personality experience and Free/Plus direction remain approved. The format must remain compatible with accessible chart alternatives, explanations, empty states, responsive layouts, RTL, large font, dynamic color and light/dark appearance in V3-UX.

### H-D decision register

| ID | Recommendation and implementation consequence |
| --- | --- |
| H-D01 · APPROVED FOR THE INITIAL SET | Monday for reporting weeks matches Home. Locale-aware weeks would match Calendar. Pass the first day explicitly and keep existing screens' rules. |
| H-D02 · APPROVED FOR THE INITIAL SET | Lead with calendar weeks/months, name rolling windows separately, and match partial cutoffs or withhold comparisons. Use calendar arithmetic with explicit report inputs. |
| H-D03 · APPROVED FOR THE INITIAL SET | Use a single device-zone snapshot per report and regroup historical instants in that zone. A fixed user-selected zone is a future alternative. Historic event-local zones are absent. |
| H-D04 · APPROVED FOR THE INITIAL SET | Use occurrence identity for completion, task identity for creation/current commitments, and session identity for participation. Count only the surviving completion timestamp per occurrence after reopen/recomplete. A true transition count requires an approved event log. |
| H-D05 · PROPOSED | Keep due-date cohort separate from completion-date counts. Retain Home's current metric. Require explicit owner approval for inclusion of Work Periods and future pending rows in any Insights completion-rate denominator. |
| H-D06 · PROPOSED | Defer historical on-time/late measures until a reference boundary and evidence standard are approved. The current point due date is a restricted proxy, historical fixed deadlines need a verified snapshot with schedule kind, boundary and zone/offset policy. |
| H-D07 · APPROVED FOR THE INITIAL SET | Unscheduled work joins creation, completion, current backlog and Loose Ends, exclude it from due/overdue cohorts. First scheduling is neither a creation nor a completion. |
| H-D08 · APPROVED FOR THE INITIAL SET | Show recorded data coverage, keep unknown instants unknown and omit them from dated buckets. Report all-time state separately when valid. Hide undefined rates and coverage-poor trends instead of reporting zero or inferring decline. |
| H-D09 · APPROVED FOR THE INITIAL SET | Calculate historical totals from records still retained under existing deletion policies, disclose that totals can change, and adopt no new retention. Reconcile restore/merge deduplication with V3-I by stable identities before cross-device aggregation. |
| H-D10 · PROPOSED | Count session starts and describe outcomes as recorded. Treat ended epoch differences as approximate elapsed session time, never verified work. Require richer data only if the owner approves a distinct duration feature. |
| H-D11 · PROPOSED | Start with local basic counts. Use the minimum-evidence gate above for later pattern messages and consider advanced comparisons under V3-A's Plus direction. No final entitlements or behavioral scoring. |
| H-D12 · PROPOSED | Defer any new event persistence until a specifically approved metric needs it and retention, deletion, privacy, identity, backup and migration contracts are approved. Room 22 supports the first snapshot and retained-completion metrics. |

**Proposed sequence.** H-01 source and contract foundation, H-02 approved local calculations, H-03 basic interface, H-04 permitted advanced history, H-05 Weekly Review, H-06 contextual Personality integration, H-07 V3-H acceptance, P3-01 integrated Phase 3 acceptance. H-02 should implement and test only the approved initial set against existing Room records, with explicit report-zone inputs and coverage states. Apply the owner-approved decisions only where needed by the initial metrics. Other product decisions remain proposals. Preserve existing Home, Calendar and Plan behavior. Data collection, UI, entitlement enforcement, later workstreams and Phase 3 closure are outside H-02.

**Verification.** Compared the Room declaration, exported schema and DAO/lifecycle code, loaded the schema in memory to verify key deletion relationships, checked all ten H-M identifiers and twelve proposed H-D identifiers, and verified Git scope and whitespace. Eight disposable Java time checks passed for half-open boundaries, Monday week/year rollover, leap-month ends, DST short/long days, locale week starts, rolling dates and zone regrouping. No production Kotlin or schema changes. The accepted F-06 JVM, Android, debug build and lint results are reused; Gradle and emulator checks were not rerun for this documentation-only increment.

## H-02 · Local Personal Insights calculations

**PASS WITH OBSERVATIONS, owner-accepted.** The owner corrected the previously recorded PASS wording during H-03-R01. H-02 calculates H-M01 and H-M03 through H-M06 from a single read-only Room snapshot using the existing DAO queries and Work Period rules. It provides explicit period and zone boundaries, a current backlog snapshot and coverage counts for unknown completion times and unresolved schedules. H-M09 remains outside this increment. Room remains at schema 22.

Six focused checks and all 619 JVM tests passed. The original fixture used an unsupported Work Period conversion path, and the corrected fixture passed through the existing editor flow. Debug lint exactly matched the prior diagnostic set (0 errors, 51 warnings, 3 hints), and Git whitespace checks passed. The owner authorized H-03 Basic Personal Insights UI only and requested an uncommitted review handoff before H-04.

## H-03-R01 · Basic Personal Insights visual refinement and outstanding verification

The owner authorized R01 and supplied the approved visual mockup. The owner accepted H-03 and R01 as PASS WITH OBSERVATIONS. The screen follows the reference's hierarchy with a supporting introduction, three primary reporting periods, a dominant recorded-completions card, and an adaptive grid of four current commitments. Other existing periods remain accessible. Compact and large-text configurations use a dropdown and a single-column grid where needed. The app selects its Material 3 tonal palette and renders the actual counts and dates. The information dialog explains metric meanings, reporting zone, freshness, overlapping categories and coverage. Limitations that affect interpretation stay visible on the screen.

H-02's original accepted evidence covered the JVM and Robolectric Room checks. R01 completed the outstanding both-APK builds and on-device Room verification. The original checkpoint remains `0537856c2e41af7fded0a0251bd247e0b7935a1d`, with the owner-corrected **PASS WITH OBSERVATIONS** recorded above.

The report now refreshes from canonical Room invalidations and the existing foreground clock and Work Period observation paths. Period changes cancel the old collection and never replace the current snapshot with historical backlog counts. Retry remains available on read failure. Pixel_4 verified all metric surfaces, empty and undated coverage, Quick Capture and ordinary task creation, scheduling, rescheduling, completion, reopening, Plan assignment and removal, deletion, and timed Work Period and point-task overdue boundaries. Android Recents restored the last selected period after a real background process kill. A live timezone change advanced the Today report into the new local date and updated the dialog. The emulator timezone and appearance settings were restored.

R01 does not change the metric engine or Room schema 22. H-04, H-05, H-06, H-07, P3-01, V3-E, V3-A, V3-I, V3-UX and Phase 6 remain in scope only for their separately authorized work. Full live TalkBack remains a release-readiness check.

**PASS WITH OBSERVATIONS, owner-accepted.** All 619 JVM tests passed. Pixel_4 API 35 passed both integrated Insights checks and seven targeted Room tests in the standard light run. The route, period, information and canonical counts test also passed in dark RTL at 1.3× and at approximately 360 dp with 1.6× text. Both debug APKs built, Git whitespace checks passed, and debug lint matched the previous diagnostic set exactly (0 errors, 51 warnings, 3 hints). Rapid selection settled on the last period. The first process test launched a new root activity; restoring the existing task through Recents proved the saved screen. Visual review caught incorrect punctuation direction in English fallback copy under the Arabic locale. The final screen corrected it and was checked again. At large text, the history note remains reachable by scrolling. Native midnight was not separately observed. The date-boundary contract was covered by JVM tests, the live date-changing timezone switch, and the live minute and Work Period boundaries. Four actual emulator screenshots are available for owner review. No synthetic data or emulator setting changes remain. Before the consolidated checkpoint, verified on Pixel_4 that the complete historical note scrolls above bottom system navigation. Its measured clearance was 66 px in standard portrait and 72 px at approximately 360 dp, 1.6×, dark RTL. Retain full TalkBack for release readiness, native midnight rollover for H-07, and compact density, selector styling and semantic card colors for V3-UX. Retain broader Personality Engine integration for H-06, the lint baseline, and transparent coverage disclosures.

## H-04 · Advanced Personal Insights

The owner accepted H-03 and R01 as PASS WITH OBSERVATIONS. Consolidated checkpoint `572d5a50ed6271af4d4e04c90403832e3fa0b4c1` was pushed and independently verified on `origin/v3-development` after measuring bottom clearance in standard and compact larger-font layouts. The H-02 owner verdict remains PASS WITH OBSERVATIONS.

| Candidate | Feasibility and implementation |
| --- | --- |
| Recorded completion activity | Uses the exact same retained, dated completion occurrences as Basic Insights. Weekly and short periods use local daily buckets. Month and 30-day windows group by Monday-aligned weeks, with the first and last buckets clipped to the selected window. All-time displays years with recorded activity. The current window stops at the report cutoff. Unknown dates remain visible in coverage notes and outside the chart. |
| Period comparison | Current week and current month can compare absolute recorded counts through equal local calendar cutoffs in the report zone. The report withholds comparison if a prior month is too short, a wall-clock cutoff is ambiguous or nonexistent, or retained dated data does not reach both windows. Unknown completion dates suppress comparison. Counts reflect retained data and do not imply complete history or productivity change. Earlier, rolling and all-time selections omit comparison. |
| Current distribution | A donut is shown only when scheduled and Loose Ends reconcile exactly to the existing outstanding total. Unclassified records retain their exact available counts with a coverage explanation. Zero outstanding has an empty state. Overdue is labelled within scheduled and does not enter the donut. |
| Recorded Activity Mode starts | Deferred. Room retains session IDs and start timestamps but exposes only the active slot and lookup by known ID, without a historical period reader. No duration or activity inference is presented. At H-07, reassess a bounded read-only DAO query against the existing persisted timestamps without assuming a migration is required. The missing DAO query is a delivery limitation, not evidence that the metric is infeasible. |

**H-D13 · PROPOSED.** Authorize a bounded, read-only session-start projection and explicit presentation of retained sessions whose task was deleted before adding this metric. Session IDs remain the count unit. Continue, extend, check and recovery actions do not produce starts. Preserve the existing retention and Room schema unless an independently approved migration plan calls for a change.

**H-D13-A through H-D13-I · OWNER-APPROVED ADDITIONS**

| Decision | Future contract |
|---|---|
| H-D13-A | Name the metric Recorded Activity Mode starts. |
| H-D13-B | Count each distinct retained session once using its recorded start timestamp. |
| H-D13-C | Include timed and untimed sessions. |
| H-D13-D | Continue, Extend and session recovery do not count as new starts. |
| H-D13-E | A genuinely new replacement session counts as a new start. |
| H-D13-F | Include retained sessions linked to deleted commitments without exposing deleted task details. |
| H-D13-G | Explicitly disclose incomplete historical coverage. |
| H-D13-H | Neither a start nor elapsed timer duration establishes productive work. |
| H-D13-I | Calculate locally and preserve existing data retention. |

**Deferred TSKR-V3-H-08.** Advanced Insights is the intended placement. Implementation requires separate owner authorization. This approval establishes the data contracts only.

Advanced is a subordinate destination within Personal Insights. It shares the selected reporting period, canonical snapshot, lifecycle refresh, and loading or retry state with Basic Insights. It adds no dependencies, entitlement gates, persistence, alarm behavior or new history. Exact chart values use readable labels and localized numbers. Advanced Personal Insights joins the later V3-UX screen-by-screen review. Native midnight rollover remains in H-07 and full live TalkBack remains a release-readiness check.

**PASS WITH OBSERVATIONS, owner-accepted.** Five focused H-04 calculation tests passed within 624 JVM tests. Pixel_4 API 35 passed 10 standard targeted checks (seven Room and three Compose) and the Advanced report check in dark 1.3× RTL and compact 360 dp, 1.6× RTL. Native review confirmed populated and empty reports, a matched comparison with a recorded zero prior count, reactive reconciliation after reopening, saved destination restoration, rapid selection of the same historical window in both views, and complete bottom coverage clearance. Chart labels and exact legend values remained readable when scrolled in compact mode. Representative synthetic counts were used. Extreme counts and full live TalkBack remain outside the device verification. The first instrumentation compile found a missing test import and the corrected build passed. Both debug APKs built, Git whitespace checks passed, and lint matched the prior diagnostic set exactly (0 errors, 51 warnings, 3 hints). The temporary apps and fixtures were removed and the emulator configuration restored.

The owner approved retaining native midnight rollover, extreme counts, populated multi-day chart and matched-period scenarios, mixed Scheduled and Loose Ends distribution, and Activity Mode starts feasibility for H-07. Full live TalkBack stays with release readiness, Advanced visual refinement with V3-UX, and contextual personality with H-06. Preserve historical coverage disclosures and the accepted lint baseline.

**Authorized H-05 scope.** build a read-only in-app Weekly Review from the existing recorded-completion projections. Use clearly dated weekly activity and label any current backlog as a present-day snapshot. Show a comparison only where an equivalent covered window is available. Review coverage and accessibility with synthetic records. Keep notifications, scheduled delivery, Activity Mode history, Personality modernization, retention changes and entitlements in their designated workstreams.

### TSKR-V3-H-05 · Weekly Review

**PASS WITH OBSERVATIONS, owner-accepted.** The accepted H-04 checkpoint was pushed and independently verified at `07027619c7eabcac5abff5ba63d3ff9617e302ce` on `origin/v3-development` before H-05 began. The H-04 observation dispositions above remain in effect. The H-05 acceptance checkpoint was pushed and independently verified at `ff632f1208af3775a7f7ae2765c397270f5e3add` on `origin/v3-development` before H-06 began.

Weekly Review is a dedicated read-only destination reached from Basic Personal Insights. It restores across activity recreation, and both Back actions return to Basic with its prior period selection. The review covers only the previous completed Monday–Sunday calendar week in the current reporting timezone and displays the localized date range. There is no additional period selector. Existing Insights invalidation and one logical Room snapshot provide the dated occurrence count, day-by-day completion strip, present-day backlog and coverage indicators. The current total counts Scheduled and Loose Ends, with Overdue explicitly shown as a subset of Scheduled. The screen uses the app's existing Material theme, a compact date-and-count fallback for the activity strip, and stacked cards where needed. Stable factual reflection text is separate from the calculations. Room remains at schema 22.

**Verification.** Two focused calendar-window tests passed within 626 JVM tests, covering local Monday, year rollover, differing report timezones and the short and long DST weeks. On verified Pixel_4 API 35, 11 targeted test executions passed (seven Room, four Compose runs including the repeated Weekly Review checks in dark 1.3× and compact 360 dp Arabic RTL at 1.6×). In the populated fixture, the review showed five dated completions, including separate recurring instances, and six current commitments (four Scheduled and two Loose Ends). Instrumentation checked the overdue subset label, the visible bottom coverage note, the empty state, restoration and Back, read-only entry, and reactive updates after first scheduling and reopening. The live app retained the review after returning from the launcher and refreshed its report zone after a system timezone change. Other task mutations share the existing report invalidation path and were not individually replayed on this screen. Both debug APKs built, lint matched the accepted diagnostic set (0 errors, 51 warnings, 3 hints), and Git whitespace checks passed. Synthetic test data and debug apps were removed, and emulator settings were restored.

**Owner-approved observation dispositions.** Retain full live TalkBack for release readiness. H-07 will cover native midnight and weekly rollover, varied daily chart counts, extreme counts, richer Advanced Insights fixtures and Activity Mode starts feasibility. Weekly Review joins the existing V3-UX inventory for screen-by-screen review. Weekly Review remains a separate capability for future V3-A entitlement decisions. Derived data and stable inputs preserve V3-I restore and sync boundaries and the future V3-E structured access path. Automated delivery and persisted archives remain outside H-05.

**Recommended H-06 scope.** Use the existing Personality Engine to select localized, stable contextual messages for Basic Insights, Advanced Insights and Weekly Review from factual report state. Verify known-zero, partial coverage and populated states with bounded tests. Preserve existing metrics, reporting windows and quiet behavior.

### TSKR-V3-H-06 · Contextual Personality Engine Integration

**PASS WITH OBSERVATIONS, owner-accepted.** The existing Personality Engine now selects Insights string resources from the report already loaded on-device. Basic uses its completion-card message slot, Advanced uses a restrained line in its completion-activity card, and Weekly Review presents separate historical reflection and current guidance under A little perspective. The selection recognizes recorded activity, zero recorded activity, incomplete history, a known empty list, Loose Ends and verified overdue counts, with neutral guidance when appropriate. Known positive activity can coexist with factual coverage disclosures. Current guidance prioritizes verified overdue over Loose Ends. Loading and unavailable states display the existing status. A fixed mapping by surface and report facts keeps wording stable without action-message rotation or message storage. Room remains at schema 22. Existing metric, lifecycle and Mission Mode behavior is preserved.

**Verification.** Five focused selection tests passed within 631 JVM tests. Pixel_4 API 35 passed four standard instrumented tests and one compact 360 dp dark Arabic RTL test at 1.6×. The live checks covered positive and zero activity, incomplete comparison coverage, empty and mixed Weekly Review states, unchanged wording after a report refresh and activity recreation, retained numerical values and reachable bottom coverage. Both debug APKs built successfully. Debug lint matched the accepted diagnostic set (0 errors, 51 warnings, 3 hints), and Git whitespace checks passed. New copy uses default-language Android resources, with English fallback and RTL layout verified. Emulator settings were restored and the test packages and data were removed.

**Owner-approved observation dispositions.** H-07 covers native midnight and weekly rollover, richer charts, extreme counts, integrated contextual messaging and Activity Mode start-count feasibility only. English-only personality resources remain a localization observation. V3-UX retains collaborative review, including the MagicPath-assisted option, and Weekly Review vertical density, supporting copy length, empty chart, completion-card expressiveness and visual polish. Full live TalkBack remains in Phase 6 release readiness. Preserve future application-wide personality modernization, V3-E Gemini and AppFunctions, unresolved V3-A Free and Plus allocations, and V3-I backup, recovery and synchronization.

**Recommended H-07 scope.** Verify Basic, Advanced and Weekly Review together using varied daily counts, a populated matched-period comparison, mixed current distribution and extreme counts. Verify native midnight and weekly rollover, and regress contextual wording across coverage and lifecycle changes. Reassess Activity Mode start-count feasibility using retained session timestamps and the approved read-only boundary before any implementation. H-07 and Phase 3 closure remain outside this increment.

### TSKR-V3-H-07 · Integrated Personal Insights Acceptance

The H-06 owner-accepted checkpoint was pushed and independently verified at `0d26749d0fe4b04213665fa5deb08eae0b8f362a` on `origin/v3-development` before H-07 began. The V3-UX registrations below are future review items.

**PASS WITH OBSERVATIONS, owner-accepted.** H-07 added focused verification with no production behavior changes. The three surfaces still read the same local report pipeline. The populated Room fixture reconciled 1,242 completions across Basic and Advanced, including distinct recurring occurrences, daily values 1,234/0/8, and three in the matched previous cutoff. The month comparison also reconciled. Weekly Review showed three for its completed-week window and dropped to two after deletion, with current Scheduled and Loose Ends remaining separate. A snooze preserved the due time and overdue classification, and rescheduling cleared that classification. Standard regressions exercised capture and first scheduling, Plan linkage, timed and date-only Work Periods, recurrence, completion, reopening, unknown timestamps, and Activity Mode retention. Home Weekly Progress retains due-date semantics. Known historical coverage limits remain explicit.

**Native boundaries and state.** On verified Pixel_4 API 35, an open Weekly Review and an open Today report each crossed Sunday midnight using the actual device clock. Weekly Review advanced one week, Today and This week refreshed, and the overdue count and context-dependent wording updated. Changing the reporting zone from Reykjavík to Los Angeles moved the report back across the local week boundary and regrouped the dated activity and current deadline. Foreground return and Recents restored Weekly Review in a replacement process. Basic showed its prior Last week date range. Loading, retry and a superseded request were exercised with an isolated reader fixture. Initial native and compact failures were reproduced as test navigation and offscreen lazy-list assertions, then corrected and rerun successfully. The Recents UI dump did not expose a reliable selected flag, so the actual displayed period range was used.

**Verification.** Fifteen focused JVM checks passed within 634 full JVM tests. Twenty-seven final passing Pixel_4 instrumentation executions covered the native boundary and populated fixture, report-state tests, 21 standard Room and UI checks, and dark 1.3× and compact 360 dp Arabic RTL 1.6× checks. The four-digit totals, chart labels, personality text and bottom coverage note were reachable with no observed essential clipping. Deterministic cases covered exact cutoffs, leap day, month and year rollover, DST gaps and overlaps, and Int limits. Both debug APKs built. Debug lint matched the accepted diagnostic set exactly (0 errors, 51 warnings, 3 hints). Git whitespace checks passed and Room remains at schema 22. Pixel_4 clock, timezone, automatic settings, font, density, theme and locale were restored. Test packages and synthetic data were removed.

**Activity Mode start-count feasibility · B. FEASIBLE WITH EXPLICIT COVERAGE LIMITATIONS.** Room 22 stores a non-null start epoch and UUID primary key per session. Explicit successful timed or untimed starts create one row. Same-occurrence repeated Start returns the existing active session. Successful replacement ends the original row and inserts exactly one new session. Continue, Extend, check delivery, process recovery and reboot reconciliation preserve session identity and start time. Stop, defer, complete and invalidation retain the original start. Deleting an occurrence or task invalidates the active session where applicable and can retain the historical session with only the opaque occurrence ID. Migration 15→16 created the session table without backfilling legacy Activity Mode starts. Retained rows can support recorded starts, with gaps from the pre-session era and from missing or unrestored data. Missing coverage cannot be interpreted as zero actual starts, and elapsed time cannot establish work time.

For separate H-D13 approval, use a bounded read-only count of session UUIDs by the existing report's half-open epoch window and cutoff, using its single reporting-zone snapshot. Include retained starts independently of matching task records if the owner approves the orphan-history contract. Keep the coverage explanation explicit. The current DAO reads the active slot or a known session ID. A read-only historical count would suffice for the retained metric without a migration or new data retention policy. No metric, DAO query or session behavior was changed in H-07.

**Owner disposition.** The owner formally closed V3-H. Native midnight and weekly rollover, richer Advanced Insights fixtures, large-count rendering at the tested settings, contextual Personality Engine integration and Activity Mode feasibility are closed for their verified scope. The initial timing and offscreen test failures remain informational. Phase 3 remains open for P3-01. Preserve UX-H-01 through UX-H-08 in V3-UX, English-only new copy as a localization observation, and full live TalkBack for Phase 6. Preserve historical coverage and unknown timestamps, existing dependency and lint advisories, historical upload provenance, upgrade floor, Quick Capture and widget residuals, and the V3-E, V3-A, V3-I and V4 boundaries.

### TSKR-V3-P3-01 · Phase 3 Integrated Acceptance

**PASS WITH OBSERVATIONS, owner-accepted.** No essential integrated blockers remain. The owner formally closed Phase 3. V3-F and V3-H remain closed. H-08 remains a separately authorized future enhancement.

H-07 was owner-accepted as PASS WITH OBSERVATIONS and V3-H was formally closed before integrated verification. The consolidated checkpoint `c2c120cc5843db973a6cc0513cd90221cedef80f` was pushed and independently verified on `origin/v3-development`. H-D13-A through H-D13-I are recorded above. H-08 remains a deferred Advanced Insights enhancement.

The Pixel_4 launcher hosted Next Up and Loose Ends simultaneously. A native Loose Ends capture increased the count from four to five and opened the exact unscheduled task through Review. First scheduling with reminders off reduced Loose Ends to four and moved the same task into Next Up. A native edit refreshed its displayed title. Completing from Next Up returned the widget to its scheduled control. Home, Task Library, Loose Ends and Insights agreed on four unscheduled commitments. Basic Insights showed one recorded completion and a distinct backlog of five, comprising four Loose Ends and one Scheduled. Reopening the exact task from Task Library returned it to Next Up, and deleting it while pending removed it again. Default widget privacy held. The fast-exiting bulk fixture left stale launcher views until a normal app mutation, matching the recorded F-05 test limitation. Completing the last unscheduled fixture through the live app then refreshed the actual widget to zero. Native stale-preview, secure tile, replacement and reboot evidence from F-05 and F-06 remains applicable to the unchanged code.

The new Room regression followed one canonical capture through first scheduling, snooze, exact rescheduling, Plan movement, Activity Mode, database reopening, completion, reopening, Work Period conversion and expiry, and deletion. It verified task and occurrence IDs, notes, checklist state, creation time, session ownership and absence of completion before the explicit action. It verified Plan progress and the shared report, including retained completion history after deleting a template and its removal after deleting the recorded occurrence. Basic, Advanced and Weekly Review preserve their accepted completion, cutoff, coverage and backlog contracts. Room remains at schema 22. No production changes were needed for these checks.

**Verification.** Twenty-one focused JVM checks and all 634 JVM tests passed. Pixel_4 API 35 passed 31 targeted regression executions (one new lifecycle test, 27 standard and three dark or compact), plus the native launcher scenarios. Dark 1.3× and compact 360 dp dark Arabic RTL at 1.6× covered Weekly Review bottom clearance and the Quick Capture keyboard and submit controls. Both debug APKs built. Debug lint matched the accepted diagnostic set exactly (0 errors, 51 warnings, 3 hints). Git whitespace checks passed. Emulator settings were restored and the test packages, widgets and synthetic data were removed. The H-07 native rollover and richer comparison evidence remains applicable. Existing migration and installed upgrade-floor evidence retain their original scope.

**Observations and next increment.** Preserve the native bulk-fixture timing and debug-ad row-position observations as informational. Preserve H-08 as deferred, historical reporting and timestamps, English-only new personality resources, UX-H-01 through UX-H-08 and the existing V3-UX inventory, future Personality Engine modernization, recurring Work Period investigation, full live TalkBack and direct audible alarms, compact RTL and exploratory compact-width observations, lint and dependency advisories, oldest installed upgrade floor, exact V2.2 provenance, V3-A, V3-I and V4. The owner approved the observation dispositions, retained widget refinements in V3-UX and authorized E-01 as a read-only feasibility assessment.

### TSKR-V3-E-01 · Gemini and Android AppFunctions feasibility

**PASS WITH OBSERVATIONS, owner-accepted.** Assessed 17 December 2026. Phase 3 is owner-closed. P3-01 checkpoint `c6b2749247723d5ff9d166b18bee6267fea45369` was pushed and independently verified on `origin/v3-development` before E-01. V3-F and V3-H remain closed, and H-08 remains deferred. The Phase 3 results are the historical baseline.

**Android platform and build fit.** Android 16 (API 36) introduced native AppFunctions. Jetpack also documents API 34–35 support on devices with the App Function extension library, subject to its non-profile requirement. Use `AppFunctionManager.getInstance` as the capability gate. The normal Quick Capture paths remain available on unsupported devices. AndroidX runtime, compiler and testing artifacts are stable at `1.0.0`. The `1.1.0-alpha01` release is optional. The integration guide's RC example is older than the release notes. The documented baseline is compile SDK 37 and AGP 9.1.0 or later, with target SDK 36 or later in Google's developer guidance. Tsk.R has one `:app` module, compile and target SDK 37, minimum SDK 26, AGP 9.3.1, Gradle 9.5.0, Kotlin 2.4.20, JVM/Java 17, Google Maven, KSP 2.3.12 and Room 2.8.4 with schema 22. The documented requirements fit at source level. Published artifact compatibility at minimum SDK 26, transitive dependency resolution, compiler coexistence with Room, and release R8 and bundle packaging remain future build checks. [Platform overview](https://developer.android.com/ai/appfunctions) · [Implementation guide](https://developer.android.com/ai/appfunctions/add-appfunctions) · [Release notes](https://developer.android.com/jetpack/androidx/releases/appfunctions) · [Runtime capability reference](https://developer.android.com/reference/androidx/appfunctions/AppFunctionManager) · [Developer guidance](https://developer.android.com/agents/skills/device-ai/appfunctions/skill)

The minimum proposed dependencies are `androidx.appfunctions:appfunctions:1.0.0` and the KSP processor `androidx.appfunctions:appfunctions-compiler:1.0.0`. `appfunctions-testing:1.0.0` is an optional test dependency. An annotated service entry point and typed declaration produce the concrete service and XML function metadata at build time. The manifest declares the generated exported service, system service action, metadata asset and protected `BIND_APP_FUNCTION_SERVICE` binding. The manager discovers metadata and dispatches typed arguments. Results and errors return through the execution API. Inspect generated assets, the merged manifest, and a minified build before proposing consumer R8 rules. Use a static declaration for the initial check. Advanced registration and access-level APIs can carry experimental opt-ins despite the stable artifact. [Implementation and verification guide](https://developer.android.com/ai/appfunctions/add-appfunctions) · [Access-level reference](https://developer.android.com/reference/androidx/appfunctions/AppFunctionAccessLevel)

**Gemini availability.** Google documents an Android MCP path within the Connected Apps developer preview. It requires preview access, a linked Play app, submitted app bundle, eligible personal Gmail testers and the exact submitted build on a supported Android device signed in to Gemini. Production distribution requires Play review and rollout, with country and language targeting tied to the Play listing. The console requires a category, public policy and terms links, and useful capability and prompt descriptions. Confirm the applicable category and whether a one-function pilot satisfies its preview requirements before registering it. Tsk.R preview enrollment, OEM and regional eligibility including Iceland, and live discovery and invocation are unverified. The native provider path requires no Tsk.R Gemini API key or remote MCP server. App Actions uses Google Assistant built-in intents and is a separate integration option requiring an owner decision. [Connected Console workflow](https://developer.android.com/ai/appfunctions/create-manage-connected-apps) · [Platform policy](https://developers.google.com/connected-apps/connected-apps-policy) · [Connected Apps Platform](https://developers.google.com/connected-apps) · [App Actions overview](https://developer.android.com/develop/devices/assistant/overview)

**Verified environment.** Existing Pixel_4 runs Android 15/API 35 with SDK extension values 13. It exposed neither the AppFunctions system command service nor the documented optional shared library `com.android.extensions.appfunctions`. `cmd app_function help` returned service unavailable. This image is a fallback test device. Later authorize a supported Android 16+ primary-user device or image with the service present for official shell discovery and synthetic execution, and an eligible signed-in device and matching submitted bundle for Gemini. The official testing agent can check platform workflows independently of Gemini. ADB exercises registration and execution and cannot establish the assistant's user-consent or routing behavior. [Jetpack compatibility manifest](https://raw.githubusercontent.com/androidx/androidx/androidx-main/appfunctions/appfunctions/src/main/AndroidManifest.xml) · [Official testing guide](https://developer.android.com/ai/appfunctions/add-appfunctions#verify-appfunction-integration)

**Trust and architecture.** Same-app execution is documented. Cross-app execution uses privileged platform permissions, and newer discovery APIs have separate permission paths. System authorization identifies a permitted caller class. It supplies no dependable Gemini-only identity or per-invocation user authorization. Android 17 removes reliable service callback package and signing fields. Narrower access levels gain native enforcement in 17.2. Earlier Jetpack enforcement is best effort and older framework queries may still expose indexed metadata. Keep task and account data out of metadata. Gemini documents Connected Apps controls and some lock-screen actions, with no verified Tsk.R-specific guarantee for unlock, foreground confirmation, revocation timing or off-device retention. Treat submitted arguments and results as potentially visible outside the device. Preview approval should require verified user consent and unlock behavior, a way to disable access, and an app-owned confirmation boundary before committing or disclosing data. If these are unavailable, return a safe unavailable result. Avoid logging task content and exclude notes, checklists, Plan details, Activity Mode history, Insights, backups and account information from the pilot. [Android execution API](https://developer.android.com/reference/android/app/appfunctions/AppFunctionManager) · [Caller identity reference](https://developer.android.com/reference/android/app/appfunctions/AppFunctionService) · [Access levels](https://developer.android.com/reference/androidx/appfunctions/AppFunctionAccessLevel) · [Gemini Connected Apps controls](https://support.google.com/gemini/answer/13695044) · [Lock-screen behavior](https://support.google.com/gemini/answer/14576209) · [Gemini privacy](https://support.google.com/gemini/answer/13594961)

Use the existing application-scoped Room access, `TaskEditor` transactions and `ReminderBloc` post-commit behavior. Room flows already update Library, Home and Insights. `ReminderBloc.captureTask` also refreshes Glance and reconciles the scheduler when applicable, so writing the task row alone is insufficient. Reuse this behavior without creating a UI ViewModel inside a service. Existing launcher, text share, protected tile and Glance routes enter the confirmed capture flow. The manifest exports the launcher and plain-text share activity, protects tile binding, and keeps alarm and notification action receivers internal. Existing exported receivers serve boot recovery and Next Up. Those entry points confer no assistant authorization. The app uses explicit construction and shared Room access, with no existing AppFunctions, billing or entitlement gate. Keep Free/Plus and account policy with V3-A and data ownership with V3-I.

| Candidate | Canonical boundary and proposed disposition |
|---|---|
| E-C01 · Title-only capture | Initial candidate. One bounded nonblank title enters the existing Quick Capture review. Commit by explicit unlocked confirmation through `TaskEditor.capture` and the existing post-commit behavior. Keep the approved unscheduled shape and no ordinary alarm. Return draft, saved, cancelled, rejected or unavailable as applicable. Reuse the app's request UUID for the same confirmed draft. Equal titles remain distinct. A transport retry with no stable key must not silently create another commitment. |
| E-C02 · Today's schedule | Defer read-only. Use canonical scheduled occurrences and Work Period projection with an explicit report-zone date boundary. Start with a bounded count if authorized. Titles and times require separate consent. No identity mutation or title matching. |
| E-C03 · Loose Ends | Defer read-only. Use `observePendingUnscheduledTasks` and a bounded count-only result first. Hidden-title privacy and repeatable snapshot reads remain intact. |
| E-C04 · Scheduled creation | Defer mutation. Use `TaskEditor.capture` with validated `QuickSchedule`, explicit local date, time, zone and reminder selections. Confirm resolution and DST behavior, preserve idempotency, and report saved task and alarm status accurately. |
| E-C05 · Reschedule | Defer mutation. Require exact active occurrence ID, explicit new date/time and confirmation. Reuse `ReminderBloc.rescheduleOccurrence`, preserve recurrence anchors and reject ambiguous, stale or Work Period-as-point requests. Snooze is a different operation. |
| E-C06 · Complete | Defer mutation. Require exact pending occurrence and confirmation. Reuse existing completion, recurrence, session-release and reporting effects. Replays must never act on a successor. |
| E-C07 · Delete | Exclude from early scope. Existing delete path distinguishes task and occurrence and retains eligible history. Any future external delete needs exact identity, an in-app destructive confirmation and an approved retry policy. |
| E-C08 · Activity Mode | Defer mutation. Use `ActivityLifecycle` with exact occurrence or session token and revision, and existing start, replacement and lifecycle checks. Confirm consequential replacement. No elapsed-time or history exposure. |
| E-C09 · Plan and Work Period data | Defer read-only. Use existing Plan and Work Period projections and stable IDs. Limit output to approved scope and fields after consent, excluding private names, notes and membership by default. |

All candidates require an authorized, enabled caller and the applicable app-side privacy and confirmation decision. Reject malformed, ambiguous, unsupported, stale or unauthorized requests without changing state. Gemini would parse a prompt, choose a function, supply typed arguments and present the structured result. Android indexes, authorizes and dispatches. Tsk.R validates, confirms and commits. “Add buy groceries to my Loose Ends” fits E-C01. “Call the electrician tomorrow” needs a time or an explicit capture-only choice. “What commitments do I have scheduled today?” needs E-C02 disclosure approval. “Remind me to finish my report at 4 PM” needs E-C04 and an explicit date, timezone and reminder confirmation. None was invoked in E-01.

**Proposed next increment.** E-02 should be a separately authorized compatibility check on a supported disposable target. Verify stable artifact resolution, generated metadata, protected service binding, unsupported-device fallback and deny/discovery coverage using synthetic data. Treat subsequent unlocked, app-confirmed Quick Capture as E-03. Gate Gemini preview and any further reads or mutations on enrollment, test eligibility, consent and privacy evidence. Owner decisions are required for the test target and preview enrollment, confirmation and replay policy, and any disclosure beyond the pilot. Defer Gemini rollout if access is unavailable. Preserve V3-A, V3-I, V3-UX and its widget and Insights register, H-08, Phase 6, V4, and recorded release observations.

**Verification scope.** Official research, repository and dependency inspection, read-only Pixel_4 probe, checkpoint and Git scope checks. E-01 ran no builds, tests or app functions. Production and test code, manifests, dependencies, SDK settings and Room 22 are unchanged.

#### Owner-approved V3-E contracts

The owner accepted E-01 and its observation dispositions. Platform capability and assistant eligibility retain separate verification gates. Pixel_4 remains the API 35 fallback and regression device. Gemini enrollment and Play submissions are deferred.

| Decision | Approved contract |
|---|---|
| E-D01 | AppFunctions is optional for core Tsk.R. |
| E-D02 | Unsupported devices retain existing Tsk.R functionality. |
| E-D03 | Use official Android caller authorization. |
| E-D04 | Reject unauthorized or unverifiable callers. |
| E-D05 | Start with title-only Quick Capture. |
| E-D06 | Open the existing capture review flow. |
| E-D07 | Save only after explicit confirmation while unlocked. |
| E-D08 | Cancellation, dismissal or failed confirmation creates no task. |
| E-D09 | Repeated confirmation of one draft cannot create duplicates. |
| E-D10 | Intentional separate captures may share a title. |
| E-D11 | Use canonical domain persistence. |
| E-D12 | Minimize results and distinguish prepared drafts from saved tasks. |
| E-D13 | No new backend, embedded LLM, Gemini API key or telemetry. |
| E-D14 | Gemini preview enrollment and Play submissions require separate authorization. |
| E-D15 | Reads, scheduling, destructive operations and Activity Mode need separate scope approval. |
| E-D16 · revised | Preserve Pixel_4 API 35. Use controlled Pixel 11 Pro testing. |
| E-D17 | Inspect physical-device compatibility read-only before installs. |
| E-D18 | Prefer a development package that coexists with production Tsk.R. |
| E-D19 | Production uninstall or data clearing requires separate explicit authorization. |
| E-D20 | Verify exact ADB identity and target the explicit serial. |
| E-D21 | Restrict destructive tests to the emulator. |
| E-D22 | Device-wide permissions, reboot, timezone and security changes need explicit approval. |
| E-D23 | Use synthetic data and leave unrelated apps and personal information alone. |
| E-D24 | Never root, unlock, flash or modify the physical device OS. |
| E-D25 | Report physical incompatibility without automatically provisioning another emulator. |

**Superseded E-D16.** The prior authorization allowed provisioning an additional Android 16+ emulator. The revised authorization replaces that test path with the controlled physical device.

**Approved sequence.** E-02 platform compatibility and security foundation, E-03 canonical title-only Quick Capture, E-04 invocation lifecycle and security verification, E-05 Gemini feasibility checkpoint, and E-06 integrated V3-E acceptance.

### TSKR-V3-E-02 · AppFunctions platform compatibility and security foundation

E-01 was owner-accepted as PASS WITH OBSERVATIONS. Its governance checkpoint `9f8823325f3def096f8227ec12189d23e1f3914a` was pushed and verified on `origin/v3-development` before E-02. The revised E-D16 and E-D17–E-D25 govern physical testing. The approved sequence and future-workstream boundaries remain in effect.

**Verdict.** PASS WITH OBSERVATIONS, owner-accepted. The compatibility, isolation, discovery, authorization, API 35 fallback and release packaging gates passed. The authorization result applies to the tested API 37 build. Older AppFunctions extension environments and Gemini discovery have no live evidence here. E-03 remains a separate authorization for canonical title-only Quick Capture with explicit unlocked confirmation. Preserve E-04 lifecycle and security coverage and the E-05 Gemini checkpoint. V3-E and Phase 4 remain open.

**Owner-approved observation dispositions.** OBS-E02-01 retains startup ANR monitoring. OBS-E02-02 requires fresh DEV installation with the final backup declarations and retains the backup lifecycle limitation. OBS-E02-03 carries the external assistant authorization gap to E-04/E-05. OBS-E02-04 requires actual release inclusion of the approved real function and exclusion of probes and test callers once interaction is feasible. Older AppFunctions extension environments and Gemini discovery remain unverified. Gemini enrollment and privacy assessment of off-device arguments and results remain separately scoped.

**Toolchain and isolation.** AndroidX AppFunctions runtime and compiler `1.0.0` remain stable. The repository's compile SDK 37, AGP 9.3.1 and KSP 2.3.12 resolved and built them in the debug variant with min SDK 26. KSP generated the probe service and metadata. The debug APK uses `com.brixavier.tskr.debug`, the Tsk.R DEV label and its own UID, sandbox, package-scoped provider authorities, launcher shortcut, reminders, notifications and widgets. Its manifest disables backup and excludes its data from device transfer. Debug uses the existing sample ad IDs. Release keeps its existing package, versions and signing configuration. [AndroidX versions](https://developer.android.com/jetpack/androidx/releases/appfunctions) · [Integration guide](https://developer.android.com/ai/appfunctions/add-appfunctions)

**Pixel 11 Pro.** Read-only inspection verified Android 17/API 37 and the native AppFunctions service. The probe installed alongside production under a distinct UID and the DEV activity cold-launched. The official package-filtered shell tool showed the indexed service and its `self` access level with compatibility enforcement. A focused same-UID test used the official manager and received the fixed synthetic response. A distinct permission-free app used the platform manager and received `ERROR_DENIED`. Shell discovery and same-UID execution cover different gates. Neither establishes assistant authorization. The probe touches no task data. The temporary caller, instrumentation and development packages were removed, and production remained present. No physical device settings or production task data were accessed or changed.

**Pixel_4 API 35.** After two startup ANRs prevented instrumentation, an isolated retry after Gradle finished installed both debug APKs, confirmed the capability manager was absent and cold-launched Tsk.R DEV. All 14 targeted Room, Compose and lifecycle regressions passed, covering canonical Quick Capture, scheduling and alarms, completion, Personal Insights and Weekly Review. Pixel Launcher hosted both debug widgets together. Loose Ends rendered four outstanding commitments and Next Up rendered the scheduled fixture. The synthetic records, widget instances and both isolated APKs were removed. No additional emulator was provisioned.

**Regression checks.** Twelve focused JVM checks passed within all 634 passing JVM tests. The first full run exposed an outdated assertion that expected the production package in debug. It now checks both variant identities. The first debug lint run flagged two API-level errors on the probe class. Its API 36 annotation corrected them. Room remains at 22. Both final debug APKs built. The final debug manifest explicitly disables legacy backup as well as modern backup. Its APK declaration was verified after the live tests. Final lint reported 0 errors, 50 warnings and 3 hints. Compared with the accepted diagnostic set, the Core KTX advisory moved from 1.19.1 to 1.20.0, a Play Services Ads 25.6.0 advisory appeared, and the two existing monochrome launcher-icon diagnostics were not reproduced. No dependencies or icons changed in response. Git whitespace checks passed.

**Release packaging.** Local unsigned release assembly completed with R8 and resource optimization using a temporary process-local Gradle override. APK inspection confirmed `com.brixavier.tskr`, version `2.2.0`/13, the existing tile and both widget receivers, and valid ZIP alignment. Its manifest, archive entries and DEX contained no probe, temporary caller or AppFunctions runtime. The unsigned APK stayed local.

**Future security boundary.** AppFunctions caller enforcement, user consent and canonical execution remain distinct. The probe explicitly uses the narrowest documented access level. AppFunctions documents cancellation and enabled state, and Android independently restricts background activity launches. E-03/E-04 retain explicit unlocked confirmation, cancellation, replay and revocation behavior, and result minimization. E-05 retains Gemini-specific discovery, enrollment and off-device handling. This work does not establish Gemini availability or a path for silent external task saves. [Caller access](https://developer.android.com/reference/androidx/appfunctions/AppFunctionAccessLevel) · [Execution and user controls](https://developer.android.com/reference/android/app/appfunctions/AppFunctionManager) · [Activity security](https://developer.android.com/guide/components/activities/secure-bal) · [Connected Apps](https://developer.android.com/ai/appfunctions/create-manage-connected-apps)

### TSKR-V3-E-03 · Canonical AppFunctions Quick Capture

E-02 was owner-accepted as PASS WITH OBSERVATIONS. Its consolidated checkpoint `732b5165748de63f540bd851495bbf60eb845304` was pushed and verified on `origin/v3-development` before E-03 implementation. OBS-E02-01 through OBS-E02-04 retain their approved dispositions.

**Interaction and results.** Android documents returning an explicit immutable activity PendingIntent to open an app screen. Stable AppFunctions 1.0.0 supports that result. The elicitation and retry protocol is a separate prerelease API. E-03 uses a one-shot PendingIntent to open the existing Compose Quick Capture sheet in a private activity. The calling app launches it with Android's normal foreground rules. Only `title: String` is declared. Canonical validation rejects blank titles and defines no separate character limit. The result carries the review action only. Opening the review creates no task. The activity can return a minimal Android activity result after save or dismissal, with no final save callback to the original AppFunctions invocation. [AppFunctions quality guidelines](https://developer.android.com/ai/appfunctions/quality-guidelines#parameter_and_return_value_design) · [Background launch rules](https://developer.android.com/guide/components/activities/secure-bal) · [AndroidX release notes](https://developer.android.com/jetpack/androidx/releases/appfunctions)

**Consent and canonical save.** The service uses the documented Android-trusted caller level with compatibility enforcement and a platform-protected binding. The non-exported review activity takes a one-use action with an application-generated draft identity. It uses the existing editable sheet without scheduling controls. Only Capture it submits. The foreground activity and Room transaction each recheck keyguard state. The retained draft allows one submission at a time, and its identity is reused as the canonical task ID under the existing transaction and uniqueness checks. Two separately confirmed drafts may share a title. A restored process without a live review closes the activity. An external retry is a new draft requiring its own confirmation. A database commit can precede activity acknowledgement, so a caller cannot infer save success from the preparation result. Room remains at schema 22.

**Pixel 11 Pro API 37.** The fresh DEV install used the final legacy and modern backup declarations and started with zero tasks. Its UID and provider authorities were distinct, and the production APK path was preserved. This closes the fresh-install portion of OBS-E02-02. Device-wide backup or restore was not exercised. Official discovery indexed the real function. Same-app invocation used the Jetpack manager under the DEV UID. Blank and missing arguments failed, and the metadata-aware builder rejected a wrong type. The verified foreground action opened the review with zero writes before confirmation. The first confirmed draft saved one unscheduled canonical task with no reminder tokens, Plan, Work Period, or Activity Mode session, and its token could not reopen it. A second distinct draft also saved in the combined attempt. A separate owner-assisted cancellation-only retry closed its draft with zero writes and consumed its token. The first instrumentation attempt failed in the Compose coroutine ServiceLoader before starting the workflow. The owner-assisted retry used Activity lifecycle observation. A separate permission-free app received `ERROR_DENIED`. Test fixtures, caller, DEV APK, and instrumentation APK were removed. The physical test establishes same-app execution only. External assistant and Gemini evidence remains open under OBS-E02-03 and E-04/E-05.

**Build and production isolation.** All 634 JVM tests passed, including 13 focused tests. Both debug APKs built. Local unsigned release assembly completed with R8 and resource optimization. The merged manifest and packaged DEX retained the production ID `com.brixavier.tskr` and version `2.2.0`/13, the platform-protected generated service, and a non-exported review activity. Packaged metadata exposed exactly the real title-only function with a PendingIntent result and Android-trusted access. The E-02 probe, temporary caller, and instrumentation were excluded. APK alignment passed and the unsigned artifact stayed local. This verifies the packaging portion of OBS-E02-04.

**Pixel_4 API 35.** The final isolated APK cold-launched with no app ANR in the emulator event log. This satisfies E-03 monitoring for OBS-E02-01. Fifteen targeted regression executions and three focused executions passed, with the transaction guard exercised in both runs. The API 35 manager was unavailable, and Android denied direct external access to the private activity. The local review test used the same handoff, retained the edited title across activity recreation, required Capture it, rejected launch-token replay and left no record upon cancellation. The guarded Room test wrote nothing when confirmation was disallowed. Concurrent attempts wrote one task and occurrence with no alarm state. Existing tests covered same-title independent captures, rollback, subsequent scheduling and identity, reminders, completion, and reporting.

**Reactive projections.** Home and Library Unscheduled showed the reviewed fixture. The Launcher briefly retained initial or prior views after the instrumentation processes stopped. After a normal in-app capture refreshed the native host, Loose Ends rendered both unscheduled fixtures and Next Up showed its empty state. Insights counted two current outstanding Loose Ends and zero scheduled or overdue commitments. Both debug APKs, final debug lint, and Git whitespace validation passed. Lint matched the E-02 diagnostics exactly at 0 errors, 50 warnings, and 3 hints. Emulator packages, temporary widget instances and their synthetic data were removed.

**Verdict.** PASS WITH OBSERVATIONS, owner-accepted. Native lock and unlock continuation, stale review and process-death handling, invocation cancellation, and authorization revocation are the bounded E-04 recommendations. The E-03 lock gate was verified at the transaction boundary using a denied confirmation fixture. A native locked-device continuation and durable invocation retry acknowledgement were not exercised. Gemini discovery, older AppFunctions extension environments, and the privacy review of off-device arguments and results remain open. V3-E and Phase 4 remain open.

**Owner-approved observation dispositions.** OBS-E03-01 retains Compose runner stability monitoring. OBS-E03-02 requires automatic reactive updates, including actual launcher rendering without a manual refresh. OBS-E03-03 requires owner-assisted native lock and unlock checks. OBS-E03-04 covers stale drafts, process death and recovery under the existing persistence contract. OBS-E03-05 limits revocation checks to supported, legitimate mechanisms. OBS-E03-06 preserves external assistant and Gemini verification for E-05 and distinguishes same-app evidence. OBS-E03-07 retains the device-wide backup and restore limitation. OBS-E03-08 retains the older AppFunctions extension compatibility limitation.

| ID | Approved lifecycle contract |
| --- | --- |
| E-D26 | A consumed launch token cannot reopen or recreate the same review. |
| E-D27 | Invalid or stale drafts cannot create commitments. |
| E-D28 | Unlocking does not confirm a draft. |
| E-D29 | Process restoration cannot automatically confirm a draft. |
| E-D30 | Lost result delivery cannot repeat a successful database commit. |
| E-D31 | Fail closed on reliable platform authorization revocation information. |
| E-D32 | External capture participates in existing reactive application updates. |
| E-D33 | Unverifiable invocation states cannot report successful creation. |

### TSKR-V3-E-04 · AppFunctions invocation lifecycle and security hardening

E-03 was owner-accepted as PASS WITH OBSERVATIONS. The consolidated checkpoint `45df1fb844f5ff2201efbbdebc4f57c9682c125c` was pushed and verified on `origin/v3-development` before E-04. E-D26 through E-D33 apply, alongside the earlier authorization and device boundaries.

**Review and persistence.** The private review validates canonical launch arguments and secures its window and sheet. Configuration recreation retains the live draft. A restored process without that live state closes the review. Save requires an explicit action in an interactive unlocked window. Supported devices also recheck the current app-function enabled state before confirmation. The canonical Room transaction checks the lock guard before inserts and again before commit, rolling back the task and occurrence together if it fails. Android keyguard state and SQLite commit remain separate system operations. The activity acknowledges only observed canonical success. The external result remains a preparation-only one-shot action. Reviewed saves enqueue the existing WorkManager widget refresh before review acknowledgement, outside the activity lifetime.

**Platform boundary.** Android consumes a one-shot PendingIntent on send and ignores sender-supplied changes to an immutable intent. These properties do not encode an expiry, caller revocation, or consent to save. An unopened token has no app-defined expiry. The stable AppFunctions API exposes cancellation for invocation and the app function's enabled state. It does not expose the original caller's current grant to a later recipient activity. The review gates on the app-function state where the supported runtime provides it. No custom authorization registry or durable invocation state was introduced. Preparation, Android activity acknowledgement and canonical persistence remain distinct. [PendingIntent semantics](https://developer.android.com/reference/android/app/PendingIntent) · [AppFunctions manager](https://developer.android.com/reference/android/app/appfunctions/AppFunctionManager) · [Keyguard state](https://developer.android.com/reference/android/app/KeyguardManager) · [Background activity launches](https://developer.android.com/guide/components/activities/secure-bal)

**Pixel 11 Pro API 37.** The fresh DEV install verified the package, provider authorities, separate UID, empty initial Room state and backup declarations. Official discovery indexed the one real function. A same-app call returned the preparation action. With the review open, the owner locked the phone and later unlocked normally. Room remained empty after lock and again after unlock. The same review resumed, and the owner's subsequent Capture it action created one unscheduled commitment. A second send of the consumed token failed. The synthetic task and the disposable caller were removed. The permission-free caller received `ERROR_DENIED`. This establishes the observed native lock-and-resume and same-app behavior. Caller-specific external assistant revocation and Gemini remain separately scoped.

**Native cancellation and disable.** Android returned no preparation result after the cancellation signal in the controlled attempt and the database stayed unchanged. Disabling the DEV function through its public app-owned API blocked new invocations. An already-issued token could still open the private review. The owner's Capture it tap was rejected and wrote nothing. The test restored the default function state. Two automated attempts verified the platform disable but could not locate the secure review's Save control. The owner-assisted retry observed the actual rejected review state and passed. The isolated packages were removed and the original production APK path was verified. No caller-specific revocation signal is exposed by the stable API to the activity after token delivery.

**Emulator process isolation.** Pixel_4 API 35 executed three intentional process deaths in the shared review path or an isolated file-backed Room fixture. Reopening after an open review had been backgrounded found no task. A death after both inserts and before commit rolled back both rows. After a death following commit and before acknowledgement, reopening recovered one unscheduled task and one occurrence with no alarm state. Retrying the same identity returned a conflict and preserved that occurrence. These checks do not establish AppFunctions-native process-death behavior on the physical device.

**Verification and packaging.** The 13 focused JVM checks and the final suite of 634 JVM tests passed. Both debug APKs built. Initial lint flagged a restricted Jetpack method for the function-state check. The public Android API replaced it. Final lint matched E-03 at 0 errors, 50 warnings and 3 hints. The unsigned R8 release retained `com.brixavier.tskr` at `2.2.0`/13. Actual metadata, manifest and DEX contained one title-only AppFunction and the protected service with its private review activity. The probe, disposable caller, instrumentation and fault fixtures were excluded. Room remains at schema 22.

**Automatic updates (OBS-E03-02 resolved).** On Pixel_4, the already-pinned Loose Ends widget rendered one outstanding commitment after the reviewed save, before the test acknowledged the launcher result. The normal reviewed path refreshed the launcher without an additional capture, forced restart, or manual refresh. Next Up stayed empty. Normal navigation showed the same fixture in Library Unscheduled, Home reported one outstanding commitment, and Personal Insights reported one current outstanding commitment. Ordinary deletion also automatically brought the rendered Loose Ends count back to zero. A first harness connection ended after a commit. The rerun first removed that synthetic record through the app and confirmed an empty launcher baseline.

**Shared lifecycle and fallback.** On Pixel_4 API 35 the AndroidX manager was unavailable and direct external access to the private review activity was denied. Four focused tests passed for that fallback, malformed and cancelled actions, independent immutable tokens, activity recreation, and review dismissal. The secure-keyguard test prepared a review before lock, attempted delivery with the device locked, found no focused review or persisted task, unlocked without saving, and rejected another send of the consumed action. The guest PIN was cleared and the original setting verified. The regression run passed 15 of 16 tests. Its ordinary Quick Capture lifecycle test timed out, a first isolated retry stopped at a startup ANR, and a warmed retry passed the unchanged test. The one app ANR remains a monitored test-environment observation. Three post-interruption persistence checks and the separate native launcher-host test passed. Synthetic emulator records, APKs, and widget bindings were removed.

**Verdict.** PASS WITH OBSERVATIONS, owner-accepted. The verified controls cover consent while unlocked, replay, cancellation, exactly-once canonical writes, and automatic updates in the authorized environments. Native AppFunctions lock and resume were exercised on Pixel 11 Pro, and locked delivery, recreation and process interruption were exercised on the shared emulator path. A single native run combining lock with configuration recreation and native supported-platform process death remain unverified. App-owned disable enforcement passed. Caller-specific revocation after handoff has no reliable exposed signal and remains open with external assistant verification. Preserve the earlier Compose test stability observation, device-wide backup and restore limitation, and older extension compatibility limitation. Recommend a separately authorized E-05 for Gemini discovery and supported invocation eligibility, enrollment and off-device privacy feasibility. V3-E and Phase 4 remain open.

**E-04 acceptance dispositions.** The owner accepted the recorded coverage and limitations. Keep the emulator startup and test-runner observations, the separate native lock and shared recovery evidence, and the unverified combined native recreation and native process-death cases. Preserve the caller-specific revocation limitation, external assistant verification, older extensions, and device-wide backup and restore as open. Automatic reactive updates and the app-owned disable gate retain their verified status.

### TSKR-V3-E-05 · Gemini integration eligibility, privacy and preview readiness

**PASS WITH OBSERVATIONS for the assessment.** The owner accepted E-04 as PASS WITH OBSERVATIONS. Its consolidated checkpoint `9bd5fc80d3a6f2c2e976f0a961eca63d750bb010` was pushed and independently verified on `origin/v3-development`. The owner confirms submitting the Google Connected Apps Platform production publishing waitlist application through Play Console for **Tsk.R: Task Reminders**, `com.brixavier.tskr`, as an independent developer in Productivity. The requested integration is Android MCP for the Gemini app, with canonical title-only Quick Capture and no hosted endpoint. Google's response is pending. Preview access, tester authorization, Gemini discovery, invocation and publishing approval remain unverified.

**Eligibility and capability gap.** Native indexing, a same-app invocation, denial of a permission-free caller, and reviewed persistence have E-02 through E-04 evidence. An authorized system assistant is a separate caller from the DEV app or the shell. Gemini on Android needs a submitted Android MCP connected-app version through the developer preview. Gemini web Developer Mode connects to HTTPS MCP servers and does not test native Android MCP. Google's sample testing agent and ADB can test the platform path without establishing Gemini eligibility. Android's public guide identifies Android 16+ AppFunctions support, API 37+ compile SDK and AGP 9.1+ for the documented implementation. The tested device is Pixel 11 Pro API 37. Pixel_4 API 35 remains the regression and unsupported-device target. Public availability depends on the Play listing's languages and country targeting plus Gemini eligibility. No independent country, language, tier, or account approval for this package was established. [Android overview](https://developer.android.com/ai/appfunctions) · [Android integration](https://developer.android.com/ai/appfunctions/add-appfunctions) · [Android MCP publishing guide](https://developer.android.com/ai/appfunctions/create-manage-connected-apps) · [Web Developer Mode](https://developers.google.com/connected-apps/mcp/dev-mode) · [Gemini mobile eligibility](https://support.google.com/gemini/answer/14579026?hl=en)

Google documents category-defined baselines and requires at least three distinct, truthful custom capability entries in addition to any defaults, plus at least three sample prompts. The public sources reviewed did not establish the Productivity defaults, a minimum number of Android functions, or mandatory read/write pairs. The minimum public capability count is a readiness gap for the single supported workflow. Several prompt phrasings can illustrate that workflow without supplying additional capabilities. Confirm the exact Productivity requirements with Google or the authorized Console before making the permanent category and link choices. If genuinely distinct capabilities are required, propose an owner-approved in-app outstanding-commitments review first, then a scheduling draft with explicit date, time and reminder review. Consider scheduled review or a minimal summary only if still needed, with separate approval for any read or disclosure. The existing human-readable function name, Kotlin KDoc, required `title: String` and immutable review result align with the published function guidelines. Verify tool translation, the required confirmation classification for any state-changing capability, and actual grounded agent behavior during preview. App-side unlocked confirmation remains mandatory. [Public app details](https://developer.android.com/ai/appfunctions/create-manage-connected-apps#step_2_provide_your_connected_app_details) · [Function guidelines](https://developer.android.com/ai/appfunctions/quality-guidelines) · [Connected Apps policy](https://developers.google.com/connected-apps/connected-apps-policy)

**Privacy review before publication.** A Gemini user's prompt can contain a task title and extra context. The registered function receives only the typed title. It validates the input and returns a one-use, immutable action carrying the draft to Tsk.R's private review activity. The result contains no task records or saved status. The app persists the final edited title and canonical unscheduled task and occurrence in Room only after explicit unlocked confirmation, without a reminder or Activity Mode session. The scoped app path has no task-content network or raw-title/token logging calls. Existing AdMob/UMP and Android backup settings are separate from this path. Review the connected flow for Google's advertising restriction, including the review handoff. The current repository privacy policy describes local task data and existing SDKs but does not cover the Gemini path. The owner should approve public privacy and terms URLs, data access, retention, deletion and disconnect help, the required confirmation treatment, and any Play Data Safety or disclosure updates before publication. Play's sharing review includes some on-device transfers to other apps. Google's handling of prompts, extracted title, response or associated metadata, retention and review for this specific integration remains unverified. App-owned disable enforcement was verified. Caller-specific revocation after a capability handoff remains open. Use synthetic prompts for eligibility and live preview checks. [Existing privacy policy](../PRIVACY_POLICY.md) · [Connected Apps policy](https://developers.google.com/connected-apps/connected-apps-policy) · [Gemini Privacy Hub](https://support.google.com/gemini/answer/13594961?hl=en) · [Play Data Safety](https://support.google.com/googleplay/android-developer/answer/10787469)

**Owner checklist after access and separate authorization**

1. Confirm Google granted developer preview access for the correct developer account. Verify connected-app and Play release permissions, have the account owner or administrator review the Connected Apps terms, and confirm Productivity's baseline. Approve the display name, category, Android MCP connection type, and link to the existing `com.brixavier.tskr` Play app in the same account. Google documents one such link per Play app and treats the category, connection type and selected Play app as fixed.
2. Save the public card before any upload. Prepare the icon, short description, honest capabilities, prompts, and public privacy and terms links. For the authorized native test, use the production application ID and signing lineage through the normal upload-key process. Select a higher unused Play version code after checking all tracks. Code 13 remains the preserved 2.2.0 baseline. The isolated debug package and existing unsigned APK are local verification artifacts.
3. Upload the signed AAB to the approved test track. Verify detected function count, version code, language and country targeting, and automated checks. Submit the connected-app version for testing and verify it is available to testers. Use matching eligible Gmail accounts on the Connected Apps and Play test lists. Install the exact submitted package and version and sign in to Gemini on a supported Android phone or tablet with the same tester account. Approve any upgrade of the test device's installed production app separately.
4. Run the native scenarios below. Once approval for production rollout is given, submit the linked Play production release and connected-app version for review together, and verify publication and actual targeting after rollout. [Google's Android MCP workflow](https://developer.android.com/ai/appfunctions/create-manage-connected-apps) · [Versioning](https://developer.android.com/studio/publish/versioning) · [App signing](https://developer.android.com/studio/publish/app-signing)

**Future native acceptance.** With the final connected-app name substituted, use synthetic prompts such as `@Tsk.R Prepare a task called Buy groceries`, `@Tsk.R Open Quick Capture for Review project notes`, and `Add Sort sample receipts to Tsk.R`. Verify explicit discovery and natural-language selection, title transfer and editing, zero writes before confirmation, one unscheduled occurrence after explicit unlocked confirmation, independently initiated same-title drafts, cancellation and consumed-token replay. Verify consistent Home, Library Unscheduled, Loose Ends and Insights updates, unchanged Next Up, and no alarm registration. Confirm what Gemini tells the user before save and after dismissal, and check any observable privacy and revocation behavior within the approved test scope.

**Verification and next decision.** E-05 reviewed public sources, the checked-in capture path, existing unsigned release metadata, canonical governance and Git scope. The standalone Master Implementation Directive file was unavailable in this session. The applicable V3-E requirements were checked in the canonical roadmap. No new build, device test, or Play/Connected Console action was needed. Room stays at 22. The V2.2 tag and maintenance branch still resolve to the preserved baseline. Exact Play upload provenance remains open. Keep E-06 and V3-E external acceptance open while Google access, Productivity requirements, and privacy approval are pending. Propose a separately authorized **V3-I local backup and recovery foundation inspection** meanwhile, scoped to the Room 22 data inventory, portable format and restore invariants, and existing backup gaps. Preserve V3-A, provider economics, H-08, Personality Engine, Insights, V3-UX, widgets, live TalkBack, and release-readiness decisions. No next increment has started.

**E-05 owner acceptance.** The owner accepted E-05 as PASS WITH OBSERVATIONS and approved the recorded dispositions. Keep V3-E open pending Google preview access and authorize I-01 as a separate local backup and recovery assessment.

## V3-I · Backup, Recovery and Data Ownership

### TSKR-V3-I-01 · Local backup and recovery technical foundation assessment

**Verdict · PASS WITH OBSERVATIONS for the assessment, pending owner review.** E-05 was owner-accepted as PASS WITH OBSERVATIONS. Roadmap-only checkpoint `8d69cdca9610a9337603a80b6ab1aa83bd93538b` was pushed and independently verified on `origin/v3-development`, directly after E-04 `9bd5fc80d3a6f2c2e976f0a961eca63d750bb010`. V3-E remains open pending Google's preview access and external verification. The approved local-first, optional-account direction and existing V3-I requirements govern this assessment. The proposals below require their own approval. Local backup is a user-held snapshot, cloud backup is a retained off-device snapshot, and synchronization exchanges ongoing record changes.

#### Verified repository and platform configuration

- Checked `v3-development`, application IDs `com.brixavier.tskr` and `com.brixavier.tskr.debug`, version 2.2.0 (13), Room 22 in AGENTS.md, `ReminderDatabase.kt` and the exported schema. Existing APK metadata corroborates the package and version. Release signing is configured separately from debug. The V2 maintenance ref and dereferenced tag remain `8a18c09491e0606016dd179e2ec26c0380178272`. Existing artifacts do not establish the exact Play upload provenance.
- Main source and the existing merged release manifest enable Android backup without custom cloud or transfer rules, a custom backup agent, or a destination-side restore contract. The Android defaults make databases (including `reminder_database` and its alarm/session tables), shared preferences, eligible app files (including file-backed preferences where present), and app-specific external files eligible. Cache, code cache, and no-backup directories are excluded by default. Cloud Auto Backup depends on device, account, transport, backup conditions and the 25 MB quota. Device-to-device behavior varies by Android version and manufacturer. Debug is isolated and sets `allowBackup=false`, `fullBackupContent=false` and explicit cloud and transfer exclusions for the app domains in its rules. These are configuration findings. Physical backup contents, restore success and debug exclusion on actual transports remain unverified. [Android Auto Backup](https://developer.android.com/identity/data/autobackup)
- The nine Room tables use DAO transactions and a singleton database with explicit 6→22 migrations. Schedule guards and alarm invalidation triggers are installed in code and covered by migrations or database creation. `TaskEditor` and DAO transactions own canonical writes. `ReminderBloc` coordinates application-side updates and Room flows. Scheduler reconciliation and Glance refresh are post-write effects. A consistent multi-table read already has a precedent in `ReadPersonalInsights`. Plan note serialization handles rich text within Room. No app-owned portable task export/import, account/authentication, sync, billing/entitlement store, or app-owned Android Keystore path was found. External capture may spill draft text into internal cache. AppFunctions uses a transient review handoff and one-shot capability. Confirmed saves become ordinary Room records.

| Data | Proposed portable treatment |
| --- | --- |
| Tasks and exact occurrences | Preserve both IDs, nullable task/Plan links including valid historical orphans, titles, notes, priority, status, reminder choices, checklist template and occurrence progress, and genuine nullable creation/completion timestamps. Preserve the stored local date/time pair or both null for Loose Ends. Preserve edits to exact occurrence schedules, snooze deadline/count, recurrence rules and anchors, nominal dates and legacy cutoff. Equal titles are independent records. |
| Plans, sections and steps | Preserve IDs, ordering, timestamps, membership on both record types, status and metadata, rich-text content including supported legacy representations, and step/checklist progress. Plan notes and steps cascade on Plan deletion. Task/occurrence Plan links and occurrence template links can be null after parent deletion. |
| Work Periods | Preserve exact occurrence link, range kind and local start/end, plus start/check-in/end configuration. The two dependent tables cascade by occurrence. Re-resolve derived instants on the destination under the explicit destination time-zone policy. Preserve applicable user snoozes even when represented in the ledger. |
| Activity Mode | Preserve ended session IDs, opaque occurrence links, genuine times and outcome. Deliberately retained IDs can outlive the occurrence. Handle an imported active session under an approved contract. Exclude device uptime/boot counters and runtime handles. |
| Alarm state | Rebuild generations, registration and reconciliation state. The ledger carries template and Work Period snooze deadlines and claimed/published or skipped state, so approve which user-relevant semantics and delivery suppressions need portable representation before dropping runtime fields. |
| Preferences, personality and widgets | Allowlist portable preferences such as theme after approval. Device sound URIs need destination validation and default fallback. OS permissions and channels remain device-local. Keep review/onboarding prompts and transient message rotation out. The persisted streak preference is conditional until its semantics and reconstruction coverage are agreed. Recalculate widget projections. Reconfigure per-instance Glance settings and preserve hidden-title defaults, independent of source launcher IDs. |
| Personal Insights and Weekly Review | Recompute using retained canonical dates and state under approved report rules. Keep unknown timestamps unknown. No separate totals, synthetic completion events, or H-08 implementation. |
| Transient and sensitive runtime data | Exclude drafts and AppFunctions action/replay capabilities, local URI grants, device IDs, debug fixtures, caches, scheduler tokens, notification handles, secrets, auth/session and signing material, private keys, ad identifiers used as secrets, and local purchase assertions. Future entitlement must be independently revalidated and must preserve data recovery. |

#### Portable format and restore proposal

| Approach | Assessment |
| --- | --- |
| Consistent SQLite snapshot | Can preserve exact rows and relationships if produced through a supported consistent SQLite snapshot mechanism or a correctly quiesced and checkpointed database. A standalone copy of a live main file can miss committed WAL data. WAL/SHM are runtime concerns. Physical snapshots couple restore to database/Room migrations and include runtime state unless filtered. They also need separate validation, portability and encryption handling. Suitable for an internal recovery technique only after verification. [SQLite Backup API](https://sqlite.org/backup.html) · [SQLite WAL](https://www.sqlite.org/wal.html) |
| Versioned logical export | One transactional read yields named typed records and exact IDs without exposing database internals. Independent format migrations, explicit nulls and relationship validation suit future Android versions and cloud storage. A single structured stream is simpler, but format-level integrity, truncation detection and size limits still need explicit design. |
| Versioned archive with logical records | Preferred. A small envelope can carry format version, capture time, record counts and integrity metadata with logical payloads. Compression can reduce text size if measurements justify it. Use bounded named entries or a single bounded payload. Adds container validation and optional encryption/KDF complexity, while allowing local files and future cloud snapshots to share the same contract. Filename extension and exact representation stay open. |

- Create a private staged export from one Room snapshot. Include only allowlisted preferences and document their consistency boundary. Close and validate staging before publishing via SAF `ACTION_CREATE_DOCUMENT` and `ContentResolver`. Use provider-safe finalization when supported. A provider can expose a partial file after interruption. Preserve earlier good backups, mark failure explicitly, and require reopen/validation before asserting success where the provider permits it. Read with `ACTION_OPEN_DOCUMENT` into bounded private staging. No broad storage permission is needed. Clean temporary sensitive files after completion or recovery. [Android Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files)
- Validate and migrate before writes. Check supported version, integrity, record counts and lengths, dates, enums, exact IDs, allowed orphans, schedule invariants, format relationships, and available space. Reject duplicates within the archive, ambiguous IDs, unsupported future versions, incomplete payloads and invalid relationships. Bound archive and expanded bytes, entries, depth, compression and strings before allocation. Reject unexpected or traversal paths and avoid arbitrary filesystem extraction. Report the error with current data intact.
- Sequence fresh-install restore first, then confirmed replacement only with owner approval. Preview effects and require a verified safety backup before clearing any live data. Recheck data has not changed since preview, pause writers and scheduler effects, and apply canonical rows in one Room transaction with FK checks. Crash or cancellation before commit keeps old records. Resume fenced post-commit recovery idempotently and show pending recovery when applicable. Apply any allowlisted non-Room preferences after commit under a documented recoverable contract. Reopening/importing the same backup must preserve IDs and counts. Defer merge and its delete-versus-update, conflict and retention policies.
- Files can expose private titles, notes, commitments and histories. A checksum detects accidental corruption. Authenticated encryption also protects against tampering and disclosure. Consider a portable password or recovery key wrapping the backup under a reviewed key derivation and authenticated encryption design, with clear loss/recovery behavior and no secret payload logging. Keystore can protect a device's local keys but does not provide cross-device key recovery. Owner approval is required for plaintext export, local defaults and optionality, portable recovery credentials, and whether cloud snapshots require client-side encryption. [Android Keystore](https://developer.android.com/privacy-and-security/keystore)

#### Scheduler and Activity Mode contracts to approve

- Foreground recovery and BootReceiver already request reconciliation for startup, boot, time/time-zone changes, package replacement and exact-alarm permission changes as applicable. Schedule guards and ledger triggers keep state aligned with transactions. Current alarm delivery checks owner, purpose, generation, state and deadline. The restore boundary should fence existing alarms, notifications, workers and stale actions, produce fresh generations, re-resolve Work Periods and respect destination timezone, wall clock and notification/exact-alarm permissions. Reuse accepted elapsed-stage rules without adding catch-up. Verify eligible future due/advance/snooze and Work Period stages, acknowledged/skipped delivery suppression, and completed/deleted/unscheduled exclusions. Preserve recurrence anchors and persisted exact occurrences without generating new history. Rebuild widgets and runtime registrations after commit. Prove retry and reboot convergence and avoid duplicate delivery on pre- and post-restore retries. Keeping two devices active requires a separate reminder ownership policy even with perfect local recovery.
- Room enforces one active row via the unique nullable active slot. Current recovery uses elapsed realtime only when the recorded boot count matches, then uses the epoch deadline. Boot count equality across devices has no evidentiary value. Recommend leaving an imported session inactive unless the user explicitly resumes under an approved rule. Evaluate keeping an interrupted snapshot versus explicitly ending it with an approved truthful outcome. Never infer task completion or emit a duplicate overdue check. If resume is approved, verify exact occurrence eligibility and destination active-slot ownership, rebase only a valid timer and handle elapsed deadlines explicitly before scheduling one check.

#### Cloud feasibility and economics

| Candidate | Role, tradeoffs and public limits |
| --- | --- |
| Local only, defer provider | Recommended first. SAF can use local destinations and optional user-selected document providers while the core path remains offline and account-free. Zero developer cloud cost. User manages files and off-device copies. |
| Google Drive app data | Good candidate for optional snapshots in a user's Google account via OAuth `drive.appdata`. App-specific hidden data, separate from Android Auto Backup. Users can remove it, and it needs quota/backoff handling, retention/deletion UX and a separate export. Consumer storage is shared, Drive API quotas apply, and Google's quotas page flags future billing details. Android integration needs an OAuth client and consent configuration. Snapshot storage offers no record-change feed for Tsk.R conflict semantics. [App data](https://developers.google.com/workspace/drive/api/guides/appdata) · [API quotas](https://developers.google.com/workspace/drive/api/guides/quotas) · [Google storage](https://support.google.com/drive/answer/9312312) |
| Firebase | Cloud Storage for immutable snapshots requires Blaze billing even when usage falls within its eligible US-region free allowance. Android SDK, Firebase Auth and per-owner rules are available. Firestore is a separate sync candidate with Android offline caching, billed document/index operations and bandwidth. Default conflict behavior cannot substitute for explicit Room-domain conflicts. One free Firestore database gets 1 GiB storage, 50k reads and 20k writes/deletes each per day, and 10 GiB monthly outbound. Managed Firestore backups/restores are billed separately. Document structure and Rules create migration work if the provider changes. [Storage billing](https://firebase.google.com/docs/storage/faqs-storage-changes-announced-sept-2024) · [Cloud Storage pricing](https://cloud.google.com/storage/pricing) · [Storage rules](https://firebase.google.com/docs/storage/security) · [Firestore pricing](https://firebase.google.com/docs/firestore/pricing) · [Android offline](https://firebase.google.com/docs/firestore/manage-data/enable-offline) |
| Supabase | Auth, private object storage and Postgres per-owner RLS, with an Android Kotlin route. Suits relational sync and vendor portability. Room offline queues, conflict handling and tenant/deletion tests remain app responsibilities. Free includes 1 GB files, 500 MB database, 5 GB uncached egress and 50k MAU with inactivity pausing. Pro starts at USD $25/month with usage limits and paid-card billing. Compare backups, monitoring, storage/egress and compute separately. [Pricing](https://supabase.com/pricing) · [Kotlin](https://supabase.com/docs/guides/getting-started/quickstarts/kotlin) · [RLS](https://supabase.com/docs/guides/database/postgres/row-level-security) · [Billing](https://supabase.com/docs/guides/platform/billing-faq) |
| S3-compatible storage, Cloudflare R2 example | Portable object API for snapshots. Needs separate trusted auth/signing, per-account isolation, monitoring, retention, deletion and a database for sync. Android should use narrowly scoped access for its account and never bundle service credentials. R2 requires subscription checkout. Standard includes 10 GB-month, 1M Class A and 10M Class B operations monthly, with free direct egress. Published Standard storage is USD $0.0185/GB-month for new pay-as-you-go subscriptions from January 2027. [R2 pricing](https://developers.cloudflare.com/r2/pricing/) · [Checkout](https://developers.cloudflare.com/r2/get-started/) · [Data location](https://developers.cloudflare.com/r2/reference/data-location/) |

Hypothetical monthly scale for 100 / 1,000 / 10,000 active users. Assume one 1 MB snapshot per week, four retained, 30-day illustrative month, one full download per user per month, one list per upload and steady retention. Expect about 0.4 / 4 / 40 GB held and 0.1 / 1 / 10 GB downloaded. Roughly 400 / 4,000 / 40,000 uploads plus the same number of lists and deletes remain below R2 Standard operation allowances in this example. R2 snapshot storage is about $0 / $0 / $0.56 monthly at the published incoming rate, excluding the auth/API, logging, tax and recovery infrastructure. Supabase file storage reaches its Free limit before the middle case. Firebase storage size fits its eligible US allowance at the first two scales, but requests, region and Blaze billing still matter. Drive consumes storage on each user's account and has project/user API limits.

For sync, assume 15 reads and 5 writes daily per active user after any batching. That gives 1.5k / 15k / 150k reads and 0.5k / 5k / 50k writes daily. At the example Firestore rates of $0.06 / 100k reads and $0.18 / 100k writes above free daily quotas, the illustrative operation-only charge is $0 / $0 / $3.42 monthly. Real cost includes retained records and indexes, listener reconnects, retries, egress, deletions, security-rule reads, auth, hosting and monitoring. These figures are scenarios and exclude taxes and currency conversion. A budget alert alone does not limit traffic or spend. [Firestore billing example](https://firebase.google.com/docs/firestore/billing-example)

Regional and economic gate for I-06. Firestore lists Johannesburg and international regions. Supabase lists regions in Europe, the Americas and Asia-Pacific. R2 publishes automatic placement and jurisdiction options. Drive depends on Google account availability and quotas. Service eligibility, OAuth consent and distribution, billing address and accepted payment methods for a Sierra Leone operator, real latency from Sierra Leone and target markets, privacy/data residency, data export/deletion and pricing at launch remain unverified. Compare usage caps, abuse protection, retention costs and support/operating time against actual subscription economics before committing. [Firestore locations](https://firebase.google.com/docs/firestore/locations) · [Supabase regions](https://supabase.com/docs/guides/platform/regions) · [Google Cloud Billing](https://cloud.google.com/billing/docs/how-to/create-billing-account)

#### Ownership, synchronization and product decisions

Keep first launch, tasks, reminders, Activity Mode, Plans, Work Periods, Quick Capture, local Insights and Weekly Review offline. Propose explicit opt-in and an import/adoption preview before attaching an unbound local workspace to an account. On a new install offer the approved recovery choice. If local and cloud data both exist, require an explicit keep-separate, restore/replace or later approved merge decision. Scope database views, workers, caches, queued operations, widgets and credentials by authenticated owner before enabling switching. Sign-out stops cloud activity and must show what local copy will be retained or explicitly removed. Account deletion needs re-authentication, verified cloud deletion including versioned snapshots under approved retention, revocation and a restore/resync fence, with an explicit local-retention choice. Authorization should bind an immutable account identity to all server operations.

UUID-backed task, occurrence, Plan, section, step and session IDs support identity preservation, including legacy string IDs, but UUIDs alone cannot identify two devices' independently generated next occurrence for the same recurring series. Task creation is sometimes unknown, general modification/revision fields are absent, and existing Activity Mode revision and alarm generation are local safeguards. Hard deletes and relationship updates currently have no sync tombstone or change feed. Future contracts need owner-scoped transaction boundaries, server versions/change cursors, atomic local outbox, idempotent operations and incremental processing, tombstone/retention and reset rules, and explicit conflict policies for edits, completion, delete, recurrence and Plan/checklist changes. Handle clock skew without wall-clock last-write-wins. Establish a recurrence instance identity or regenerator rule. Decide how reminder ownership and transfer avoid duplicate or missed alarms across offline devices. Cross-device Activity Mode needs an explicit ownership/lease and offline policy before claiming one global active session. None of this requires a schema change during I-01.

- **I-D01 · PROPOSED.** Approve the portable record set and independent archive version. Decide encryption defaults, key recovery, export limits and preference allowlist.
- **I-D02 · PROPOSED.** Approve fresh-install restore first and confirm/safety-backup requirements for any later replacement. Decide repeated import, unsupported versions and data removal, and defer merge until its conflict rules are approved.
- **I-D03 · PROPOSED.** Approve destination zone policy, snooze and delivery suppression semantics, active-session handling, and production Auto Backup/device-transfer rule and validation scope.
- **I-D04 · PROPOSED FOR I-06.** Approve account adoption, switching/sign-out, deletion and retention contracts, provider, region, privacy posture, cost budget and safeguards before provisioning. Choose synchronization conflict and offline ownership policy before I-08.
- **I-D05 · PROPOSED WITH V3-A.** Core offline and portable recovery in Free, automated cloud snapshots/history and sync as potential Plus benefits. Advanced Insights remains under V3-A. Decide pricing and limits with real operating costs. Keep user data export and local recovery independent of a local entitlement assertion; revalidate paid ownership through the future entitlement architecture.

Future UI belongs under Settings → Backup & Recovery, with backup status, Create local backup, Restore from backup, optional Cloud backup, optional Synchronization, and Account management where applicable. Show last verifiable success and pending or failed operations honestly. Explain consequences before replacement, with Material 3 Expressive, light/dark, accessible and RTL behavior. Retain the collaborative V3-UX review and existing widget refinements.

#### Next increments and verification

I-02 is a bounded contract/design increment after owner authorization. Define the portable schema and supported version policy, allowlist, testable validation limits, privacy/key recovery and failure behavior, safe restore preconditions, scheduler and active-session semantics, and an acceptance matrix built around synthetic fixtures. Exit with owner dispositions on I-D01 through I-D03 or explicit blockers. No app UI, export or restore implementation, provider enrollment or Room migration in I-02. I-03 implements local export after that contract. I-04 implements transactional fresh-install restore and gates replacement on approval and proven rollback/recovery. I-05 implements Backup & Recovery UI. I-06 assesses account architecture and provider costs with V3-A. I-07 handles optional cloud snapshots after approval. I-08 handles separately approved conflict and ownership contracts before sync implementation. I-09 is integrated backup and recovery acceptance, including authorized device-to-device testing. Portable recovery acceptance can happen before account/provider decisions.

- **I-O01 · OPEN.** Physical Android cloud backup and device-to-device restore, destination alarm/session fences, provider finalization and portable validation remain unverified. I-01 used source, exported schema, current local artifact metadata, existing accepted evidence, official documentation and Git checks. No build, migrations, device probes or actual data export was needed.
- **I-O02 · OPEN.** The standalone Master Implementation Directive was unavailable. The applicable requirements, Phase 5 dependencies and approved dispositions were checked in this roadmap. Sierra Leone provider/billing eligibility remains unverified.
- **I-O03 · RETAINED.** Preserve V3-E preview dependency, AppFunctions security, Basic/Advanced Insights and Weekly Review, H-08, Personality Engine, V3-A and AdMob boundaries, V3-UX and widget refinements, full live TalkBack, compact layout observations, direct audible alarm checks, installed upgrade floor, dependency advisories, exact Play upload provenance and release readiness. No I-02 or production implementation started.

**I-01 owner acceptance.** The owner accepted I-01 as PASS WITH OBSERVATIONS and approved its observation dispositions. I-D01 approves a versioned logical .tskrbackup archive and portable passphrase-based authenticated encryption subject to validation, with no escrow. I-D02 approves local-first, confirmed fresh-install recovery first, separately authorized replacement with a verified safety backup and explicit confirmation, and deferred merge. I-D03 approves interruption-based active-session recovery, canonical alarm reconstruction and acknowledged-delivery protection. Destination reconciliation details remain for the restore increment. I-D04 retains Google Drive as a candidate and leaves provider choice open. The updated I-02 authorization includes the archive foundation and synthetic tests.

### TSKR-V3-I-02 · Portable archive, encryption and validation foundation

**Accepted baseline.** I-01 roadmap-only checkpoint `3d7ac6d6be93db61e71034bd9b79d563fe32a3c9` was pushed and independently verified on `origin/v3-development`. The accepted baseline is Room 22, package `com.brixavier.tskr` / isolated debug `com.brixavier.tskr.debug`, version 2.2.0 (13). Standalone directive availability and V3-E preview observations carry forward.

**I-D01 implementation.** `.tskrbackup` v1 has a fixed 48-byte big-endian envelope. In order it stores eight ASCII bytes `TSKRBAK!`, a two-byte version (1), one-byte AEAD and KDF identifiers (both 1), a four-byte iteration count, a 16-byte salt, a 12-byte nonce, and a four-byte authenticated ciphertext length including its 16-byte tag. The complete header is GCM associated data. The body is AES-256-GCM ciphertext followed by its tag. Android/JVM platform JCA provides the cipher and PBKDF2-HMAC-SHA-256, available at minSdk 26. V1 accepts exactly 600,000 iterations, 256 derived bits, and the fixed salt/nonce/tag sizes. The salt and nonce are independently generated with `SecureRandom` for each archive. PBKDF2 uses UTF-8 passphrase content without normalization or trimming, limited to 1–1,024 UTF-16 code units and valid Unicode. Argon2id offers memory-hard derivation but would require an additional vetted dependency here. This foundation neither persists the passphrase nor adds a recovery key. Passphrase strength guidance belongs in the future export flow. A lost passphrase can make the archive unrecoverable. [Android cryptography](https://developer.android.com/privacy-and-security/cryptography) · [Android KDF support](https://developer.android.com/reference/javax/crypto/SecretKeyFactory) · [NIST GCM](https://csrc.nist.gov/pubs/sp/800/38/d/final) · [NIST password derivation](https://csrc.nist.gov/pubs/sp/800/132/final) · [OWASP work factors](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)

**Logical payload v1.** The encrypted payload stores a separate four-byte layout version, source app version string, four-byte source Room schema, eight-byte creation time in epoch milliseconds, and nine positional collections in the order defined by `BackupPayloadCodec`. Each collection starts with a four-byte count. Integers and timestamps are signed 32- and 64-bit big-endian. Strings are strict UTF-8 with a four-byte byte count. Flags and presence markers are one byte, 0 or 1. V1 rejects unsupported versions and trailing bytes. There are no entries, decompression, arbitrary paths, recursive records or dynamic fields. Limits are 8 MiB plaintext and 8 MiB plus 64 bytes for the full envelope/archive, 20,000 records per collection, 40,000 total and 256 KiB per string. Input is read to its declared bounded length, then exact EOF is checked before key derivation. Authentication must succeed before decoding. Shared typed errors cover format/version/algorithms, authentication, corruption, limits, logical shapes, duplicates, relationships, unsupported domain state, I/O and cryptography. Authentication failure does not identify whether the passphrase or archive changed. Limit violations fail without truncation.

**Record and recovery scope.** The typed portable DTOs preserve tasks, exact occurrences, recurrence and effective schedules, nullable timestamps, Plans, note content, Plan steps, embedded checklist state, Work Period bounds and local reminder configurations, and source Activity Mode history. Explicit null references and opaque ended-session references preserve legitimate legacy histories. A Work Period may retain inactive point fields from conversion. Destination zone/clock resolution, widget projections, device permissions, alarm registrations, delivery generations and reporting totals remain derived or device-local. V1 includes no preferences, credentials, device-bound runtime handles, temporary drafts, analytics totals or entitlement assertions.

**I-D02 and I-D03 follow-through.** Alarm recovery rows describe logical owner/stage and claimed, published or skipped state. Published indicates a known post attempt recorded as published and does not independently prove the user read it. The row can carry an applicable ledger-only snooze deadline for template or Work Period scheduling. Occurrence snoozes live on the occurrence. The future exporter must project valid current ledger semantics and exclude obsolete owner generations. The future restore must create fresh local generations without replaying published/skipped deliveries, handle claimed-but-unpublished state under existing delivery policies, preserve eligible snoozes and reconcile against destination settings. Restore nonterminal timed, untimed and CHECK_DUE sessions as interrupted, with no timer resumption or task completion. V1 preserves the source state and excludes boot or elapsed realtime values. Room 22 has no dedicated interruption outcome. I-04 must approve a truthful existing outcome mapping or separately authorize a persistence change before writing sessions. Initial restore targets an empty database with explicit confirmation and one transaction after validation. Replacement requires separate authorization and a verified safety backup. Merge stays deferred.

**Verification.** **PASS WITH OBSERVATIONS for I-02, pending owner acceptance.** The first focused JVM run found the encoder could accept multibyte text above the reader's byte cap. After enforcing the same UTF-8 byte limit, all 11 focused tests and all 645 full-suite JVM tests passed with no failures or skips. The existing Pixel_4 API 35 emulator passed one Android provider test using an independently calculated UTF-8 PBKDF2 vector and an encrypted empty-archive round trip. Test packages were removed and the emulator returned to its initial stopped state. API 26 support was checked against Android documentation and was not exercised on a device. Both debug APKs built. Offline lint reported zero errors, 34 warnings and three hints. With dependency metadata enabled, it reported zero errors, 50 warnings and three hints, exactly matching the accepted baseline by diagnostic ID, severity, message and source path. The 16 advisories omitted offline were GradleDependency. Debug checks used synthetic release-configuration placeholders. Git scope and whitespace checks passed. The archive package has no Room, scheduler or platform-write entry point. Only synthetic records were used.

**I-O01 · PARTIALLY VERIFIED.** Synthetic format validation is covered in this increment. Real database export, transactional import, portable restore, platform transfer and destination alarm/session fencing remain open. **I-O04 · OPEN.** A production export must demonstrate snapshot sizing and cancellation with synthetic data at representative scale and document the passphrase creation flow. Preserve V3-E, V3-A, H-08, Personality Engine, Personal Insights and Weekly Review, widget and V3-UX refinements, full live TalkBack, compact-layout checks, upgrade floor, Play provenance and release acceptance.

**Proposed I-03.** After owner acceptance, add one transactionally consistent Room 22 logical read and data classification/mapping, including current snooze and acknowledgement projection. Export through SAF using private staging, the approved archive codec, clear passphrase-loss and oversize behavior, cancellation and reliable completion validation. Use synthetic data to verify exact identities, Room consistency, no mutation and no alarm side effects. Keep import, restore, cloud and sync separate.

**I-02 owner acceptance.** The owner accepted I-02 as PASS WITH OBSERVATIONS and approved archive v1, AES-256-GCM, PBKDF2-HMAC-SHA-256 at the validated work factor, and the provisional 8 MiB payload limit with no truncation. Native tests on older Android versions remain deferred. I-03 is authorized for a consistent read-only snapshot, reusable export orchestration, encrypted private staging and SAF, with cancellation and truthful completion verification. Future optional cloud backup must be able to reuse snapshot and archive processing. Synchronization remains separate. Restoration stays with I-04 and production Backup & Recovery UI with I-05.

### TSKR-V3-I-03 · Transactional local backup export

**Accepted baseline.** I-02 was owner-accepted as PASS WITH OBSERVATIONS and its consolidated checkpoint `0e73c8d3f73ec0aa914a357131ff218b793a7d65` was pushed and independently verified on `origin/v3-development`. V3 remains at Room 22 and 2.2.0 (13), with separate production and debug application IDs. The V2 maintenance baseline and tag remain preserved. The standalone directive was unavailable and the canonical roadmap supplied the applicable governance context.

**I-D06 · APPROVED DIRECTION.** A Room snapshot reads portable records and current alarm recovery facts in one `withTransaction` block. Explicit projections and mappings retain task and occurrence identities, optional relationships, unknown timestamps, historical and active session facts, and delivered/pending alarm-stage distinctions. The exporter projects eligible template, occurrence, and Work Period records, including applicable ledger-only snoozes. Runtime generations, registration details, Work Period resolved instants, and device clock fields stay local. The transaction closes before archive encoding, key derivation, private staging or destination access. Extraction bounds per-collection, total, and text bytes before retaining DTOs, and the existing encoder applies exact wire limits with no truncation. [Room transaction contract](https://developer.android.com/reference/androidx/room/RoomDatabaseKt)

**I-D07 · APPROVED DIRECTION.** A process-wide mutex covers export, including the picker handoff. The orchestrator reads a snapshot, uses the unchanged v1 encryption parameters, stages encrypted bytes only under the app's no-backup directory, syncs and atomically finalizes the private file, and decrypts and validates its contents before requesting a destination. Cleanup handles the current files and owned abandoned `archive-*.part` and `archive-*.stage` files on the next export attempt. The app does not store a passphrase or backup history. Coroutine cancellation propagates after cleanup. If cancellation occurs while a picker result is pending, a provider-created file may remain outside app custody; I-05 should retain the result and discard it when ownership and permissions allow. Blocking provider streams can delay cancellation until a system/provider call returns. [Android Auto Backup exclusions](https://developer.android.com/identity/data/autobackup)

The SAF adapter uses CreateDocument with `application/octet-stream` and a timestamped `.tskrbackup` filename. The adapter uses the returned document grant, closes the write stream before confirmation, and attempts independently authorized read-back. Verification requires the exact byte count and SHA-256 digest of the privately authenticated archive. When read-back is unavailable, the result records successful write with limited verification. Mismatched or interrupted content fails, with best-effort removal only for the new document supplied by the picker. Private cleanup limitations and possible partial documents are reported. External atomicity and durability depend on the provider. [Android Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files) · [CreateDocument contract](https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.CreateDocument)

Snapshot, codec and orchestration can serve a future destination without rewriting production export. A later cloud adapter would own authenticated creation, upload retries, provider completion checks, retention and discovery. Google Drive stays a candidate. Stable records support later synchronization design, with account-scoped ownership, change tracking, conflict resolution, tombstones, recurrence coordination and device ownership for Activity Mode and reminders still required. No schema change or sync fields were introduced.

**Verification and observations.** **PASS WITH OBSERVATIONS, pending owner acceptance.** Eight focused and all 653 full-suite JVM tests passed. The first compile required a file-private row visibility fix. The initial instrumented APK compile also required explicit Room fixture closure because this Room version does not implement Closeable. Both final debug APKs built with synthetic signing-configuration placeholders. Pixel_4 API 35 passed three Room checks and two genuine DocumentsUI checks. The populated fixture preserved exact records, eligible reminder receipts and snoozes, active session state, ledger and notification state. One existing synthetic PendingIntent remained present and a second absent token was not created. A reader queued while a writer held a partial Plan edit saw the final atomic state, and the earlier captured DTOs remained stable. The actual local Downloads picker wrote an encrypted empty-database archive and independently verified read-back. Native Back returned cancellation. A transient emulator System UI timeout during a pre-test picker probe cleared before the executed suite. Controlled faults covered invalid staging location, write and close failures, cancellation, corruption and size limits. Real device exhaustion and alternate document providers were not exercised. Verified no synthetic Downloads document or staging file remained, removed both test-installed packages, and stopped the emulator. Lint passed with zero errors, 51 warnings and three hints. Diagnostics outside I-03 exactly matched the accepted baseline. The sole new warning is UsableSpace on the conservative private-space preflight. Export uses currently available space without asking Android to reclaim other cached data. Git scope and whitespace checks passed. No production data was exported. Preserve older Android provider and native device-transfer verification, V3-E preview and AppFunctions safeguards, Personal Insights and Weekly Review, H-08, Personality Engine, account adoption, Free and Plus, V3-UX and widgets, TalkBack, compact layout, upgrade floor and Play provenance. Passphrase guidance and production Backup & Recovery screens stay with I-05. Share or upload to other providers was outside this synthetic check.

**Proposed I-04.** After owner acceptance, implement validated fresh-install recovery into an empty Room database with explicit confirmation and transactional writes. Define and approve a truthful interruption mapping for imported nonterminal Activity Mode sessions before writing those records. Reconstruct alarms with new generations and acknowledged-delivery protection, verify Room 22 rollback and retry, and keep replacement, merge, cloud, synchronization and production UI separate.

**I-03 owner acceptance.** The owner accepted I-03 as PASS WITH OBSERVATIONS. Retain the UsableSpace diagnostic with a documented disposition. The current preflight is conservative and leaves unrelated caches alone. A later write failure already fails safely and cleans staging. The owner authorized I-04 for confirmed, transactional fresh-install recovery, imported session interruption where accurate, and durable acknowledgement-aware reconciliation. Replacement, merge and cloud recovery remain deferred.

### TSKR-V3-I-04 · Validated fresh-install recovery

**Accepted checkpoint.** I-03 owner acceptance was recorded in `fe0ad9787cb1b03e76e74ec1c7bedc0636387b1a`, pushed and independently verified on `origin/v3-development`. The conservative UsableSpace warning retains its accepted disposition. V3 stays at Room 22 and 2.2.0 (13), with isolated DEV application identity and the V2 ref and tag preserved. The standalone directive was unavailable.

**I-D08 · APPROVED DIRECTION.** The source adapter uses Android OpenDocument with a transient read grant. The source supplies one stream. The I-02 reader enforces the existing bounded encrypted format and independently authenticates and validates all records. MIME type and extension do not establish trust. The source is left untouched, and no plaintext staging file is created. The process-wide recovery guard binds one in-memory confirmation object to the exact validated snapshot, preview and fresh-install mode. Preview counts pending, completed and unscheduled occurrences separately from template totals, and distinguishes retained sessions from interruptions. Confirmation is consumed when the scoped callback returns its current request. The same provider URI is never reopened for commit. An interrupted uncommitted operation needs new selection and approval. A future cloud source can supply the same archive stream. [Android OpenDocument](https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.OpenDocument)

Eligibility uses the persisted contents of all eight canonical tables, including completed occurrences and orphaned retained session history. The alarm ledger alone is maintenance metadata. The reader checks destination eligibility before preview, and the writer rechecks inside the same Room transaction that inserts the records. Parent rows precede their descendants, SQL inserts abort on conflict, and counts, foreign keys and the absence of an active imported session are checked before commit. Room rejects stale eligibility and rolls back all rows and generated ledger entries if the write fails. Caller cancellation is checked before and within the transaction, and a committed outcome stays observable if cancellation races the commit boundary. [Room transactions](https://developer.android.com/reference/androidx/room/RoomDatabaseKt)

**I-D09 · APPROVED DIRECTION.** Historically ended Activity Mode sessions keep their source start, end, outcome and ownership. Imported timed, untimed and CHECK_DUE sessions become ENDED / INVALIDATED at observed recovery time. They keep source identity, occurrence, start and relevant timing metadata, with local active-slot, revision and device-boot context rebuilt or cleared. The transition creates no task completion or timer. Alarm insertion triggers generate destination-local generations. The same restore transaction records published and skipped stages, outstanding claims and supported snooze deadlines. The scheduler retains its existing wall-clock, local Work Period resolution, permission and elapsed-stage policies. After commit the existing scheduler drains the ledger and queues its worker when needed. Dirty records remain recoverable by foreground and boot reconciliation if execution stops after commit. Glance refresh uses the existing task-widget update mechanism. The result separates committed records from pending reminder or widget reconciliation.

**Verification and observations.** **PASS WITH OBSERVATIONS, pending owner acceptance.** Seven focused and all 660 JVM tests passed with no skips. Both debug APKs built with synthetic signing-configuration placeholders. Debug lint matched the accepted I-03 diagnostic fingerprint at zero errors, 51 warnings and three hints. Pixel_4 API 35 passed five recovery and three export regression tests plus one native round trip. The first scheduler fixture incorrectly expected an ordinary advance alarm during a pending snooze. The corrected fixture verified suppression and an independent eligible advance reminder. An injected trigger and invalid foreign key both left canonical tables and alarm ledger empty. Recovery after reopening the database registered eligible point, advance, snooze and Work Period reminders without replaying the acknowledged due alert. The test verified no alarms for unscheduled, completed, or imported interrupted sessions. Native CreateDocument and OpenDocument used local Downloads with synthetic records. Harness retries corrected nullable state and app factory setup, and worked around a System UI timeout and DocumentsUI grid selection. An ADB tap selected the observed synthetic tile on the passing run. This exercised genuine native results, passphrase validation, an explicit test confirmation and commit into an empty DEV database. The live ReminderBloc, Room-derived Insights and the widget data resolver reflected restored records. Launcher-host rendering and separate permission configurations were not repeated. The reopened database test did not kill the Android process between commit and recovery. The synthetic file and staging were absent after the tests, both DEV packages were removed and the emulator was stopped. Git scope and whitespace checks passed. **I-O05 · OPEN.** The native test used an assisted tile tap in the tested Downloads grid. Other provider layouts, alternate permission configurations, actual device-to-device restore and older Android verification remain open. Preserve V3-E preview, AppFunctions, Personality Engine, Insights, Weekly Review and H-08, V3-A, account and cloud contracts, V3-UX, widgets, TalkBack, compact layouts, upgrade floor and Play provenance. Replacement, merge and cloud restore remain deferred.

**Proposed I-05.** After owner acceptance, connect the existing export and fresh-install recovery operations to a Material 3 Expressive Backup & Recovery screen. Cover passphrase loss, confirmation, accessibility, RTL, actual read-back and pending reconciliation messages, cancellation and Activity recreation. Require separate approval for replacement, merge, cloud and synchronization.

**I-04 owner acceptance.** The owner accepted I-04 as PASS WITH OBSERVATIONS, including the assisted native picker observation. The owner authorized optional local backup protection and a default Standard mode in I-04-R01, followed by the Settings Backup & Recovery interface in I-05 after R01 verification. Local backup and protection remain Free. Safe replacement is a future separately authorized enhancement. Merge, cloud and synchronization remain deferred.

### TSKR-V3-I-04-R01 · Optional local backup protection

**Accepted checkpoint.** I-04 owner acceptance as PASS WITH OBSERVATIONS was committed at `de15c69b9b7eac1c9278ba2d87b75b743f3ed5ae`, pushed and independently verified on `origin/v3-development`. The installed-data baseline remains Room 22 at version 2.2.0 (13). The earlier assisted-picker result remains part of the I-04 record.

**I-D10 · APPROVED.** Standard is the default for new portable backups. Both Standard and optional passphrase protection are Free and require no account. This supersedes the mandatory encryption policy for local archives. Recovery detects the archive format from its header and never falls back from an encrypted archive to Standard. The same fresh-install eligibility, exact validated snapshot, explicit confirmation, atomic restoration and reconciliation rules apply in either mode. A Standard backup is readable by anyone who obtains the file.

**Implementation and verification.** Standard v1 uses its own magic and version, a bounded length, the existing logical payload and a SHA-256 checksum over the header and payload for corruption detection. The checksum offers no authenticity against edits. Encrypted v1 retains its byte format and AES-256-GCM/PBKDF2-HMAC-SHA-256 contract, including 600,000 iterations. Both readers enforce the 8 MiB payload bound and shared structural and semantic validation. Standard export holds bounded bytes in memory until destination write, and protected export retains private encrypted staging. Verification before I-05 integration passed all 32 focused backup JVM tests, including six optional-protection tests and a fixed independently generated encrypted v1 fixture. **PASS, pending owner acceptance.**

### TSKR-V3-I-05 · Backup & Recovery interface

Settings now opens a dedicated Material 3 Backup & Recovery screen with separate export and restore journeys. Standard requires no passphrase. Optional protection masks both passphrase fields, verifies they match, and explains the effect of losing the passphrase. Android's native document picker owns destination and source choice. Recovery distinguishes Standard validation from protected authentication, presents counts from the validated snapshot and requires explicit approval before the existing transaction. Fresh-install-only eligibility remains enforced. Outcome messages distinguish verified, unverified and failed export from successful recovery with or without pending reconciliation. The last export status records only the nonsecret outcome and timestamp. In-flight requests and validated previews survive Activity recreation in the originating process. Passwords, source URIs and validated contents are excluded from persistent and saved UI state.

**Verification and disposition.** **PASS WITH OBSERVATIONS, pending owner acceptance.** Pixel_4 API 35 passed seven targeted Android tests. The native journey used DocumentsUI in Downloads for both export and selection, with device-side instrumentation and no ADB file-selection tap. It verified no-backup state, default Standard selection, picker cancellation, verified exports, passphrase mismatch, nonempty rejection, Standard preview without a passphrase, preview preservation through Activity recreation, explicit restore, restored Home Loose Ends, and rejection and retry of a wrong passphrase before protected restore. **I-O05 · VERIFIED for Pixel_4 Downloads.** Other document providers remain open. Early runs exposed picker synchronization and native row-selection harness issues, a stale screenshot frame, and an invalid scroll action on a dialog button. The final run passed with exact native row selection and six inspected emulator captures. A compact test also exposed Settings Back incorrectly returning to Home. The corrected route passed in dark mode at 1.3× font scale with an Arabic locale, RTL layout and active keyboard clearance. English fallback punctuation in RTL remains a visual observation.

The five Room instrumentation regressions covered canonical Library, Plans, Calendar, Insights and widget data projections, session interruption, transaction rollback and reminder recovery after database reopening. Pending reconciliation messages were checked on the JVM. Individual post-restore screens beyond Home, launcher-host refresh and a live induced reconciliation failure remain open. Full regression passed 667 JVM tests with zero failures or skips. Both debug APKs built. Debug lint reported zero errors, 51 warnings and three hints. Git whitespace and scope checks passed. The synthetic archives and test packages were removed and emulator settings were restored before shutdown. Room remains at schema 22.

**Preserved follow-through.** Keep older Android and alternate permission configurations, physical device-to-device recovery, audible delivery, full live TalkBack, the installed upgrade floor and Play provenance open. Retain V3-UX, the separate Activity Mode metric, Gemini preview, Personality Engine, Insights and Weekly Review, and Free and Plus requirements. Safe replacement requires separate approval. Merge and synchronization remain separate. Backup and protection remain Free.

**Owner acceptance and V3 scope.** I-04-R01 is accepted as PASS and I-05 as PASS WITH OBSERVATIONS. I-06 account and provider assessment, I-07 optional cloud snapshots and I-08 synchronization contracts are on hold for a future version. Keep local Standard and password protection Free and preserve the provider-independent snapshot, archive, restoration and destination interfaces. Safe replacement remains separately governed. Provider assessment, Google Drive as a candidate, cloud encryption and key recovery, account ownership and synchronization requirements are retained for future authorization.

**Lean Development Workflow 2.0 · APPROVED for the remaining V3 increments.** Use single-agent sequential execution and risk-based verification. Reuse accepted evidence, target open risks, and reserve broad checks for integrated acceptance or release milestones where justified. Keep existing RTL support and defer additional RTL development and routine RTL testing. Prioritize V3 completion, the approved V3-UX screen-by-screen design review and release readiness. Preserve Gemini/AppFunctions and the pending Google preview response, Free and Plus, Personality Engine, Personal Insights, accessibility and release observations, and the V2.2 baseline.

### TSKR-V3-I-09 · Integrated local backup acceptance

**Verdict · PASS WITH OBSERVATIONS, pending owner acceptance.** The accepted I-04-R01 and I-05 checkpoint was pushed and independently verified on `origin/v3-development` at `38bd9d4bb6cecd17a0d7759e0779c1e2a0e17675`. V2 was clean at the unchanged maintenance checkpoint. Room remains at 22. Reused the accepted I-02 through I-05 evidence for both archive modes and legacy encrypted compatibility, bounded validation and confirmation, nonempty rejection, atomic rollback, canonical identities and relationships, interrupted sessions, and alarm replay protection.

**I-05 launcher and reconciliation observations · VERIFIED on Pixel_4 API 35.** Both widgets were already pinned to the actual Pixel Launcher before native Downloads restore. The same Next Up and Loose Ends widget IDs remained registered. Next Up rendered the restored scheduled “Sample series” and Loose Ends changed from zero to one outstanding without widget recreation or a separate manual refresh. A test-only database trigger held one real alarm-ledger reconciliation acknowledgement after the restore transaction. The committed records and interrupted-session outcome were intact, the UI said some reminders were still being set up, and the affected alarm owner remained durably dirty. Removing the fault and invoking the existing reconciliation path cleared that work while exact alarms and notifications remained denied. The eligible token existed, and the acknowledged and unscheduled occurrence tokens remained absent. After granting both permissions and invoking existing foreground recovery, the ledger stayed clean and the acknowledged stage stayed published without its token or an active notification. Android's alarm service also listed canonical pending registrations. This test exercised the existing foreground recovery path explicitly.

**Checks.** All 667 JVM tests passed in one fresh run, including 33 focused backup and status checks. One targeted I-09 Android acceptance test passed on Pixel_4 API 35, both debug APKs built, debug lint matched the I-05 report at zero errors, 51 warnings and three hints, and Git scope and whitespace checks passed. Early setup recovered from an emulator still booting, a System UI wait prompt and a test-only Room fixture compilation error. The synthetic archive, records, widgets and temporary packages were removed and emulator permissions were restored. The only code change was targeted instrumentation.

**Recommended disposition.** Close the local V3-I scope after owner acceptance. Keep other document providers, older supported Android versions, physical device-to-device recovery, audible delivery and broader permission combinations as release-readiness observations. Retain full live TalkBack, the installed upgrade floor, exact Play provenance, and the approved V3-UX and Gemini preview follow-through. Keep I-06 through I-08 on hold and preserve safe replacement for separate authorization.

**Recommended next increment.** Begin the approved collaborative V3-UX review with an owner-authorized, read-only review of Home and primary navigation. Compare the current screens against the product's design and accessibility goals, identify the highest-impact issues and agree on one implementation scope. Subsequent UI changes require the owner's design selection.

**I-09 owner acceptance.** Accepted as PASS WITH OBSERVATIONS. The local V3-I Backup & Recovery scope is formally closed. Other providers, older Android versions, physical device-to-device recovery, audible delivery, broader permission coverage, full live TalkBack, installed upgrade floor and exact Play provenance remain in release readiness where applicable. Cloud backup, account architecture and synchronization remain on hold for a future version. Keep the reusable backup architecture and the separately governed safe replacement enhancement.

**V3-UX owner authorization.** Proceed with the screen-by-screen design review under Lean Development Workflow 2.0. UX-01 covers a read-only review of Home and primary navigation. Substantial UI changes require explicit owner approval.

## V3-UX · Design Refinement and Experience Cohesion

Owner-approved roadmap workstream after major V3 feature implementation and before Phase 6 final release readiness. Implementation increments require subsequent owner authorization. Review actual screens and before screenshots, evaluate interaction and visual quality, present alternatives, obtain approval, implement the selected refinement, compare before and after, and verify function and accessibility.

The initial inventory covers Home and At a Glance, Task Library and cards, Task Details, the full editor, Quick Capture and Quick Scheduling, Loose Ends, all Calendar modes, Work Periods, Plans, Activity Mode, Mission Mode, Personal Insights and Weekly Review, Settings and personalization, Gemini, Free and Plus, backup and sync, both widgets, navigation, dialogs, animations and feedback. Reconcile it against the implemented product when the workstream begins.

Apply expressive styling with restraint, balanced spacing, efficient interactions, purposeful personality and accessible design. For Loose Ends, retain better space distribution, clearer outstanding counts and hierarchy, shorter size-specific personality messages, refined Capture and Review icons, clearer preview organization, distinct Tsk.R styling and balanced controls. For Quick Capture, retain reduced vertical spacing, refined title fields, compact scheduling controls and improved visual rhythm. For Quick Scheduling, retain adaptive controls with consistent proportions, tighter reminder spacing and improved dialog composition. Retain scheduling dialog proportions, irregular control widths, reminder spacing, Loose Ends spacing, the compact RTL Recurring label and exploratory 262 dp constraints. Resolve serious usability or accessibility defects in the affected increment.

### TSKR-V3-UX-01 · Home and primary navigation assessment

**Verdict · COMPLETE WITH FINDINGS.** I-09 owner acceptance and local V3-I closure were pushed and verified at `1353785f30f9b3fc40fb23f59b6d167163bf9c1c`. UX-01 is the first numbered V3-UX increment and covers review only. UX-H-01 through UX-H-08 remain existing Personal Insights review-item identifiers.

**Evidence.** Used the existing debug APK on Pixel_4 API 35 with synthetic commitments and a live timed Activity Mode session. Reviewed empty and populated Home through the end of the list, active-session management, one dark state, the four primary destinations, the Create chooser, Quick Capture and the ordinary task editor. One synthetic task was completed during session setup, so the active-state captures show one additional completion. Personal Insights opened from Weekly Progress and Review commitments opened the existing Unscheduled filter. The final Plan content and the displayed debug ad action could scroll above the floating controls at the tested size. Debug ad-validator overlays were dismissed for review and are excluded from product findings. Fixtures and the temporary install were removed. Git scope and whitespace checks passed. Production code and Room 22 remain unchanged. Full TalkBack, contrast measurement, larger-font verification and wider device coverage remain open.

**Strengths.** The timed session stays near the top with its task, countdown and a reachable Manage activity control. Loose Ends shows an exact count, dated previews and a direct route to the filtered list. The persistent navigation pill and separate Create action are predictable. The chooser leads to distinct capture and scheduled-task flows. Light and dark retain a recognizable surface and typography system.

| Priority | Component and observed concern | Proposed refinement, benefit and size |
|---|---|---|
| 1 | Home urgency. Coming Up Next is below Weekly Progress and Loose Ends. It can include an overdue task and omit an important same-day task from its two previews. | Keep a running session first. Give overdue and upcoming commitments clearly named positions above the full Loose Ends card and use a secondary surface for Weekly Progress. This brings the next action into view. Substantial hierarchy change requiring owner approval. |
| 2 | Primary navigation. The four icons work, but visual labels are absent and the active Home tab appears unselected in the accessibility tree. | Add destination role and selected semantics, then evaluate visible labels in the existing pill. This communicates the current destination to assistive technology and makes the flag and check icons easier to learn. Minor semantics change. Substantial pill redesign or navigation-layout change requires approval. |
| 3 | Home header and Activity Mode. The header can say “Widget initialized” on Home. The timer card is visually quieter than Weekly Progress and lacks a distinct Activity Mode heading. | Use suitable Home copy through the existing personality boundary, reserve space around Settings, and give the session an explicit label with restrained emphasis. This makes the greeting feel intentional and the timer easier to recognize. Minor copy and styling refinements. |
| 4 | Home density and Material 3. Empty Home leads with a large 0% progress card. At a Glance shortcuts repeat Recurring and Plans labels that appear again lower down. | Compact the empty progress and summary treatments, use expressive emphasis for actionable states, and keep recurring and plan previews secondary. Retain the existing destinations and calculations. This reduces scanning and scrolling. Minor spacing changes. Replacing or moving sections requires owner approval. |
| 5 | Create entry. The persistent plus leads to both Quick Capture and Task (Reminder), but their purpose becomes clear only after opening the chooser. | Keep the existing entry and separate flows. Clarify the distinction between saving a thought and scheduling a task in the chooser, remove repeated introductory copy, and retain keyboard focus. This supports faster choice without adding controls. Minor copy refinement. |

**Owner acceptance and UX-02 approval.** UX-01 is accepted as COMPLETE WITH FINDINGS. The supplied light and dark reference governs UX-02 Home and primary navigation refinement. Approved Home order is greeting, active Activity Mode, Needs your attention, Weekly Progress, At a Glance, Loose Ends, Recurring Tasks, Plans and existing advertising. Keep canonical Home actions and reporting definitions. Approve compact, contextual Home copy, a bounded and urgency-aware attention preview, and the Quick Capture, Task reminder and Plan chooser order.

The revised five-destination pill supersedes the earlier four-destination and elevated Create proposals. Home, Tasks, Plans, Calendar and Basic Personal Insights share the existing navigation, with a selected-only label, accessible selection state, width-aware expansion and an adjacent circular Create control at ordinary widths. Use a safe fallback when five 48 dp targets plus Create cannot fit. Preserve the deeper Insights routes and entitlements. Follow the supplied reference with existing theme tokens and responsive Compose layouts. UX-02 is the only implementation increment authorized.

### TSKR-V3-UX-02 · Home and primary navigation refinement

**Verdict · PASS WITH OBSERVATIONS. The owner accepted UX-02 and authorized its session closure.** UX-01 acceptance and the revised design approval were committed and independently verified on `origin/v3-development` at `13546ce58e8c9f6cb4a2ecb6294ba0b3ca7fcfbd`. V2 remains clean and Room remains at 22.

The approved Home order is implemented. Existing occurrence data drives a three-row attention preview that reserves space for important work due today and distinguishes overdue, upcoming and Work Period states in text and iconography. Rows open the exact occurrence. Home now has its own contextual greeting through the existing Personality Engine, a labeled Activity Mode surface, compact Weekly Progress and At a Glance, and the existing Loose Ends previews and Review action. Recurring, Plans and the advertisement slot retain their established behavior. The single floating pill routes directly to Basic Personal Insights alongside the existing four destinations. The existing Advanced Insights, Weekly Review and entitlement contracts remain in place. The adjacent Create button opens Quick Capture, Task reminder and Plan in the approved order.

**Verification.** Thirty focused JVM tests and three targeted Android Compose tests passed. Both debug APKs built. The Home commitments test identified repeated personality copy and passed after the greeting was separated from the existing Loose Ends pool. The selected tab's Compose semantics and Android parent node were verified after Activity recreation. Pixel_4 API 35 verified all five destinations, both Basic Insights entry points, Advanced Insights and Weekly Review, the three Create routes, exact Plan-linked long-title navigation, live timed and untimed sessions, light and dark Home, and lower content clearance. At 360 dp with 1.3× text and animations disabled, the full Calendar label was visible after a sizing correction, all five tabs retained at least 48 dp targets, and the 56 dp Create button remained adjacent without overlap. Six emulator screenshots were reviewed. The visual run was offline to suppress the debug ad validator. Synthetic fixtures and both temporary packages were removed, and emulator settings were restored. Git scope and whitespace checks passed.

**Observations.** Responsive cards and existing Material colors take precedence over fitting every card into one viewport. Very narrow widths can stack Create above the pill or scroll the pill when five full targets cannot fit. That fallback, live TalkBack, check-due presentation and broader device coverage remain unverified in this increment. No full regression, routine RTL, or lint runs were performed. The owner assigned the following follow-up work.

| Observation | Disposition |
|---|---|
| Personal Insights primary-tab Back navigation | Insights UX review |
| Compact date formatting | Relevant screen refinements |
| Singular/plural formatting | Visual consistency refinement |
| Primary destination header consistency | Remaining UX reviews |
| Very narrow navigation fallback | Integrated UX acceptance |
| Full live TalkBack | Release readiness |
| Live Activity Mode check-due presentation | CLOSED by owner verification in TSKR-V3-UX-15 |

**Lean Development Workflow 2.1 · ADOPTED.** Carry forward all Workflow 2.0 requirements, including single-agent sequential implementation and risk-based verification. Use separate Codex conversations for major development stages. Close each stage with a concise checkpoint handoff and start the next conversation by reading the relevant sections of this canonical roadmap. Retain the approved feature contracts, deferred workstreams and owner approval gates.

**Recommended next increment · TSKR-V3-UX-03.** Review Personal Insights and Weekly Review, including Back navigation from the primary Insights tab and the existing UX-H review items. Start with a read-only review. Implementation requires owner approval.

### Owner-approved Personal Insights design review

These items await the collaborative V3-UX review and design approval. Use actual screenshots, compare alternatives and use editable prototypes when useful. Implement only the selected design and verify the before and after behavior.

| ID | Review item |
|---|---|
| UX-H-01 | Reduce excessive vertical spacing. |
| UX-H-02 | Improve personality message hierarchy and avoid unnecessary duplication. |
| UX-H-03 | Introduce more intentional empty chart states. |
| UX-H-04 | Reduce repetitive explanatory text while preserving metric definitions and history limitations. |
| UX-H-05 | Improve Advanced Insights distribution visuals. |
| UX-H-06 | Give Weekly Review a more distinctive editorial identity. |
| UX-H-07 | Improve the visual treatment of contextual reflections. |
| UX-H-08 | Refine large-number typography and responsive layouts. |

### TSKR-V3-UX-03 · Personal Insights and Weekly Review assessment

**Verdict · COMPLETE WITH FINDINGS, owner-accepted.** Started from a clean V3 worktree at c26796bf6aba1b29614ff79849e905fc23196f12, independently verified on origin/v3-development. Room remains at 22. Reused the accepted debug APK on Pixel_4 API 35 with isolated synthetic records. Captured populated Basic, Advanced and Weekly Review, zero activity, insufficient comparison history, and a matched comparison in dark mode at 360 dp and 1.3× font scale.

**Observed strengths.** The five-destination pill keeps Insights selected and Create adjacent throughout. All three coverage notes scrolled clear of the pill, including at increased scaling. The period dropdown adapted at increased scaling, and the sampled App Bar actions, period dropdown, report links and primary controls supported at least 48 dp touch targets. Both child screens returned to Basic. The selected period survived the Weekly Review round trip. Exact chart values, localized dates, point-in-time backlog labels and contextual reflections support the existing report definitions.

| Priority | Finding and recommended refinement |
|---|---|
| 1 | Both Basic entry paths show Back to Home. The primary route returned to Home even when entered from Tasks. Style primary Basic like a peer destination and reserve a toolbar Back arrow for shortcut entry and child reports. Agree on Android Back behavior for the primary tab. Restore Basic's scroll position when returning from either report. |
| 2 | Weekly Review and Advanced both sit below the metrics, with an uneven card and text-link emphasis. Give both compact, clearly labeled entry rows higher on Basic. Bring the selected period and readable dates together. Keep accessible period choices when the segmented control collapses. |
| 3 | Basic's four similarly weighted cards obscure that Overdue is part of Scheduled. Advanced uses a large unlabeled ring with a distant legend and quiet overdue count. Make Outstanding the total, align the Scheduled and Loose Ends values, and nest Overdue under Scheduled using an icon, label and consistent semantic color. |
| 4 | Advanced repeats full dates, and matching cutoff detail dominates the comparison at larger text. Use compact day labels and aligned current and prior counts while retaining exact cutoffs and coverage. Give zero activity and unavailable comparisons distinct compact states. Weekly Review can pair the existing dated total and activity strip, disambiguate weekday labels and trim repeated copy around the current snapshot. Keep one context-appropriate reflection treatment on each surface and preserve any distinct current guidance. |

**Owner acceptance and UX-04 authorization.** The owner accepted UX-03 as COMPLETE WITH FINDINGS and approved the recommended refinements. UX-04 is the next implementation increment and uses the owner-supplied mockup for hierarchy and layout. Primary Insights follows Android Back behavior for peer destinations. The Weekly Progress shortcut retains Back to Home. Returning from child reports preserves the Basic period and scroll position. The existing navigation pill, period and backlog definitions, and report boundaries govern the approved implementation. Keep metric definitions, reporting windows, coverage disclosures, Free and Plus boundaries, UX-H-01 through UX-H-08, deferred H-08 and all other workstreams. Full live TalkBack remains a release-readiness check. Synthetic fixtures and the temporary debug install were removed, and emulator settings were restored. No implementation started.

### TSKR-V3-UX-04 · Personal Insights and Weekly Review refinement

**Verdict · PASS WITH OBSERVATIONS, owner-accepted.** UX-03 acceptance and the owner authorization were verified on origin/v3-development at cdf75ede29c6ce7e5c7922c48ee6ec4d02b63500. The owner formally closed the Personal Insights and Weekly Review UX refinement scope.

Primary Insights now uses the peer destination Back behavior. Weekly Progress entry retains the Back to Home arrow. Advanced Insights and Weekly Review return to Basic with its prior period and list position. Basic presents an explicit all-period dropdown, compact date range, completion card, two equally prominent report shortcuts and a current snapshot. Advanced aligns exact counts with proportional activity bars, exposes compared cutoffs in a details dialog and displays a proportional distribution only when supported. Weekly Review pairs the completed-week count with a seven-day chart and retains separate Personality Engine reflection and current guidance. All three show Outstanding, Scheduled and Loose Ends with Overdue nested under Scheduled. The approved navigation pill, Room 22, metric and coverage contracts, Free and Plus boundaries, Gemini and local Backup & Recovery are preserved. Cloud backup, accounts and synchronization remain on hold.

**Focused verification.** Both debug APKs built. All 21 focused JVM tests passed with zero skips. Eight targeted Android cases passed on Pixel_4 API 35, with the large-value case passing in both default and compact dark settings. Checks covered primary and shortcut entry, child Back and scroll restoration, all eight existing periods, retry and superseded reads, zero and insufficient-history states, current and reviewed-week metrics, and a 1,242-completion fixture. The native tab check initially timed out while the emulator had a System UI interruption and passed after dismissal. Live captures verified matched weekly and monthly totals, exact cutoff details, and bottom clearance at default size and 360 dp with 1.3× font scaling. Six screenshots were reviewed in light and dark. The synthetic fixtures and both temporary packages were removed, and the emulator settings were restored.

**Outstanding observations.** Compact views stack comparison and commitment values to preserve readability. Chart accessibility announcements retain the existing plural wording for single completions, within the deferred visual consistency follow-up. Release readiness retains full live TalkBack and broader device coverage. Very narrow pill fallback remains with integrated UX acceptance. Git scope and whitespace checks passed. The owner approved these dispositions, with chart pluralization assigned to visual consistency refinement and full live TalkBack retained for release readiness.

**UX-05 owner authorization.** The next numbered increment is a read-only Task Library and task management UX review. Use accepted Home and Personal Insights as visual references. Production changes require subsequent owner approval.

### TSKR-V3-UX-05 · Task Library and task management assessment

**Verdict · COMPLETE WITH FINDINGS, owner-accepted.** Started the read-only assessment from 5aa03e67e8987fe6799587d4cd510ff45bc3b823, verified directly on origin/v3-development. Reused the existing UX-04 debug APK on Pixel_4 API 35 with synthetic Normal, Important, overdue, completed, unscheduled, recurring, Work Period and Plan-linked records. Room remains at 22.

**Observed behavior.** Search matched titles, notes, checklist entries and Plan names. The selected filter narrowed the results while chip counts represented the whole Library. Home's Loose Ends shortcut selected Unscheduled. The list places overdue tasks first, then active tasks, then completed tasks, with Important ranked first within active groups. The Completed filter showed two closed tasks and omitted the seeded completed occurrence of an active daily series. Details exposed Schedule task for an unscheduled task, Edit, Start, Complete or Restore as applicable, and Work Period actions. The recurring deletion dialog explained the treatment of completed history and was canceled. The sampled completion and filter actions each exposed a 48 dp native hit height. The last task cleared the navigation pill at 360 dp and 1.3× text.

| Priority and classification | Finding and recommended refinement |
|---|---|
| 1 · Functional issue | A 16:00 task was still absent from Overdue at 16:01 while the screen stayed open. Reopening raised the count from two to three and revealed it. A Dec 21 task showed Tomorrow on Dec 19. Keep the display current through the existing clock path and use local calendar boundaries for relative labels. |
| 2 · Functional or accessibility issue | Important and overdue share a red strip, and older overdue rows may say only Yesterday. The generic Toggle completion label is shared by pending and closed rows. Use explicit text and icon cues, label Complete or Restore with the task name, and retain the 48 dp action area. |
| 3 · Substantial visual refinement | Returning from recurring details reset the chip strip to its start while retaining the Recurring filter. Switching from Unscheduled to All preserved the old list anchor and skipped priorities above it. Keep the selected filter visible, distinguish global counts from search results, and agree on when to restore or reset list position. Use a compact primary header and keep existing search and filter behavior. |
| 4 · Substantial visual refinement | At default and compact sizes, long Plan names and dates crowd checklist figures into separate lines. At compact scale the header and search use more of the viewport. Use Home and Insights gutters, theme surfaces and hierarchy. Allow two title lines and move optional Plan, recurrence and checklist metadata to adaptive rows. Make the Work Period type explicit and keep the completion action in a stable position. |
| 5 · Minor visual polish | The empty Library uses contextual personality, but an unscheduled detail said “It’s due.” Match reflection to task state. Localize exact and completed-task dates and identify which date is shown. Keep Schedule beside its status and preserve the recurring deletion confirmation. Review whether full-editor dismissal should return to Task Details or the Library. |
| 6 · Deferred or unnecessary change | Retain existing sorting rules, filter definitions, recurrence history boundaries, action semantics and the five-destination pill. Additional sorting modes, occurrence-history expansion and app-wide styling are outside this review. |

**Owner acceptance and UX-06 authorization.** The owner approved the Task Library and details refinements using the supplied mockup, subject to the personality amendment below. Keep the canonical flat list and sort order. Show every existing whole-Library filter count in a compact dropdown and distinguish matching results. Preserve Library search, filter and scroll through details and editing. Return the Library editor to its originating Task Details while the task exists. Correct live overdue and calendar boundary presentation. Keep existing actions and their availability, recurring history and accessibility targets. Preserve Room 22, release metadata, Personality Engine, scheduling, completion, recurrence, Activity Mode, Free and Plus, Gemini, Personal Insights and Backup & Recovery. Keep cloud backup, accounts and synchronization on hold. Full live TalkBack remains with release readiness and UX-04 chart pluralization with visual consistency.

**Evidence and cleanup.** Nine emulator captures cover empty and populated lists, filtered search, no results, Unscheduled, task details, recurring deletion confirmation, Completed, and compact dark mode. Reviewed actions and dismissal paths with no task-management commits in the app. Removed synthetic files and the temporary APK, restored emulator settings and stopped Pixel_4. The roadmap assessment is the only local change. The review used the existing APK without a build or regression run.

**Natural personality integration · OWNER APPROVED for the remaining V3-UX increments.** Use existing Personality Engine preferences and entitlement boundaries to offer concise, playful and supportive messages tied to actual screen state. Show contextual copy directly, with an optional subtle icon. In Task Details, remove the explanatory personality heading. Distinguish unscheduled, upcoming, overdue and completed tasks, and distinguish an empty Library, empty filter and no search matches. Preserve neutral or disabled behavior where supported and avoid repetitive card-level copy.

### TSKR-V3-UX-06 · Task Library and task management refinement

**Verdict · PASS WITH OBSERVATIONS, owner-accepted.** Started from UX-05 acceptance at 8cc4498a2156f60c71d03c9b14ced9d63ae9495e, verified directly on origin/v3-development. The owner closed the Task Library and Task Details UX refinement scope.

The compact Task Library header retains Settings and search. An accessible dropdown keeps the selected filter visible and distinguishes six whole-Library counts from the current search result count. Cards retain canonical sort order and separate title, schedule, Plan, recurrence, notes and checklist progress. Explicit priority and overdue cues can coexist. Complete and Restore identify the task and retain 48 dp targets. Task Details places scheduling actions with the schedule and shows contextual Personality Engine copy without a heading. Saving or dismissing the Library editor returns to the originating task while it exists. Library search, filter and scroll survive the round trip. The lifecycle-aware display clock refreshes local calendar labels and overdue membership while visible and on resume. Room 22, release metadata, approved navigation, task identity, recurrence, scheduling, Activity Mode, metrics, Gemini, Free and Plus, and local Backup & Recovery remain in scope under their existing contracts. Cloud backup, accounts and synchronization remain on hold.

**Focused verification.** Both debug APKs built. All 18 focused JVM tests and three targeted Android tests passed, covering local-date boundaries, Work Period precedence, personality, primary navigation, Home and Quick Capture task management, and the completed-task Restore label. The first emulator pass identified a status-bar inset and an obsolete assertion for the old completion label. Both were corrected before the final run. Pixel_4 API 35 verified all six filter totals and representative membership, one result within two overdue tasks, exact scroll bounds across editor cancellation, correct dates, context-aware unscheduled and Work Period copy, Snooze and Reschedule availability, and the recurring-delete confirmation with history preserved by its stated contract. At simulated local midnight, Tomorrow became Today while the Library stayed open. Overdue rose from zero to one at 00:01 without leaving its filter, then refreshed on resume after the clock moved back. Six emulator captures cover default light and compact dark at 360 dp and 1.3× text, including intact checklist fractions and bottom clearance. Temporary APKs and fixtures were removed and emulator clock, network and display settings restored.

**Outstanding observations.** Full live TalkBack remains in release readiness, chart pluralization remains with visual consistency, and the very narrow pill fallback remains with integrated UX acceptance. The owner retained compact date formatting and minor density observations for integrated UX acceptance. UX-06 used the bounded Pixel_4 verification scope.

**UX-07 owner authorization.** The next numbered increment is a read-only Task Creation and Editing UX review covering Quick Capture, the full editor and existing scheduling entry paths. Production changes require later owner approval.

### TSKR-V3-UX-07 · Task Creation and Editing assessment

**Verdict · COMPLETE WITH FINDINGS, owner-accepted.** UX-06 was accepted as PASS WITH OBSERVATIONS and its checkpoint was verified directly on origin/v3-development at `d0341b373dd772be74bc7798ee77b363b0f4dea3`. V2 had no tracked changes and both supplied mockups remain untracked. This assessment changed the roadmap only.

**Observed strengths.** Quick Capture focuses the title, explains that Decide later has no deadline or alarm, keeps Capture it above the keyboard and confirms the save. Canceling its optional scheduling dialog preserves the title and returns keyboard focus. Scheduling an existing unscheduled commitment returns to the same Task Details with its schedule and the existing Snooze and Reschedule actions. The full editor retains Material 3 date and time pickers with text-entry alternatives, a recurrence preview, inclusive date-only Work Period ranges, separate Work Period reminder controls and fixed Cancel and save actions. Long Plan names wrap at default scale. Editor cancellation and an unchanged Work Period save both returned to the originating Task Details.

- **Functional and accessibility.** Cancel closes a changed draft with no prompt, and reopening starts blank. Source inspection also shows sheet dismissal bypasses a draft check. The end-reminder validation may sit below the visible Work Period content while Schedule remains disabled. The horizontally scrolling Repeat row cuts off Yearly even at default scale. Surface blocking requirements near the relevant field and the footer, and give frequency a labeled control that exposes all options. Review a discard guard for changed full-editor drafts, including Back and swipe, while keeping untouched exits immediate.
- **Substantial visual refinement.** Plan occupies the first optional block before the schedule and crowds essential fields out of the keyboard viewport. Advanced Settings mixes advance alerts, notes, checklist and message customization. Group the title and When first, with Single date and Work Period as peer choices. Show an explicit schedule summary, keep importance nearby, and disclose Repeat, advance alerts and task details in distinct groups. Keep the configured Plan and other saved values apparent in edit mode. Present Work Period range, date-only versus timed mode, duration and reminder validation together without changing their meanings. Give Important the priority treatment established in the Task Library and reserve error treatment for validation.
- **Minor visual polish.** Use the compact heading hierarchy and spacing from Task Library and Task Details. Let long titles show more of their text in the editor, keep long Plan names readable and use concise local date labels with exact values available. Keep checklist labels and completion markers readable. A brief contextual Quick Capture line works before typing. Keep required instructions, validation, save feedback and Work Period rules literal, with any contextual personality copy integrated directly and governed by existing preferences and entitlements.
- **Deferred or unnecessary.** Retain the native Material pickers, the rapid unscheduled capture path and existing scheduler, recurrence, conversion and entitlement rules. Defer full live TalkBack to release readiness. Compact date and minor density observations remain with integrated UX acceptance, and chart pluralization remains with visual consistency.

**Owner acceptance and UX-08 authorization.** The owner accepted UX-07 as COMPLETE WITH FINDINGS. UX-08 uses the supplied reminder-flow mockup for the title-first editor, When and priority, compact Repeat with all existing choices, and expandable advance reminders, Plan, notes and checklist with saved summaries. Preserve both Work Period modes, labeled endpoints, picker behavior, compatibility and validation, and reuse existing priority and personality treatments. Keep Quick Capture title-first with optional scheduling, its existing lightweight cancellation, and clearer scheduling-dialog validation. The full editor guards changed drafts on Cancel, Back, outside dismissal and swipe with Keep editing or Discard. Unchanged drafts close immediately. Back that closes the keyboard or a picker and successful saves bypass the guard. No automatic draft persistence. Preserve origin restoration, Room 22, release metadata, feature contracts and deferred workstreams.

**Focused verification.** Reused the accepted debug APK on Pixel_4 API 35 with synthetic records in default light and dark at 360 dp and 1.3× text. Live checks covered Quick Capture and optional schedule cancellation, single-date save feedback, both picker entry points, scheduling a captured commitment, recurring edit preview, date-only and timed Work Period inputs, end-reminder validation, Plan, notes and checklist, save and cancel return, and bottom action clearance with the keyboard visible. A changed full-editor draft was discarded on explicit Cancel. No build or regression suite ran. Recurring-history mutation, alarm delivery and full live TalkBack were outside this review. Local screenshot evidence stays outside Git. The temporary debug app and all synthetic fixtures were removed, original display, theme and network settings were restored, and the emulator was stopped.

### TSKR-V3-UX-08 · Task Creation and Editing refinement

**Verdict · PASS WITH OBSERVATIONS, owner-accepted.** The owner formally closed the Task Creation and Editing refinement scope. UX-07 was accepted as COMPLETE WITH FINDINGS. Its acceptance and UX-08 authorization were verified directly on origin/v3-development at `80d29570f40dc5b9307f0af37ddad219f5b1b139`.

Quick Capture retains title focus, optional scheduling, and its lightweight exit. Its scheduling dialog keeps date, time and validation guidance above the actions. The full editor puts the multiline title, schedule and priority first, followed by an explicit Repeat dropdown and expandable reminders, Plan, notes and checklist sections. Collapsed sections show configured summaries. Work Periods retain date-only and timed modes, labeled Start and End fields, existing eligibility and localized validation near the relevant section and action. The full editor compares its current values with the initialized draft and confirms exit on changed Cancel, Back, swipe or outside dismissal. Keyboard and picker dismissal, unchanged exit and successful save do not prompt. Successful edit and discard return to the originating Task Details. Room 22, release metadata, task identity, reminder and recurrence semantics, entitlements and existing deferred workstreams are preserved.

**Focused verification.** Both debug APKs built and 11 focused JVM tests passed. All nine targeted Android tests passed, covering both schedule modes and conversion, all five recurrence choices, unchanged and changed drafts, picker Back, state restoration, no-save discard and the Quick Capture scheduling and alarm-ownership path. Manual Pixel_4 API 35 checks verified capture and save feedback, both Work Period modes and reversed-range blocking, a long title and Plan name, existing checklist data, keyboard and date-picker Back, change protection on swipe and outside dismissal, and retention on Keep editing. Saving and discarding from Task Details returned to the originating task. The default light and 360 dp dark captures, with the dark device at 1.3× text, show the wrapped title and date, aligned date/time cards, and persistent save actions with and without the keyboard. The synthetic fixtures and temporary APKs were removed, and display, theme and network settings were restored.

**Owner-approved observation dispositions.** Compact date formatting and minor spacing and density carry to integrated UX acceptance. Duplicate Work Period validation presentation and destructive-action styling consistency carry to integrated visual consistency refinement. Full live TalkBack remains with release-readiness verification. Chart pluralization retains its existing visual consistency disposition. The accepted Quick Capture, full editor, Work Period, Repeat, optional settings, draft protection, origin restoration and natural personality contracts remain in effect.

**UX-09 owner authorization.** The next numbered increment is a bounded, read-only Plans and Goal Management assessment. Preserve Plan progress and lifecycle semantics and existing task linkage. Substantial visual changes require owner-approved mockups and explicit later implementation authorization.

### TSKR-V3-UX-09 · Plans and Goal Management assessment

**Verdict · COMPLETE WITH FINDINGS, owner-accepted.** The owner closed the read-only review. UX-08 acceptance and scope closure were verified directly on origin/v3-development at `6055d0a07967aa391b73cc9a8031cc8eaa8f81d9`. UX-09 is a read-only assessment. Room remains at 22.

**Observed strengths.** Active and Completed filters show counts, preserve meaningful ordering and give completed Plans a check, label, date and Reopen action. The empty Active state gives a direct creation action. Connected Tasks shows scheduled, overdue, unscheduled, completed and recurring work, with distinct text or icon cues. Zero-task Plans show No tasks yet without a progress bar. Declared Plan Steps and connected-task progress are independent, and Plan completion remains an explicit lifecycle action. Complete Plan warns about unfinished work, and Delete Plan states that it detaches tasks while removing Plan notes.

- **Functional defects.** Cancel discarded a changed Plan title immediately. Source inspection shows sheet dismissal also has no draft guard. Returning from Task Details reopened the correct Plan but reset its scroll to the top. At 360 dp and 1.3× text the keyboard covered the focused title in the partially expanded Plan editor. Expanding the sheet recovered the field, but Save required dismissing the keyboard. Recommend the accepted full editor's scrollable form and persistent actions, changed-draft confirmation, and restoration of the connected-task position on return. Implementation requires owner authorization.
- **Accessibility issues.** The long title occupied about one-third of the compact screen in the pinned details toolbar. Connected ordinary tasks reuse the same Toggle completion label for complete and restore actions, with a 36 dp button layout. Use a compact toolbar and wrapping title in the scrollable body. Give task controls task-specific names, verify effective 48 dp touch targets, and preserve readable completed-state contrast and named progress semantics. Full live TalkBack remains with release readiness.
- **Substantial visual refinement.** The dashboard's bars count Plan Steps only. A fixture card said No steps yet while its details showed 1 of 2 connected tasks complete. Preserve both definitions and surface them with distinct labels and meaningful empty states. Use a compact dashboard header, a discoverable Plans creation entry in populated states, and a Plan Details hierarchy that places connected work and existing next actions above lifecycle controls. Keep Add Connected Task discoverable when the section starts collapsed. Apply the accepted title-first editor hierarchy with optional metadata and persistent actions. Preserve the global Create button and floating pill.
- **Minor visual polish and deferred items.** Use localized deadline presentation and consider surfacing the existing deadline in details. Correct singular wording such as 1 / 1 steps completed. Retain factual validation and destructive copy. Check larger counts, effective touch regions and spoken progress during deferred accessibility verification. Broader Plan history views, progress semantics, recurrence changes and new goal management concepts are outside this assessment.

**Owner decisions.** Approve the visual hierarchy for dashboard progress and connected work, Plan-specific creation discoverability, lifecycle action placement, the Plan editor and proposed empty states. Approve UX-08-style changed-draft protection and scroll restoration. Confirm where brief existing-engine messages may appear naturally, such as empty or new Plans, progress, attention and return to unfinished work, and completion. Respect settings and entitlements, with no personality headings. Substantial UI changes require owner-approved visual mockups and explicit implementation authorization. Recommend UX-10 as a bounded Plans and Goal Management refinement after that gate.

**Focused evidence.** Reused the accepted UX-08 debug APK on Pixel_4 API 35 with isolated synthetic data. Verified create and edit saves, deadline picker cancellation, changed Cancel, empty and populated filters, task navigation and the reset position on return, task completion and restoration (1 of 5 → 2 of 5 → 1 of 5), and unlink/relink (1 of 2 → 1 of 1 → 1 of 2). The recurring row opened its pending occurrence and completed history did not add a second card. Verified that a Plan stayed active with all connected tasks complete, and completing and reopening a synthetic Plan preserved its tasks and counts. Reviewed but canceled the delete confirmation. Captures cover standard light and dark at 360 dp with 1.3× text, including keyboard and navigation clearance. Dedicated recurring-history mutations, live TalkBack and formal contrast measurements were outside this check. No rebuild or regression suite ran. The debug install and synthetic fixtures were removed, emulator settings restored and the emulator stopped. Only the roadmap assessment is left uncommitted.

**Owner acceptance and UX-10 authorization.** The owner approved the Plans refinements and mockup subject to the written requirements. Refine the dashboard, separate progress measures, Plan Details, navigation restoration and metadata form with draft protection. Preserve current Plan and recurrence semantics, global navigation and Create, and personality preferences. The Notes & Document Workspace editor, hosting, scrolling, toolbar, focus, document operations and persistence are protected. Verify behavior before and after with synthetic documents. Obtain separate authorization if protected internals need changes.

### TSKR-V3-UX-10 · Plans and Goal Management refinement

**Verdict · PASS WITH OBSERVATIONS, owner-accepted.** The owner closed the Plans and Goal Management refinement scope. UX-09 was owner-accepted and closed at `d9e6e6afa43024ecba03a694fcda1051692507be`, verified directly on origin/v3-development. UX-10 implements the compact Plans dashboard and toolbar, independent steps and connected-task progress, visible creation and task actions, and contextual Personality Engine messages. Plan Details retains its scroll and section state when returning from tasks. The Plan metadata form has a keyboard-aware action footer and changed-draft protection.

**Focused verification.** The debug app and debug instrumentation APKs built. Thirty-five focused JVM tests passed. Pixel_4 API 35 synthetic verification covered light and compact dark (360 dp at 1.3× text), independent and empty progress, task completion, restoration and ordinary linking and unlinking, return to the visible task with the Plan Steps section collapsed, Plan completion and reopening, and draft protection including Back from the keyboard and deadline picker. The debug packages and synthetic fixtures were removed, and the emulator display and theme settings were restored. Room remains at 22. Plan lifecycle, recurrence and existing navigation contracts were preserved.

**Protected Notes & Document Workspace.** The editor internals, hosting, scroll container and toolbar integration were preserved. The two existing editor tests passed before and after the change. A disposable 100-paragraph document kept its toolbar available while scrolling in both directions. Compact dark editing verified Bold and Italic with the keyboard visible, and the text and both formatting flags survived save and reopen.

**Owner-approved dispositions.** Carry compact dates, connected-task surfaces, minor spacing and density, completed-text contrast, duplicate progress presentation where useful, and destructive-action styling into integrated UX acceptance. Full live TalkBack remains a release-readiness check.

**Permanent protected editor boundary.** Separate owner authorization is required for changes to the Notes & Document Workspace rich-text editor. Preserve its formatting tools including Bold and Italic, persistent toolbar while scrolling, cursor and selection, content persistence, scroll, keyboard and focus, and document navigation and lifecycle.

**Open release-readiness gate.** The same Work Period integration test stopped at a missing end-alarm ledger entry on the prior baseline and UX-10 builds. The later Work Period reassignment assertions remain unverified. Investigate from source and existing evidence first. Isolated runtime verification requires separate owner approval. Closure requires evidence and owner acceptance.

### Lean Development Workflow 2.2 · Owner-approved

Carry forward the product and governance boundaries and checkpoint discipline of Workflow 2.1. Work with one agent in sequence and reuse accepted evidence. For implementation increments, Codex inspects and implements the approved scope, builds applicable debug APKs, runs focused risk-based tests and Git checks, and supplies the APK location and a short handoff. The handoff lists approximately five to ten meaningful checks with actions, expected behavior, relevant edge cases and selective screenshot requests. The owner handles routine manual UI testing, captures useful evidence and grants acceptance. Keep engineering verification and owner acceptance distinct.

Use source, existing evidence and focused checks for ordinary visual work. Reserve isolated Pixel_4 API 35 verification for justified persistence, migration, destructive operation, alarm, recurrence, backup or sensitive editor risks. Request explicit approval for emulator work beyond the authorized scope, naming the risk and minimum checks. Routine review does not require emulator operation or screenshots from Codex.

Personal-device installation is separately authorized. Before requesting authorization, provide APK path, application ID, variant, signing and data-isolation considerations, and the focused checklist. Before installation, confirm target device, ID, signing and whether the install is an update or separate variant. Stop if safety cannot be established. Preserve app and personal data without uninstalling, clearing, downgrading or bypassing signing. Additional personal-device ADB activity needs separate approval.

### TSKR-V3-UX-11 · Calendar and Schedule Management review

**Verdict · COMPLETE WITH FINDINGS, owner-accepted.** The owner completed manual Pixel 11 Pro review and authorized UX-12. UX-10 acceptance was pushed and verified directly on origin/v3-development at `90a0a156dcd7a81d90693bfd53335e29a1bf8f21`. UX-11 used source and accepted Calendar evidence in C-06 through C-06-UI-02. The findings below distinguish source observations from owner-confirmed behavior. Room stays at 22. The Plans screens use existing theme tokens. The unchanged Android 12+ theme path requests system dynamic colors, consistent with the blue-grey emulator captures.

**Preserve.** Month, Week, Day, Today, navigation and the existing hybrid Work Period grid, including individual range lanes, completed-range treatment, overflow into the complete agenda and exact-occurrence routing. Keep the global Create choices, five-destination pill and measured bottom clearance. The agenda shows intersecting periods first and orders point tasks by time, then importance and title. Calendar opens existing Task Details scheduling actions. The global reminder editor defaults to today independently of the selected day.

- **High · status and occurrence clarity.** Point agenda cards share one color accent for Important and Overdue and omit both labels. The point-task clock refreshes at midnight and on clock-related events, without a due-minute signal, so verify a task crossing its due time while Calendar stays open. The point projection includes the current pending recurrence and scheduled inactive templates, without projecting the recurring series' completed history. Confirm the intended history boundary and creation-date expectation before authorizing behavior changes. Use explicit, distinct status labels with existing semantics.
- **High · accessibility and return behavior.** Compact month and week cells, 7 dp Work Period lanes and short overflow rows need effective target and overlap checks. Dates announce count, today and selection. Normalize selected semantics across views and make agenda access a reliable alternative for slim indicators. Date and mode are saved above Task Details. Calendar scroll belongs to a composable that is replaced on the detail route, so confirm the return offset on an agenda reached by scrolling or overflow.
- **Medium · visual consistency.** A large decorated header, several control rows, repeated Day heading and fixed English date formats deserve review alongside the accepted compact primary headers. Keep range and selected-date context visible, use local compact dates, align agenda cards with Task Library hierarchy, and adapt labels and status metadata to larger text. The header uses generic widget personality copy and the empty agenda repeats the date. Prefer a brief, optional contextual empty-day message using existing preferences.

**Owner verification.** Check mode changes, Today and month boundaries, overflow and long agendas, exact details and return offset, point completion and restore, ordinary versus Work Period status cues, and the reminder editor date from a different selected day. Check compact or increased text in dark mode and the final row's clearance above floating navigation. Request a populated selected-date view with work periods, a multi-task agenda, an empty day and one dark capture if useful. Substantial changes require the owner's visual evidence, approved mockup and explicit implementation authorization.

**Work Period end-alarm diagnostic · open release gate.** The prior logs stop on the same null ledger read before reassignment. The fixture enables a future date-only END reminder at local noon three days out. A successful save should write the reminder configuration and produce a dirty ledger row through the Room trigger, before scheduler reconciliation. The scheduler can use an inexact fallback when exact permission is off, and granting the app-op did not change the observed failure. The test reads after UI readiness without waiting for scheduler application. That timing could affect the row's resolution or applied state, while normal asynchronous reconciliation does not explain an absent initial row if the trigger fired and the configuration remains. Existing evidence cannot distinguish a fixture/database trigger condition from a persisted configuration or ledger lifecycle defect. D-01's earlier passing result does not close the current gate. With separate approval, run one isolated Pixel_4 API 35 probe. Read the occurrence eligibility, END configuration, trigger presence and ledger immediately after save and after foreground reconciliation, and record actual exact-alarm capability. If a valid row persists, exercise only Plan reassignment and check ownership, range, session and ledger continuity.

**Owner-confirmed Pixel 11 Pro findings.** Date-only Work Periods display start and end dates with independent notification settings. Schedule stayed disabled when END was enabled without a time. Disabling the incomplete reminder cleared its warning and disabling all reminders made Schedule available. Collapsed reminders could conceal required controls, and validation text was repeated. This is a validation-discoverability defect. It is separate from the unverified END ledger failure. Month displayed Work Period bars while Week showed the same periods only in its agenda.

### TSKR-V3-UX-12 · Work Period and Calendar refinement

**Verdict · PASS WITH OBSERVATIONS, owner-accepted.** The owner confirmed UX-11 as COMPLETE WITH FINDINGS and formally closed the Calendar and Work Period UX refinement scope. Reserve further changes for an independently authorized issue. The owner approved UX-12 as the next bounded increment and approved the date/time grids, clock-face picker, reminder discoverability and Week range parity. Date-only mode retains inclusive dates and separate optional Start, Progress and END reminders. Timed mode uses an adaptive boundary grid. Incomplete reminders stay visible, warnings sit beside their fields, and a footer action takes the user to the relevant controls. The shared Material 3 picker opens on the clock and retains explicit text entry.

Week and Month share the range grid, coverage and overlap projection, colors, exact-occurrence routes and overflow access to the complete agenda. Calendar now has a compact header, localized date hierarchy, explicit task statuses and contextual empty-day copy. Date, view and agenda scroll survive Task Details. Changing date or mode starts a fresh viewport. The Calendar uses the existing resumed minute clock and shared point-task status rule. Preserve recurring history, Create defaults, Room 22, navigation, the protected Plan editor and scheduling contracts.

**Engineering verification.** All 60 focused JVM tests passed across Work Period reminder and draft validation, Calendar range and occurrence projection, local due-minute status, and task presentation. Affected Android test sources compiled and the signed debug app built. Room remains at 22. The protected Plans rich-text editor and alarm engine are unchanged.

**Owner verification · Pixel 11 Pro DEV.** The owner reported all 16 manual checks successful and accepted the visual implementation with screenshots. The checks covered date-only creation and save, incomplete reminder discoverability, Start, Progress and End configuration, adaptive date/time fields, clock-face selection and draft protection. Calendar checks covered Month and Week ranges, overlap and cross-boundary periods, Month/Week/Day agenda consistency, Task Details and return position, Important and Overdue status, live due-minute refresh, light and dark themes, enlarged text, long titles, navigation clearance and contextual empty-day copy.

**Owner-approved observation dispositions.** Carry dark-mode secondary date text contrast into final accessibility review as low priority. Week view vertical spacing is accepted as implemented. Preserve its usable range labels and accessible targets. Full live TalkBack remains deferred to release readiness.

**Work Period END reminder ledger · OPEN RELEASE GATE.** One authorized disposable Pixel_4 API 35 session used the existing debug app with a temporary instrumentation-only probe. The fixture saved successfully and started its Activity session. The app-op reported default with no recorded operation. The output filter omitted the probe's detailed result lines, so the observed trigger state, effective exact-alarm capability, saved END payload, before/after ledger row and conditional reassignment cannot be confirmed from the retained output. The earlier failed reassignment test remains unresolved. No production scheduling or persistence changes were made. The synthetic data, both temporary packages and probe source were removed. Emulator settings were untouched. Owner form, editing and reminder-configuration checks do not establish alarm reliability. Carry this gate into dedicated notification reliability verification before production release. Any further runtime probe requires separate owner authorization.

### TSKR-V3-UX-13 · Activity Mode UX assessment

**Verdict · COMPLETE WITH FINDINGS, owner-accepted and closed.** The owner assigned UX-13 to the existing Activity Mode review and its live check-due observation. Baseline `ac2764e19a0c0d6d019ea6c5e6412d9ad72d5d91` closes UX-01 through UX-12 under their accepted scopes, including Calendar and Work Period refinement. This bounded review changes documentation only. Reused B-03, B-04 and UX-02 evidence. No emulator, build or device interaction. Room remains at 22. No implementation authorized.

**Existing behavior.** Room owns one active session for an exact pending occurrence. WORKING is timed or untimed. At expiry the scheduler can write CHECK_DUE without completing the task. Continue keeps the session active and clears the timer, Extend sets a new deadline from now, Stop ends the session with the task pending, and Complete completes the occurrence and ends the session. Close, Back and tab navigation leave the stored activity intact. Starting a different task requires explicit switch confirmation. Activity Mode starts via pending Task Details, including routes from Calendar, due reminders and Mission Mode. Home shows management only while a session is active. An Activity check-in notification offers Complete, Continue and Stop. Tapping its body opens the extension dialog. Preserve these semantics and the session identity and revision safeguards. No inactive dashboard placeholder is required.

1. **High · Functional / lifecycle · source traced, owner runtime check pending.** The foreground countdown renders “Check-in pending” at zero while Room remains WORKING. It never writes CHECK_DUE. Alarm delivery or eligible reconciliation commits that transition. The active-session Room Flow is combined into ReminderBloc state and lifecycle-collected by MainActivity, so the current Home card, Task Details and open management dialog can update without navigation once the row changes. Foreground resume drains dirty alarm work and marks all rows for reapplication only on an observed configuration change or fresh process. Reopening a screen is therefore no guarantee of recovery for a clean row whose alarm has yet to arrive. Prior Compose evidence manually wrote the transition, while B-03 verified background delivery on an older emulator build. Whether UX-12 DEV shows the live transition on Pixel 11 Pro remains open. Source references include `ActivityModeControls.kt:225`, `ReminderBloc.kt:360`, `MainActivity.kt:276` and `:426`, `ReminderScheduler.kt:128`, `:373` and `:434`, `ActivityModeUiTest.kt:77`.
2. **High · Interaction · confirmed control effects, owner clarity check pending.** “Continue” can be offered before expiry and clears the deadline. “Extend” replaces the deadline from the moment of confirmation. “Stop” and “Complete” take effect from the management dialog, and closing it makes no change. The controls do not explain these differences inline. Keep existing transitions and test whether concise labels or one contextual instruction make the effects clear before activation. Source references include `ActivityModeControls.kt:171`, `ReminderDao.kt:290`.
3. **Medium · Accessibility / hierarchy · preliminary layout concern.** The Home card uses theme tokens and stacks for enlarged text. It truncates long identities after two lines, while the management dialog can show the full title. The changing status is plain text without an explicit live-region announcement. The management actions use fixed rows and the start picker uses a scrollable body with wrapping presets. Check focus order, effective targets, enlarged-text wrapping and keyboard clearance before selecting a visual change. Consider announcing only meaningful status changes rather than each countdown tick. Full live TalkBack remains deferred. Source references include `ActivityModeControls.kt:176`, `:225` and `:301`, `ReminderDetailScreen.kt:187`.
4. **Medium · Feedback / theme · source gaps.** The in-app custom duration field marks invalid input and disables Use custom without explaining valid values. The notification extension uses the system dark setting independently of the app override and can silently re-enable Extend after a rejected duration while the request is still current. Verify the notification route only when delivered under current settings. Keep activity status and validation factual. Existing Home and Task Details personality stays in surrounding content, with no rotating message in the timer or management controls. Source references include `ActivityModeControls.kt:301`, `ActivityCheckActivity.kt:39`, `MainActivity.kt:355`, `ReminderDetailScreen.kt:59`.

**Owner-led Pixel 11 Pro checks on installed UX-12 DEV.** Use disposable tasks. Verify inactive Home and Start Task in Task Details, then start Custom minutes = 1 and keep Manage activity open through expiry. Capture the actively updated check-in or a lingering pending state and note whether the current check-in notification arrived. After recording the first result, close or background the app briefly and verify the same task and current state on return. Verify Continue clears the countdown, Extend starts a new deadline, Stop leaves the task pending, Complete finishes a separate test task, and cancelling a Switch tasks prompt leaves the original session active. Test a long title, enlarged text, app light/dark, numeric keyboard, and surrounding contextual copy. If a notification arrives with existing settings, tap its body to check the extension dialog. Request one active and one due or lingering-pending capture, plus evidence of any genuine layout issue. A notification-dependent route cannot be verified if the notification does not arrive with the current configuration. Permission variants, guaranteed alarm delivery, controlled lifecycle faults and full TalkBack are outside routine owner testing.

**Owner decisions.** Review the live deadline evidence first. If Room-backed status advances correctly, consider a bounded copy and accessibility refinement for control effects, validation and the check-due announcement. Approve any implementation separately and approve mockups before substantial visual changes. If pending persists or the display updates only after navigation, scope a separate authorized alarm/reconciliation diagnostic before deciding on changes. The Work Period END ledger remains a separate open release gate. Prior dispositions, including dark-mode secondary date text contrast, remain in force.

**UX-13 owner review.** On Pixel 11 Pro, the owner confirmed that the countdown operates and a one-minute activity delivered the expected check-in notification at expiry. The owner accepted the existing notification presentation and behavior and approved the shared management popup direction. This is delivery evidence. The notification actions and continuously open dialog's live transition were not verified. Carry the in-app observation into UX-14 owner verification.

### TSKR-V3-UX-14 · Activity Mode management refinement

**Verdict · PASS WITH OBSERVATIONS, owner-accepted and closed.** Owner manual testing on Pixel 11 Pro and the owner screenshots support visual acceptance of the management popup. Existing check-in notification delivery is confirmed. Individual check-in notification actions and the continuously open dialog transition remain unverified. Carry minor dark-mode secondary text contrast to final accessibility review. The shared Home and Task Details management dialog shows a wrapping task title, prominent timer and scrollable controls with clear effects. Complete marks the task completed, Extend replaces the deadline, Continue clears it, and Stop leaves the task pending. Untimed sessions use Set timer through the existing extension action. Close keeps the activity running. Calm status text and a polite live region distinguish timed, untimed, pending and canonical due states without announcing timer ticks. Custom duration retains its limits and offers inline error feedback and draft retention within the current task or management entry.

**Engineering verification.** Ten targeted JVM tests passed for presentation state, countdown formatting, duration limits and the existing session lifecycle. The updated Activity Mode Android UI test compiled. It was not executed. The signed debug APK built at `app/build/outputs/apk/debug/app-debug.apk` (`com.brixavier.tskr.debug`, 2.2.0/13). Its signer matches the prior DEV artifact. The scheduler, check-in notification and protected editor source are unchanged. Room remains at 22.

**Owner handoff.** Check countdown, close without stopping, keep the dialog open through a one-minute expiry, and confirm the existing notification still arrives. Verify Extend, Continue, Set timer, Stop with the task pending, and Complete on a separate task. Check long titles, custom keyboard, light/dark and enlarged text. Request timed, untimed and due popup screenshots, plus any real issue. The owner separately authorized and completed the DEV update and visual review. Full live TalkBack, secondary date contrast and the separate Work Period END ledger release gate remain open.

### Activity Mode ongoing notification and Live Updates · Feasibility only

**Standard notification.** The project has minSdk 26, compile and target SDK 37, and AndroidX Core 1.17. Use a native notification chronometer for a user-started timed session. Derive its wall-display anchor from a fresh time sample plus the canonical remaining time, which uses monotonic time within the same boot and the persisted wall deadline for recovery. System UI renders the countdown without app ticks. Use a separate low-importance status channel and tag, private visibility with a generic public version, and the existing notification permission flow. Untimed sessions can show a standard ongoing status without a clock. Rendering alone requires no foreground service, new background schedule, SDK or dependency upgrade, or database migration. [NotificationCompat builder](https://developer.android.com/reference/androidx/core/app/NotificationCompat.Builder) · [Notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission)

**Live Updates.** Android exposes promotion requests and checks from API 36. Core 1.17 has `setRequestPromotedOngoing`. The current Live Updates guidance requires declaring `POST_PROMOTED_NOTIFICATIONS` as well as honoring ordinary notification permission. The manifest reference lists the promotion permission from Android version 36.1. Standard, BigText, Call, Progress and Metric styles can qualify subject to platform availability. Use a standard native template with an ongoing flag, a title and a channel above minimum importance. Eligibility alone gives no guarantee. Check device support, `canPostPromotedNotifications()`, `hasPromotableCharacteristics()` and actual promotion. Drawer, lock-screen and status-chip treatment depends on OS, OEM and user settings. A positive chronometer may appear in a chip where space permits. Eligible user-initiated timed sessions may request promotion. Fall back to the same standard countdown when promotion is unavailable or declined. [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update) · [Permission reference](https://developer.android.com/reference/android/Manifest.permission#POST_PROMOTED_NOTIFICATIONS) · [Promotion availability](https://developer.android.com/reference/android/app/NotificationManager#canPostPromotedNotifications())

**Proposed integration, awaiting separate authorization.** Reconcile a single status notification after committed session transitions and through existing startup, alarm and recovery entry points. An extension updates the same identity. Continue clears clock and promotion. At canonical CHECK_DUE remove status and leave the existing check-in notification in charge. Stop and completion cancel status, and a switch replaces it. Use a safe display-only timeout if delivery lags at zero, with no completion or check-due write inferred from that timeout. Re-read the active session on restoration and on immutable notification taps. Carry the exact session and occurrence identifiers in the tap route, reject stale requests, and keep mutation actions inside the current management UI for the first increment. Serialize presentation updates and verify extension, replacement, dismissal, permission changes, startup and reboot without duplicate or stale status. Honor a dismissal for the active session and keep sensitive task text off public surfaces. With notifications denied, keep in-app behavior. Start with standard status and fallback, then validate optional Android promotion with compatible owner-approved runtime evidence. The proposal needs separate approval for the channel, route, reconciliation hooks and any promotion manifest change. No new entitlement restriction is proposed. No notification implementation started.

### TSKR-V3-UX-15 · Activity Mode ongoing notifications and Live Updates

**Accepted baseline.** UX-13 is closed as COMPLETE WITH FINDINGS and UX-14 as PASS WITH OBSERVATIONS. Their consolidated checkpoint `f25547d63b0a5466c623258d2723d9774d78914d` was pushed and independently verified on origin/v3-development. The owner authorized UX-15A followed by UX-15B. The owner accepted UX-15A and UX-15B as PASS and formally closed the Activity Mode UX and notification enhancement scope.

**UX-15A · Standard status implemented.** One distinct status tag on a silent, low-importance Activity Mode status channel displays the current task with a native countdown derived from Room's canonical time sample, or untimed working status. Extension and Set timer replace the presentation, Continue removes the clock, and check-in due, Stop and Complete clear the status. Switching replaces the same card. A system display timeout prevents a stale countdown from lingering if the authoritative transition is delayed. It performs no task or session transition. The existing check-in notification keeps its identity, channel, actions and timing.

**Integration and privacy.** The existing scheduler drain emits a conflated, non-blocking presentation refresh after releasing its alarm lock. The publisher serializes refreshes, reads the current Room session and eligibility, and deduplicates equivalent cards. Existing foreground, alarm and recovery paths drive reconciliation. Notification errors cannot block the core lifecycle. Immutable, exact session and occurrence identities gate notification taps and dismissals. One shared management popup can open over the current screen without discarding navigation or editor drafts. Stale taps leave the existing destination unchanged. A delivered dismissal intent suppresses status for that session via local preferences with no Room migration. Process death before a dismissal is recorded remains best-effort. Lock-screen privacy uses a generic public version and no private status-chip text. Existing Android permission and channel settings control ordinary posting.

**UX-15B · Native promotion implemented with standard fallback.** Min SDK 26, compile/target SDK 37 and AndroidX Core 1.17 remain unchanged. The manifest adds the documented `POST_PROMOTED_NOTIFICATIONS` permission. Only active timed sessions with time remaining request promotion when API 36+ support, effective permission, app eligibility and notification characteristics permit. The OS can still decline or demote the same card. Continued untimed activities use standard status. The same card provides fallback when promotion is unavailable. No additional foreground service, timer, alarm, polling, database state, dependency, SDK change or entitlement was introduced. [Android Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update) · [Android promotion permission](https://developer.android.com/reference/android/Manifest.permission#POST_PROMOTED_NOTIFICATIONS)

**Engineering verification.** UX-15A passed 13 focused JVM tests before promotion was added. The completed UX-15A and UX-15B passed 18 focused JVM tests, covering deadline derivation, lifecycle mapping, identity and dismissal, idempotence, permission and promotion guards, and the existing lifecycle and presentation checks. Android test sources compiled. The existing package and signer were verified on the one final signed debug APK at `app/build/outputs/apk/debug/app-debug.apk` (`com.brixavier.tskr.debug`, 2.2.0/13). No emulator or phone interaction. The scoped scheduler diff contains only the presentation enqueue after the alarm drain. Room schema 22, the protected editor and V2 tracked files remain unchanged.

**Owner verification · Pixel 11 Pro DEV.** The owner reported all 19 manual checks passed. Screenshots supplied as owner evidence show the native countdown chip while using a separate Bible reading app. Acceptance covers the standard card, native countdown and promotion, exact Manage routing, timed and untimed displays, Extend, Continue and Set timer, separate check-in delivery without duplication, Stop and Complete cleanup, switching, background and foreground, dismissal, standard fallback, in-app operation with the status channel disabled, lock-screen privacy, and restored notification settings. These are owner-reported device results. Engineering test and build evidence is recorded above.

**Observation dispositions.** The owner verified the live in-app transition to Check-in due and closed the previous UX-02/UX-13 observation. Existing notification delivery was verified. Individual check-in notification actions remain outside that result where evidence did not establish them. Carry full live TalkBack and dark-mode Calendar secondary date text and Activity Mode secondary action contrast into final accessibility review. The Work Period END alarm ledger remains a separate open release gate.

### Phase 6 · Bounded release-readiness assessment

**Assessment complete · production acceptance pending.** Phase 6, V3 production readiness, is the next existing roadmap item. UX-15A and UX-15B owner acceptance was consolidated at `fc77db0ca7499c96b664e23ba314b958a7bf8b48` and verified directly on origin/v3-development. This assessment reviewed source and existing evidence only. No new identifier, implementation, build, device work or verification run.

- **A · Release-blocking at assessment.** The Work Period END reminder ledger was subsequently closed by owner acceptance. See the Phase 6 gate closure below. Other release requirements remain in force.
- **B · Required before production acceptance.** Confirm the supported installed upgrade floor, migration integrity and local backup/device recovery. Reuse existing Room, recurrence, completion/restore, Activity check delivery, Work Period alarm, backup and editor evidence. Add targeted release-candidate verification for ordinary and Work Period reminder delivery, audibility, recovery across reboot/update/process death and permission/time-zone changes, Activity Mode cleanup and remaining check-in actions, exact recurring occurrence identity, completion/restore, and protected rich-text persistence and toolbar behavior. Consolidate live TalkBack across representative navigation, dialogs, timing/status and recovery flows, including focus restoration, actionable labels, non-color cues and enlarged text. Confirm offline Free/Plus boundaries and applicable production permissions, consent, release signing, versioning, lint/R8, exact upload provenance and owner rollout approval. Billing and subscription lifecycle verification applies if shipping.
- **C · Accepted non-blocking observations.** Week spacing stays accepted. Low-priority Calendar dark-mode secondary date contrast and Activity Mode dark-mode secondary action contrast carry into the same final accessibility pass. Preserve accepted scopes and other recorded dispositions. Reopen individual surfaces only for evidenced release issues.
- **D · Deferred or external.** Gemini preview access and publishing remain under V3-E and do not gate core V3. Cloud backup, accounts, synchronization and safe replacement retain their existing holds or authorization gates. V3-A entitlement and commercial configuration choices remain subject to the approved shipping scope and owner decisions. No publishing or release artifact is authorized here.

**END gate source trace.** In `PlanWorkPeriodsIntegrationTest.kt:57`, the original fixture creates a nonrecurring eligible DateOnly task spanning yesterday through three days ahead, with END enabled for local noon on the final day. It saves through TaskEditor and starts an Activity session. The prior two builds fail at the first ledger lookup at line 95, after opening that task, before moving it to another Plan, clearing it or assigning it back. The later checks at lines 96–105 should preserve exact identity, range, Activity session and the reconciled END ledger. `WorkPeriodDao.kt:140` validates and upserts the END configuration. `WorkPeriodReminder.kt:44` installs the configuration triggers that should create a dirty WORK_PERIOD_END row for the occurrence at save time. The production creation callback and schema-22 path install them. `ReminderScheduler.kt:284` resolves an eligible configuration to a deadline, schedules exact when allowed and falls back otherwise. Missing exact access or notification permission alone does not account for the missing initial row. The exact-app-op retry still failed and the earlier probe did not retain detailed state.

**Smallest next work package · approval required.** Start with one focused Robolectric Room reproduction using the production alarm schema callback and the same date-only configuration. Reuse the existing WorkPeriodEditorTransactionTest fixture/assertions as a reference. Use one synthetic pending task, two disposable Plans and the Activity session only to check the original invariant. Record occurrence ID, local range/time and zone, eligibility, effective trigger SQL, END config and the ledger immediately after save and after starting the session. A missing config points to fixture or persistence. An END row with a missing or ineffective trigger points to database provenance or trigger behavior. If insertion is sound, compare it before and after reconciliation and reassignment. A change after insertion directs investigation to that operation. Reproduce the original unrelated completion step only if the minimal fixture does not explain the failure. A passing host test bounds the failure and cannot verify Android permissions or registration.

**Conditional Pixel_4 API 35 probe.** Authorize one isolated session only if host evidence leaves platform reconciliation or the original production path unresolved. Use a disposable debug database and the same synthetic fixture. Preserve raw instrumentation stdout/stderr and exit status from the outset, including when an assertion fails. Require named snapshots immediately after save, after Activity start, and after explicitly awaited reconciliation. Record SQLite trigger SQL, occurrence eligibility, END local time/resolved epoch, ledger generation/dirty/claim/publication state, effective exact-alarm capability and app-op, notification permission/channel, and the matching platform registration. Absence before reconciliation is a fixture/trigger/persistence result. A present row with no eligible registration after successful reconciliation points to eligibility, permission handling or scheduling. Continue to Plan reassignment, removal and restore only once the row exists. Verify the same eligible occurrence, range, session and stable END ledger and registration across those actions. Missing required evidence, unexpected row loss, or changed invariants keeps the gate open. A passing probe still needs owner disposition. Always remove synthetic rows/alarms or temporary debug packages and restore any changed settings. This probe is needed only for actual Android behavior or the production integration path that a JVM test cannot establish.

### Phase 6 · Work Period END ledger diagnostic

**Owner disposition.** The owner accepted the Phase 6 readiness classifications and authorized a focused Robolectric Room reproduction with one conditional Pixel_4 API 35 session. The Work Period END ledger remains an **OPEN RELEASE GATE** pending owner disposition.

- **Robolectric · PASS (1 focused test).** The production schema callback initialized schema 22 and installed the END configuration triggers. A single date-only Work Period (Jan 4–8, 2027, UTC), with END set to local noon on Jan 8, produced an eligible occurrence, a persisted END configuration and one dirty END ledger row immediately after TaskEditor saved, before reconciliation. The existing scheduler resolved noon, applied the row and recorded one matching registration in Robolectric's AlarmManager shadow. Reassigning the task to the second Plan, clearing it and assigning it back preserved the task and occurrence, inclusive range, END configuration, Activity session and applied ledger/registration identity. The synthetic rows and shadow alarm were removed.
- **Pixel_4 API 35 · save boundary PASS, probe FAIL at synchronization assertion.** The production on-disk schema 22 contained the same triggers. A fresh DEV install saved an eligible date-only occurrence with END on the final day at noon and one dirty ledger row before reconciliation. Effective exact-alarm capability was false, the app-op was at its default and notifications were disabled. By the first post-Activity snapshot, the same END identity was present with its resolved deadline, a new generation and a clean ledger. This matches the scheduler's apply path, but the probe's assertion that the row would remain dirty until its own drain failed. The post-apply Android registration, exact-permission path and reassignment were not verified. No live delivery was tested. The synthetic fixture and both temporary packages were removed, no alarm entries for the DEV package remained in the cleanup check, and no settings or permissions were changed. The unfiltered instrumentation output and relevant logcat were retained outside Git.
- **Original failure · cause inconclusive.** Neither fixture reproduced the historical missing row. The results establish save-time materialization on these fresh databases, independent of effective exact-alarm access. They do not rule out the older database/environment or a later transition in the original mixed-task flow. Its first lookup occurs after launching the app and completing a different overdue Work Period. The smallest follow-up, if authorized, is one focused replay of that path with occurrence-scoped snapshots after save, Activity start, foreground reconciliation and the unrelated completion. Synchronize on the applied row for platform registration and reassignment checks, and keep the original non-null assertion. Review the first transition that loses the row before proposing a test correction or production fix.

### Phase 6 · Original mixed-task END ledger replay

**Owner disposition.** The owner accepted the preceding Phase 6 diagnostic as **COMPLETE WITH FINDINGS** and authorized one replay of the original mixed-task test. The Work Period END ledger remains an **OPEN RELEASE GATE**.

- **Replay · INCONCLUSIVE.** The focused test APK compiled and targeted the existing signed DEV APK with the same signer. On the verified Pixel_4 API 35, one invocation of `PlanWorkPeriodsIntegrationTest.productionPlanShowsMixedTasksAndKeepsPeriodOwnershipAcrossActions` ended with `shortMsg=Process crashed.` and instrumentation code `0`. The shell exit code was also `0`. The runner emitted no checkpoint or test result, so even database initialization was not observed in this session. The original non-null assertion, all ledger transitions, reassignment, effective alarm capability, platform registration and delivery are **NOT VERIFIED** for this replay. The retained logs do not identify the crash cause. The earlier host and Android save-time findings remain valid.
- **Scope and evidence.** The test-only observations preserve the original fixture and action order, including the non-null lookup after unrelated completion. Full instrumentation output and relevant Android logs were retained outside Git. Neither temporary package remained after cleanup, and the emulator reported no remaining DEV alarm or notification records. The isolated read-only instance shut down. No device-level settings or app-ops were changed.
- **Next owner decision.** If a further replay is authorized, capture crash, events, main and system logs from before instrumentation launch and retain runner-start and process-exit evidence. Use the same focused method only. First establish whether the runner reaches the test body, then interpret ledger snapshots. No ledger cause or remediation is established by this attempt.

### Phase 6 · Final crash-aware mixed-task diagnostic

**Owner disposition.** The owner accepted the preceding mixed-task replay as **INCONCLUSIVE**, retained the earlier successful evidence, and authorized one final crash-aware replay. The Work Period END ledger remains an **OPEN RELEASE GATE**.

- **Replay · PASS (1 focused Android test).** On a fresh DEV install on verified Pixel_4 API 35, `AndroidJUnitRunner` started the original mixed-task test. Instance creation, the production Room handle, test-body entry and actual schema-22 initialization were observed. The preceding crash did not recur. Android process-exit history attributes this run's DEV process termination to the runner finishing instrumentation. The preceding crash cause remains unknown.
- **Ledger · PASS in this run.** With exact-alarm capability unavailable, the original date-only occurrence persisted final-day noon END configuration and one ledger row at save. Activity startup preserved the row. Foreground reconciliation resolved the deadline and applied a new generation for the same identity. Completing the unrelated overdue occurrence preserved the target's range, Activity session and applied ledger. The unchanged non-null assertion passed. Plan A → Plan B → unassigned → Plan A preserved the task and occurrence identities, inclusive range, END configuration, Activity session and applied ledger without duplicate END rows. The historical missing-row failure did not reproduce.
- **Platform and cleanup.** A matching PendingIntent existed before and after reassignment. The platform dumps did not expose a matching AlarmManager entry, leaving actual fallback registration **NOT VERIFIED**. Delivery and audibility were outside this replay and remain unverified. Raw instrumentation stdout/stderr, continuous main/system/crash/events logcat, and Android process-exit information were retained outside Git. The test verified fixture cleanup. Both disposable packages were removed, the cleanup check found no DEV alarm or notification records, and the isolated emulator was shut down. Device settings and app-ops were unchanged.
- **Next owner decision.** Review the Android ledger and reassignment result as established under the tested fresh-install conditions. If needed for release acceptance, separately authorize one owner-led DEV check of a synthetic END reminder through delivery and audibility on the Pixel 11 Pro, recording the effective alarm and notification conditions. Platform registration requires direct evidence if needed as a distinct release criterion. No further emulator replay or remediation is authorized.

### Phase 6 · Owner-led Work Period END delivery verification

**Owner disposition.** The owner accepted the final mixed-task replay as **PASS** and accepted ledger creation, reconciliation and reassignment under the tested fresh-install conditions. Historical missing-ledger failure is **NOT REPRODUCED**. The prior instrumentation crash cause is **UNKNOWN**. Emulator reproduction is closed. The owner authorized preparation of one bounded Pixel 11 Pro check. At that handoff, physical-device verification was pending. See the subsequent owner-accepted result and gate closure below.

- **Accepted engineering evidence.** The Robolectric and isolated Android evidence remains in force. The final Pixel_4 API 35 mixed-task replay passed one test in 53.421 seconds. Schema 22 and the relevant triggers were observed. One END row materialized at save, with zero conflicting END rows. Activity startup preserved it, and foreground reconciliation resolved the configured deadline and changed its generation once. The unrelated completion and original non-null assertion passed. Plan A → Plan B → unassigned → Plan A preserved task and occurrence identities, range, END configuration, Activity session and applied ledger generation. The matching PendingIntent existed before and after reassignment. Android recorded normal test completion. Exact-alarm capability was unavailable and notifications were disabled at initialization. Android registration, delivery and audibility remain unverified. Existing raw evidence and test-only diagnostics are retained.
- **DEV readiness.** The signed existing debug APK is `com.brixavier.tskr.debug` 2.2.0 (13) with the expected local debug signer, matching the instrumentation signer recorded during the final replay. It is at the recorded UX-15 engineering build path and was reused for the replay at the accepted checkpoint. Its SHA-256 is `D7947C90562F12BC92EE5398A9786ED8154B61D80EF2B49BDCB88D3519201A84`. Production source and build configuration have no changes relative to that checkpoint. The installed APK was not independently hashed. Reuse the installed owner-verified DEV build if the owner confirms it has not been replaced. If uncertain, obtain separate authorization for a read-only installed package, signer and APK hash comparison before relying on it. No rebuild or installation was performed.
- **Owner fixture and acceptance.** Confirm Tsk.R DEV notifications and its audible Default Reminder Alerts channel, notification volume, Do Not Disturb, local clock and exact-alarm access in ordinary Android settings. Create one pending, nonrecurring Normal date-only Work Period named Phase 6 – END Test, from today through today, with only END enabled at a selected local time 5–10 minutes ahead. Reopen it and check that the dates and END time survive assignment to disposable Plan A, then Plan B, then Plan A. Leave the app normally, lock the phone before the deadline, record arrival and audibility, and observe for duplicates for five minutes after arrival. If absent at five minutes past due with exact access confirmed, report the scheduled time and device conditions. Without exact access, the existing inexact fallback can be delayed and the short test window does not establish a delivery failure. The reminder is a private notification, and delivery leaves the task pending. Verify the range and Plan, dismiss the notification, remove only disposable records and restore any settings adjusted for the test. Keep just the saved configuration and delivered notification screenshots, with owner confirmation of arrival, sound, reassignment, duplicate check, task state and cleanup. Final acceptance applies to the tested build and device conditions. Other Phase 6 gates and deferred observations remain in force.

### Phase 6 · Work Period END reminder gate closure

**CLOSED — OWNER ACCEPTED · PASS WITH OBSERVATIONS.** The accepted evidence combines the focused Robolectric production-callback test, the isolated on-disk Android save-time probe, the final mixed-task replay (Pixel_4 API 35, one test in 53.421 seconds) and the owner-led Pixel 11 Pro check. Emulator reproduction and the END diagnostic scope are closed.

- **Engineering evidence.** The production schema-22 triggers persisted the configured END and created exactly one matching ledger row with no conflicts. Activity startup and completion of the unrelated overdue task preserved the target. Foreground reconciliation resolved the deadline and changed the ledger generation. The original non-null assertion passed. Plan A → Plan B → unassigned → Plan A preserved the task, occurrence, inclusive range, END configuration, Activity session and applied ledger generation. A matching PendingIntent existed before and after reassignment. Instrumentation terminated normally.
- **Owner-reported evidence · PASS.** On Pixel 11 Pro with the previously accepted Tsk.R DEV environment, the owner confirmed delivery at the intended time, audible sound, preserved configuration and reassignment, no unintended duplicate, expected task state and successful cleanup. The installed phone APK was not independently fingerprinted.
- **Screenshot evidence, as described by the owner.** Tsk.R DEV displayed a Work Period deadline notification for **Test 7** with Start Task, Complete and Snooze actions. The visible device clock read 11:35 on Monday, 21 December 2026. The screenshot description does not establish the exact arrival time, screen lock state, audibility or cleanup.
- **Non-blocking observations.** Historical missing END row **NOT REPRODUCED**. Earlier instrumentation crash cause **UNKNOWN**, with no recurrence in the final replay. Emulator AlarmManager registration **NOT DIRECTLY VERIFIED**. The PendingIntent and applied ledger are distinct from platform registration. Physical-device delivery is functional evidence under those test conditions. General notification reliability, upgrade compatibility, other Phase 6 checks and deferred accessibility remain open.
- **Checkpoint scope.** Retain the Robolectric test and the original Android test with transition diagnostics and its unchanged non-null assertion. Large raw logs and device evidence stay outside source control. No production remediation or additional runtime verification was performed for closure.

### Phase 6 · Migration verification and data integrity

**Owner-authorized source assessment complete · upgrade verification in progress · production readiness pending.** This is the existing Phase 6 migration verification and data-integrity item. The preceding END gate closure and retained tests were committed at `7d3aee56a45bc2cbac236af19e1c41e4336fabeb` and verified directly on `origin/v3-development`. No additional runtime verification was performed.

- **Production provenance and upgrade floor · UNKNOWN / evidence required.** The recorded Play production app is `com.brixavier.tskr` 2.2.0 (13). The subsequent owner-accepted screenshot establishes full rollout. The existing V2 release AAB still matches the recorded SHA-256 `9FDDE152DFA0C15AF3038A788B0BAB274550FF3D673D915C633733DD72244286`. The prior Bundletool check established its package and version. Offline inspection of its generated Room open delegate confirms schema **15**, agreeing with reconstructed `v2.2.0` source. The Play-served artifact-to-AAB link and the oldest supported installed version are unverified. Local tags show schema 6 at 1.0.2 (5) and schema 14 at 2.0.0 (6) and 2.1.1 (8). These are source candidates, not a support policy or evidence that every tag shipped. V3 DEV uses `com.brixavier.tskr.debug` and Room **22**.
- **Migration and data integrity · existing fixture coverage, release verification required.** `ReminderDatabase.kt` explicitly registers adjacent migrations 6→22, including 15→22 and 14→22. No auto-migration or destructive fallback is configured. Exports 16–22 and the migration implementation are unchanged since the accepted F-01-R01 evidence. The 21→22 rebuild stages the dependent Work Period tables before replacing parent tables, copies IDs and data, restores indices, schedule guards and alarm/Work Period triggers, and checks foreign keys. Plan, document, step, session and existing ledger tables stay in place during that rebuild. Activity triggers already installed at 18→19 remain, and the fresh-create callback installs them along with the other triggers. New task creation timestamps remain null for legacy records. Existing populated fixture evidence covers 14–21 and a representative 6→22 path, including schedules, pending/completed history, recurrence IDs and anchors where known, snoozes, checklists, Plan links and saved notes, existing Work Period/session state where applicable, and Room/FK validation. The source review found no disconnected path for schemas 6–22. Full preservation for a fixture tied to the served artifact remains unverified, including committed rich-text round-trip, legacy history coverage in Insights and same-package preference/entitlement behavior where applicable. Schema 15 predates V3 Work Period and Activity tables. These begin empty on that path.
- **Post-upgrade alerts and recovery · required before production acceptance.** The 17→18 and 18→19 migrations seed eligible ledger owners, and the package-replacement/boot receiver and foreground recovery reapply persisted state. The scheduler retires legacy tokens, validates current identity/generation, excludes completed or obsolete alerts and uses its existing exact/inexact behavior. This source path and accepted migration/recovery fixtures provide useful coverage. A signed in-place upgrade has not verified real token replacement, audible delivery, channel and preference continuity, or stale/duplicate behavior under the shipped source's permission settings. Historical unpersisted snoozes and unknown historical timestamps cannot be recovered. Keep this upgrade verification separate from the closed END investigation.
- **Backup boundary · V3 format covered, platform transfer pending.** V2.2 source exposes platform backup and has no app-owned portable task archive. V3 portable payload v1 remains versioned separately from Room and restores validated logical records transactionally into an empty eligible destination. Existing V3-I synthetic archive and local restore/reopen evidence stands. It does not cover V2 platform/device-transfer restoration into V3, all Android providers or entitlement transfer. Platform backup is enabled and no app-specific extraction rules were found. No backup or restoration was performed here.
- **Release metadata · blocking for upload as currently configured.** V3 production source still declares versionCode 13 for `com.brixavier.tskr`, which conflicts with the owner-reported production upload at 13. With that release record confirmed, V3 needs a new higher versionCode and compatible production app signing under separate release authorization. No version or signing changes were made. [Android versioning](https://developer.android.com/studio/publish/versioning)
- **Smallest next owner decision.** Provide the read-only Play release record for production 13 and an artifact reference or hash that can identify the served build, plus the oldest installed release the owner intends to support. Separately authorize one populated host-side Room migration check using a disposable fixture reproducing the confirmed production schema, with one older start only if the supported floor differs. Assert row/link and raw document parity, fresh versus upgraded schema/trigger contract, FK integrity and alarm owner/desired-state continuity. Reuse the existing migration coverage. Reserve a later isolated signed in-place upgrade for platform reminder, preferences and recovery behavior that the host cannot establish. No genuine user database is needed.

### Phase 6 · Homepage section order and populated Room 15→22 check

**Owner authorization.** Approve a layout-only follow-through to TSKR-V3-UX-02 and one populated host check under the existing Phase 6 migration verification and data-integrity item. Accepted UX scopes and the closed END reminder gate retain their dispositions.

- **Home · owner accepted.** The owner accepted the normal light-mode, normal dark-mode and active-session screenshots, the section order and existing ad slot. This is visual acceptance. The existing order is greeting (including motivation and streak), conditional active Activity Mode, Weekly Progress, At a Glance, Needs your attention, Loose Ends, Recurring Tasks, Plans and the existing ad slot. The code change moves only the existing attention item. A focused source check verified the order in both session conditions, one conditional Activity item, identical section content and callbacks, unchanged keys/list state, and the original ad slot. The signed DEV build passed as `com.brixavier.tskr.debug` 2.2.0 (13), with the same signer as the accepted DEV build. Its artifact is `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 `3FFABA83E4C6686908C04E530A685E129CE480B5DD8225D1375690530CC6AF34`. The owner separately authorized its data-preserving DEV update and visual review. The owner screenshot account of AdMob validator results on Home and Task Library is implementation evidence only. Task Library and the advertising implementation are unchanged.
- **Production evidence.** The owner accepts the supplied Play Console screenshot as evidence of 2.2.0 (13) at full production rollout. Visible uploads include 13 (2.2.0) and 12, 11 and 10 (2.1.1). Earlier upload visibility does not establish public rollout. The retained V2 AAB has Room 15, but its match to the exact Play-uploaded or served artifact and the oldest supported installed release remain unknown.
- **Populated Room 15→22 · owner-accepted PASS, one focused Robolectric test.** The fixture uses the five legacy table definitions, indices and Room identity taken from the retained, hash-verified V2 bundle's generated delegate. It seeds a synthetic recurring template, pending snoozed and completed occurrences, Plan, document and step, adapting the existing populated Android fixture. Room opened the on-disk fixture using the registered migrations and production schema callback. All legacy columns and row/link identities matched across the five tables. Integrity and FK checks were clean. Expected indices and triggers were present. The test exercised the schedule-pair guard and the occurrence ledger generation on a disposable schedule update. The eligible pending occurrence received a dirty ledger without creating one for the completed occurrence. Legacy creation time remained unknown, recurrence anchor and cutoff followed the migration contract, and Activity and Work Period tables started empty.
- **Pending release work.** This host result verifies the candidate schema and fixture. Signed in-place upgrade, production signing, notification/channel/permission continuity, platform alarm registration and post-update delivery and boot recovery remain device-level release checks. V3 release naming remains a proposal of 3.0.0 (14), subject to confirming 13 is the highest code used across applicable Play tracks and history. Version and signing configuration were not changed.
- **Authorized follow-through.** Consolidate the accepted Home and host migration work. The owner separately authorized a Home-only Activity Mode card layout refinement and read-only signed-upgrade feasibility assessment. Card implementation and owner visual acceptance are pending. Activity Mode behavior and UX-15 acceptance, deferred dark-mode/accessibility observations, exact artifact provenance and installed upgrade floor retain their dispositions.

### Phase 6 · Accepted Home checkpoint and Home Activity Mode card

**Accepted checkpoint.** The Home order, light/dark and active-session visual evidence, existing ad slot, and populated Room 15→22 host PASS were consolidated at `a0f6a5e3227e380d242f3f83e83cef373dbf5bcc` and directly verified on `origin/v3-development`. The worktree was clean at that checkpoint. The accepted migration test was not repeated.

**Home Activity Mode card · OWNER ACCEPTED — PASS.** Only the Home presentation now stacks the icon and wrapping task title above a centered countdown or status. The countdown uses the Material display role at 36 sp where space allows, semibold tabular figures, and the on-surface color. It can fit smaller constraints and preserves hour formatting. The existing time source, timed, untimed, pending and due labels, accessibility announcement behavior and Manage activity action are unchanged. The management popup, Task Details, scheduling, Live Updates and notifications retain their existing implementations. Deferred contrast observations remain for final accessibility review. All four focused Activity presentation tests passed. One signed DEV APK built at `app/build/outputs/apk/debug/app-debug.apk`, `com.brixavier.tskr.debug` 2.2.0 (13), with the accepted DEV signer and SHA-256 `58BCFEF14C0A0062AD6EE983847780488467B975117451FEF26EF4F8F28BAEDD`. No installation or device verification. Check light/dark, enlarged text and a long task title, timed/untimed/due status, Manage activity, accepted Home order and Live Updates. Request one timed Home screenshot and any issue evidence.

### Phase 6 · Signed upgrade feasibility and provenance

**Read-only assessment complete · runtime verification pending.** The owner-provided Play Console evidence establishes full rollout of `com.brixavier.tskr` 2.2.0 (13). The exact served artifact, the Play app-signing certificate and the oldest supported installed release remain unverified. V3 still declares 2.2.0 (13), with the `.debug` suffix for DEV only. Release 3.0.0 (14) remains proposed, contingent on applicable Play version history and separate authorization.

- **Retained release artifacts.** The V2.2 AAB is `com.brixavier.tskr` 2.2.0 (13), compiled Room 15, and matches the prior SHA-256 `9FDDE152DFA0C15AF3038A788B0BAB274550FF3D673D915C633733DD72244286`. The local signed V2 release APK is 2.1.1 (12), also compiled Room 15, with SHA-256 `1E1367A7D5F05B5B01ED4E788FFC1F28EC9C3E92ADA4928BC81AD6909C57B0E0`. Its DEX differs from the AAB. Both local artifacts show certificate SHA-256 `802C044658DBA5B3A7C2EA2D98E5EFE5FCFF1DF41384203C5C53DB0083BFE664`, the retained upload signer. This does not establish the certificate used on Play-served APKs. The retained V3 release APK is unsigned, still at code 13, and has no current candidate provenance. [Play app signing](https://developer.android.com/studio/publish/app-signing) · [Versioning](https://developer.android.com/studio/publish/versioning)
- **Representative source.** The retained V2 debug APK at the V2 worktree's `app/build/outputs/apk/debug/app-debug.apk` is already installable. Its manifest identifies `com.brixavier.tskr` 2.2.0 (13), its compiled Room delegate confirms schema 15, and its SHA-256 is `6219A17FD1BC060017995243674910274D365530B9A64A8810909C879ABA594C`. Its debug signer SHA-256 `CF2B3CA7184C179836538579554A9B07B4E218F46A8A96BBEE519C9C873B6DB4` matches the current V3 DEV APK signer. The DEV APK has package `com.brixavier.tskr.debug`, so the two existing APKs cannot replace each other.
- **Smallest next test, separate authorization required.** Reuse that exact V2 debug APK and build one diagnostic V3 target from the accepted V3 source in an isolated checkout, with test-only `com.brixavier.tskr`, a higher test code such as 14, Room 22 and the same existing debug certificate. Record source/target hashes, manifest identities and signers before installing anything. Use one disposable Pixel_4 API 35 instance without a genuine Tsk.R install, account or database. Seed legacy pending and recurring tasks, completed history, snooze, notes/checklist and a Plan with a document. Snapshot synthetic rows and links, Room version, app UID, alarm/notification permissions and channel settings. Replace in place, compare the same records and settings, verify Room 22 and foreign keys, then check one pending reminder for recovery and duplicate/stale suppression across package replacement and an isolated reboot. Remove only the disposable fixtures and package and verify cleanup. This would evidence a signed local update and Android behavior for the tested device/settings. It leaves release/R8, Play signing and distribution, exact served provenance and older source versions open.
- **Release and Play alternatives.** An isolated release-variant test can generate installable APKs from the retained V2 code-13 AAB with Bundletool and use a current V3 release target with the same explicitly authorized test signer. This covers release packaging without proving Play signing. An authentic production upgrade requires a verified Play-signed v13 source (or production artifact record linked to it) and a higher-code target with the compatible Play app-signing identity on an isolated approved path. Request the public Play app-signing certificate fingerprint and the served artifact reference or hash, plus the owner's supported floor. No keys, signing configuration, builds or installations were undertaken for this assessment. [Bundletool](https://developer.android.com/tools/bundletool)

### Phase 6 · Activity card device handoff and isolated signed upgrade attempt

**Owner decisions.** The four successful Activity Mode presentation tests are accepted. The signed upgrade feasibility assessment is accepted as **COMPLETE WITH FINDINGS**. The owner authorized a data-preserving DEV update and one isolated local signed upgrade sequence. Activity card visual acceptance remains **PENDING OWNER VERIFICATION**.

- **Pixel 11 Pro DEV update · PASS.** The existing Activity card APK was confirmed as `com.brixavier.tskr.debug` 2.2.0 (13), SHA-256 `58BCFEF14C0A0062AD6EE983847780488467B975117451FEF26EF4F8F28BAEDD`. Its signer matched the installed DEV APK. Targeted in-place installation succeeded and the installed APK hash and original DEV UID were verified. Production Tsk.R and device permissions/settings were untouched. No app scenarios were run on the phone.
- **Local upgrade artifacts.** The retained V2 debug APK at the V2 worktree's `app/build/outputs/apk/debug/app-debug.apk` is `com.brixavier.tskr` 2.2.0 (13), compiled Room 15, SHA-256 `6219A17FD1BC060017995243674910274D365530B9A64A8810909C879ABA594C`. The isolated V3 debug target is `LOCAL-UPGRADE-TEST-ONLY/V3-ONLY-Pixel4-room22-code14.apk`, same package, 2.2.0-local-upgrade (14), compiled Room 22, SHA-256 `F1BE90C2F02CF882D74ACBC54B682DAFD6F2DBE7265BDD4015622309C971D94E`. Both share the verified debug certificate and use sample AdMob configuration. Resolved provider authorities were checked. Neither the permanent configuration nor the normal DEV APK was changed. Exact Play artifact provenance and Play signing compatibility remain unverified.
- **One Pixel_4 API 35 sequence · INCONCLUSIVE at V2 initialization preflight.** The isolated emulator had no existing target package. V2 installed at code 13 and Android displayed its normal MainActivity. The app-initialized `databases/reminder_database` file was absent through the bounded 35-second post-launch wait. The retained V2 source gates the first Room consumer behind Welcome and What's New, so fresh-install onboarding is the likely harness prerequisite. The capture does not independently establish the displayed onboarding page. No fixture helper was installed, no synthetic records were written and the V3 package was not installed. Actual replacement, migration integrity, notification settings continuity, reminder recovery, and duplicate prevention are **NOT VERIFIED**. The accepted host migration PASS stands. No production migration defect was established.
- **Cleanup and next decision.** Stopped at the first failed prerequisite without retry. Removed disposable V2 and verified no target package, alarm or notification record remained. Shut down the read-only AVD without modifying permissions, app-ops or clock. Removed the isolated source/build tree and temporary Gradle config. The helper source, artifact digests and timestamped raw ADB/logcat evidence are retained outside Git. If separately authorized, reuse the verified artifacts in one fresh isolated run that completes ordinary V2 Welcome and What's New and verifies actual Room 15 before seeding and replacing. Keep exact Play provenance, production signing, the installed support floor and remaining Phase 6 checks open. The Work Period END gate stays closed.

### Phase 6 · Onboarding-aware signed upgrade

**Owner decisions.** The owner accepted the prior Pixel 11 Pro DEV update as PASS and the earlier isolated upgrade attempt as INCONCLUSIVE. They authorized one onboarding-aware retry using both retained, hash-verified application APKs and the approved six-page What's New in V3 introduction. Activity card visual acceptance remains pending.

**Isolated local upgrade · OWNER ACCEPTED — PASS WITH OBSERVATIONS.** On Pixel_4 API 35, ordinary Welcome, setup and V2 Skip actions reached Home without altering permissions or onboarding preferences. The app created its database, and the read-only readiness snapshot confirmed Room 15 and both existing onboarding markers before synthetic seeding. The existing schema-15 fixture helper was adapted to remove preference writes. Android replaced signed V2 code 13 with the same-package, compatible debug-signed V3 code 14 and retained its app ID. The updated MainActivity reached Home and Room 22. All legacy columns matched across two tasks, three occurrences, one Plan, one document and one Plan step. SQLite integrity and foreign keys passed. Expected indices and triggers were present, and no unsupported V3 records were synthesized.

**Reminders and limits.** The pending point and snoozed occurrences were the only applied ledger owners. AlarmManager listed two inexact wakeup alarms for the package at the expected point and snooze times, with no duplicate or completed-task alarm in the snapshot. The platform dump did not expose occurrence IDs. Legacy alarm retirement is **NOT VERIFIED** because the before snapshot had no registered legacy app alarm. Exact-alarm recovery is **NOT VERIFIED** because exact-alarm access was unavailable before and after. Notification delivery and audibility are **NOT VERIFIED**. Notifications were unavailable and there were no channels to compare. The ordinary UI task-creation path was not separately exercised by this run. This result applies to the retained pre-introduction APKs and leaves Play artifact provenance, production signing, the installed upgrade floor and integrated onboarding upgrade verification open.

**Cleanup.** Both disposable packages were removed and no active notification record was reported. The final alarm scan returned a package-name mention. This remains an **UNCLASSIFIED** observation because the retained evidence cannot establish whether it was active or historical. The read-only emulator shut down and discarded its session. No time, permission or app-op changes were made. Timestamped unfiltered logs, hierarchy checkpoints, hashes and synthetic snapshots were retained outside Git. The temporary helper build files were removed. The prior host PASS and closed END gate remain in force.

### Phase 6 · What's New in V3

**OWNER ACCEPTED — PASS.** The owner-approved introduction reuses the Welcome and What's New architecture and Material You roles. Six English resource pages appear in order: I'm Back. Again.; Before You Forget…; Not Everything Takes Five Minutes; Activity Mode; Plans With Actual Progress; Look at You Making Progress. The layout retains the feature icon, title, personality copy, page indicators, and Back, Next, Skip and Get to Work controls. The page body can scroll independently, and the page index survives configuration recreation. The existing Settings entry replays the V3 pages and returns to Settings.

**Startup and recovery.** A fresh install retains the existing Welcome and setup before the V3 introduction. A returning V2 user retains completed Welcome and sees the V3 pages once. Skip and Get to Work persist distinct outcomes under the V3-specific marker before entering Home. Previously completed or skipped V3 introductions do not recur automatically. Legacy preference keys remain intact. The existing Room builder, foreground recovery, boot scheduling and notification entry logic are unchanged. The signed upgrade evidence above is for the retained artifact that predates this introduction.

**Engineering handoff · OWNER ACCEPTED.** All six focused onboarding tests passed and existing Android fixture sources compiled against the new marker. The content test reads the production page list and source strings because host tests do not package Android string resources. The signed DEV output is `app/build/outputs/apk/debug/app-debug.apk`, package `com.brixavier.tskr.debug` 2.2.0 (13), with the accepted signer and SHA-256 `82134269EEB4B35670EFB7435C92020D4C02BEA5FC8177DA8966F0AB87A696E0`. No emulator run or phone installation was performed for the new introduction. The Activity card's visual acceptance is separately pending.

**Next bounded decision.** Authorize a DEV in-place install separately and validate the returning-user introduction and existing Settings replay on Pixel 11 Pro. Use the replay to revisit pages without clearing data. Verify the alternate first-run exit path on a separately authorized disposable profile if required. After owner visual acceptance, keep integrated onboarding upgrade validation, exact Play provenance, production signing, the supported upgrade floor and release readiness open.

### Phase 6 · Combined DEV installation and owner verification

**DEV installation · PASS.** The owner authorized a data-preserving in-place update on Pixel 11 Pro. The installed package remains `com.brixavier.tskr.debug` 2.2.0 (13). The existing signed APK matched the combined Activity card and V3 introduction build record, SHA-256 `82134269EEB4B35670EFB7435C92020D4C02BEA5FC8177DA8966F0AB87A696E0`, and the installed DEV signer matched the accepted certificate. Android reported success. Post-install verification confirmed the same DEV UID, signer, package, version and exact APK hash. The update did not clear application data or inspect individual records. The production package and device settings were untouched.

**Combined owner verification · 18/18 PASS.** The owner accepted both visual scopes on Pixel 11 Pro. See the Phase 6 acceptance and design freeze entry below.

**Release boundary.** The signed local upgrade and all six onboarding tests are owner accepted under the recorded conditions. Integrated onboarding upgrade verification, exact Play artifact provenance, Play signing and upload-key readiness, and the oldest supported installed version remain open. Room stays at 22 and the END gate stays closed. Proposed 3.0.0 (14) remains subject to confirmation and authorization. No source, release configuration, artifact build or emulator changes were made for this installation. The owner subsequently authorized checkpoint consolidation.

### Phase 6 · Combined owner acceptance and V3 design freeze

**OWNER ACCEPTED — PASS.** The Home Activity Mode card refinement and What's New in V3 implementation are closed. On the verified DEV build `com.brixavier.tskr.debug` 2.2.0 (13), SHA-256 `82134269EEB4B35670EFB7435C92020D4C02BEA5FC8177DA8966F0AB87A696E0`, the owner reported **18/18 manual checks passed** on Pixel 11 Pro with no additional observations. Engineering evidence is **10/10 focused tests passed** (4 Activity presentation, 6 introduction), and Android test sources compiled. Existing installation evidence confirms in-place replacement, signer and hash match, unchanged UID, no data clear and no production-package action. Individual database records were not independently inspected.

- **Home Activity Mode card.** The owner confirmed the larger centered countdown, long-title and enlarged-text readability, timed and untimed states, distinct pending and due states, Manage activity, ongoing notifications and Live Updates, and the accepted Home order. The approximately 36 sp semibold countdown uses tabular digits where supported. Timer, check-in and notification engine scopes retain their prior acceptance.
- **What's New in V3.** The owner confirmed one automatic eligible presentation, preserved Welcome completion, six approved pages and copy in order, Back, Next, indicators, Get to Work returning to Home with existing data, persistence after relaunch, Settings replay and Skip returning to Settings, light/dark presentation and enlarged-text readability. This closes the DEV experience. Authentic integrated production upgrade verification remains open.
- **Feature and visual design scope · FROZEN.** Accepted feature and UX scopes remain closed. Before production acceptance, separately authorized changes are limited to demonstrated functional, data integrity, upgrade, reminder or notification defects, accessibility findings, security or privacy requirements, release compliance, production-readiness blockers and required release configuration. Changes require evidence and bounded scope. Keep discretionary ideas for post-V3 consideration. Verification, accessibility and release obligations still apply.

### Phase 6 · Final production-readiness reconciliation

**Production readiness · PENDING.** The owner-accepted Home Activity Mode card and What's New in V3 are consolidated at `61b1e906a6ec1f596862e5c55dde450b65ae2f55`. The SHA was verified directly against `refs/heads/v3-development` on origin, and the worktree was clean at that checkpoint. V3 features and visual design remain frozen under the decision above. This reconciliation used existing engineering and owner evidence.

| Priority and roadmap reference | Status and evidence | Remaining verification or decision |
| --- | --- | --- |
| 1. Upgrade compatibility and data integrity · populated Room 15→22, signed upgrade feasibility and onboarding-aware upgrade | Host migration **PASS** with representative legacy values and links across five tables, SQLite and foreign-key checks, schedule guard and occurrence trigger. Local same-package debug-signed 13→14 update **OWNER ACCEPTED — PASS WITH OBSERVATIONS**. Genuine onboarding-created Room 15 opened as Room 22 with synthetic legacy data intact. The V3 APK used there predates the accepted introduction. The separate DEV introduction is **OWNER ACCEPTED — CLOSED**. | **REQUIRED BEFORE PRODUCTION ACCEPTANCE.** Verify the Play artifact and supported upgrade floor, then separately authorize an isolated, compatible signed update from a confirmed supported source to a representative V3 release candidate. Check retained records and preferences, the one-time introduction and return to preserved data. The retained local code-13 AAB is a Room 15 candidate with a documented hash and upload signer. Its Play artifact match and the oldest supported installed release remain **NOT VERIFIED**. Existing older-schema fixtures establish coverage for those fixtures. |
| 2. Reminder and background recovery · Phase 6 reminder checks and Release acceptance | Work Period END remains **OWNER ACCEPTED — PASS WITH OBSERVATIONS, CLOSED**. UX-15 Activity check-in delivery, ongoing cleanup, native Live Updates and standard fallback retain owner acceptance. The local upgrade showed two expected inexact AlarmManager registrations and no completed-occurrence registration or duplicate in the snapshot. No prior legacy alarm was active for the retirement comparison. Exact recovery, channel and permission continuity, delivery and audibility remain **NOT VERIFIED** there. The residual cleanup dump package reference remains unclassified. | **REQUIRED BEFORE PRODUCTION ACCEPTANCE.** Combine recovery with the signed upgrade test using one observable pending legacy alarm. Check its retirement, intended registrations, relevant effective permissions/channels, post-update recovery and reboot, and observe delivery, sound or vibration where applicable. Separately, consolidate any still-uncovered release-candidate checks for Normal and Important/Mission Mode due and applicable advance alerts, screen-on/off, snooze/completion, recurring occurrence identity, Work Period Start/Progress and outstanding Activity check-in actions. Cover foreground/process recovery and relevant permission or clock changes proportionate to existing coverage. Persisted configuration, ledger state, PendingIntent identity, platform registration, delivery and audibility are distinct evidence. |
| 3. Functional integrity and recovery · Release acceptance and Local Backup & Recovery I-09 | Prior acceptance covers task create/edit and completion/restore, recurrence identity, Plan ownership and steps, the protected editor, Quick Capture and draft protection, Calendar, Insights and local Backup & Recovery. The accepted editor evidence includes formatting persistence and toolbar behavior. | **REQUIRED BEFORE PRODUCTION ACCEPTANCE.** Reuse existing evidence. In the signed candidate upgrade, check representative recurring history, Plan links, notes/checklists, recoverable committed documents and relevant preferences. Cover targeted offline core flows and any remaining local archive or platform backup/device recovery gaps with synthetic data, as applicable. Keep cloud backup, accounts and sync **DEFERRED**. |
| 4. Accessibility · Release acceptance and deferred observation dispositions | **REQUIRED BEFORE PRODUCTION ACCEPTANCE.** Full live TalkBack remains open. Dark-mode Calendar secondary dates and Activity secondary action, Weekly Progress value/indicator, the Personal Insights link and secondary task dates remain recorded contrast observations. The centered countdown treatment is owner accepted. | Consolidate one representative TalkBack and enlarged-text pass for navigation, actions, dynamic statuses, dialogs, focus restoration and non-color cues, plus targeted contrast checks at the recorded locations. Seek separate authorization for demonstrated corrections. |
| 5. Signing, Play compliance and release preparation · signed upgrade feasibility and Release acceptance | **RELEASE BLOCKER.** V3 still declares 2.2.0 (13) and the owner evidence identifies 2.2.0 (13) at full production rollout. Visible uploads 13, 12, 11 and 10 establish upload history. The owner confirms 13 is the highest used code. Intended 3.0.0 (14) awaits implementation authorization. Production is `com.brixavier.tskr` and DEV is `com.brixavier.tskr.debug`. Local config declares compile/target 37, min 26, release minification/resource shrinking and separate debug ad configuration. The native test-ad validator result is owner-provided UI implementation evidence. | **REQUIRED BEFORE PRODUCTION ACCEPTANCE.** Confirm Play app-signing and upload fingerprints separately. On an authorized candidate, verify release package/signing/variant, lint and shrinking, applicable target API and device/native packaging requirements, exact alarm/full-screen declarations, privacy/Data Safety, production ad configuration and consent, offline Free/Plus and billing lifecycle if shipping. Gemini preview remains **DEFERRED / EXTERNAL** for core V3. Confirm the intended commercial scope and release notes. [App signing](https://developer.android.com/studio/publish/app-signing) · [Versioning](https://developer.android.com/studio/publish/versioning) · [Target API](https://developer.android.com/google/play/requirements/target-sdk) · [16 KB compatibility](https://developer.android.com/guide/practices/page-sizes) |
| 6. Final production acceptance and rollout · Release acceptance | **PENDING.** Accepted development scopes and the design freeze are recorded. | Close or disposition the remaining requirements with evidence and obtain explicit owner authorization for release and controlled rollout. |

**Next bounded step.** See the signing verification and owner readiness session below for the current owner decisions and verification order.

### Phase 6 · Signing verification and owner readiness session

**Production acceptance · PENDING.** The historical missing-keystore issue is **OWNER CONFIRMED RESOLVED**. The Tsk.R upload keystore in the owner's Desktop R Suite Android keys folder is **LOCALLY VERIFIED**. The existing ignored Tsk.R signing configuration in the V2 checkout resolves to that file. It opened using that configuration, and the configured alias is a private-key entry. No private material was extracted. The local public PEM and the recorded historical V2 signed release bundle certificate both **MATCH** the keystore's public certificate SHA-256 `802C044658DBA5B3A7C2EA2D98E5EFE5FCFF1DF41384203C5C53DB0083BFE664`, valid 2026-08-19 through 2051-08-13 UTC.

- **Local release wiring · PASS. Active V3 credentials · FINDING.** Gradle declares separate release signing for `com.brixavier.tskr` and the debug signer for `com.brixavier.tskr.debug`. It reads the four required signing fields from ignored local properties, Gradle properties or TSKR environment variables. No signing values were configured for the current V3 worktree through those checked sources. The existing V2 checkout configuration establishes local key identity. An authorized release build will need secure V3 provisioning and actual candidate signing verification. Keystore entry verification did not exercise the signing key password or sign an artifact.
- **Play upload compatibility · PASS, closed in the subsequent DER comparison.** See the upload certificate closure below. The adjacent public PEM has no independently established current Play provenance. Compare the verified upload fingerprint to the public Play upload certificate and obtain the separate Play app-signing fingerprint before approving the candidate. The debug signer is used for DEV and the prior diagnostic upgrade. [Play app signing](https://developer.android.com/studio/publish/app-signing)
- **Release baseline.** The prior owner screenshot establishes production `com.brixavier.tskr` 2.2.0 (13) at full rollout. The owner confirms 13 is the highest used code. Intended V3 is **3.0.0 (14)**, pending separate implementation authorization. Permanent configuration still declares 2.2.0 (13). Exact historical Play artifact equivalence remains **NOT INDEPENDENTLY VERIFIED** and the supported installed upgrade floor remains open. The provenance qualification does not hold up ordinary verification.
- **Reuse accepted evidence.** UX-01–15, Home ordering, the centered card, What's New, Activity check-in delivery/status/Live Updates, Work Period END, populated Room 15→22 and the local signed update retain their dispositions. Reuse existing task, recurrence, Plan, editor, Quick Capture, Insights and local Backup & Recovery acceptance. The local upgrade verified two inexact platform registrations and no completed-owner alarm. Keep active legacy alarm retirement, exact recovery, permission and channel continuity, delivery, audibility and integrated onboarding on the actual upgrade checklist. A synthetic backup/restore check, if needed for a candidate-specific gap, requires separate authorization. Cloud backup, accounts and sync remain deferred.

**Owner-led Pixel 11 Pro session · OWNER REPORTED PASS.** See the final signing and Play review below for evidence limits. Use the accepted installed Tsk.R DEV 2.2.0 (13), `com.brixavier.tskr.debug`, recorded APK SHA-256 `82134269EEB4B35670EFB7435C92020D4C02BEA5FC8177DA8966F0AB87A696E0`. Confirm the DEV app, enabled notification permission and relevant channels, audible volume, normal time and zone, and note DND, exact-alarm and full-screen access as applicable. Separate the deadlines and use only clearly named disposable fixtures. Avoid force-stop and clock changes.

1. **Normal due and recurrence.** Schedule one short-lead Normal daily reminder. At its first due time, leave the screen on outside DEV. Expect one ordinary alert for the due occurrence. Open its Snooze action, choose a short delay and confirm one later alert for that same occurrence. Complete it and confirm its notification clears and the next occurrence remains pending. Record scheduled and actual times, sound, routing, completion and any duplicate. Delete the synthetic series after the check.
2. **Important due and restart recovery.** Schedule one Important point reminder with enough lead time to restart the phone voluntarily and unlock once before the deadline. Leave DEV unopened and lock the phone for delivery. Expect one Important alert with sound when settings permit. Full-screen Mission Mode is subject to Android access. Otherwise open the alert to reach it. Complete there, verify pending state changes and notification cleanup, then re-enter DEV and check for no stale alert. Record restart, unlocked-before-due state, settings, arrival time and observed presentation. If restart is inconvenient, record boot recovery as not verified. Remove the fixture afterward.
3. **Work Period Start and Progress.** Use one timed Work Period with a future start, an enabled Start reminder, a distinct Progress check-in before the end and END off. Expect one standard notification per enabled stage, opening the same Work Period without automatic completion. Record both times and their visible task/stage. Remove the fixture and dismiss remaining test alerts.
4. **Activity check-in notification actions.** Reuse a separate disposable task for sequential short sessions. After each check-in tap Continue, Stop or Complete on the notification. Expect working untimed, pending with no session, and completed with no session respectively. Confirm each check-in clears and no stale notification returns on foregrounding. Report action outcomes and clean up the fixture.
5. **Advance and permission-dependent scope.** Reuse scheduler evidence for the 24-hour and seven-day stages. When a physical advance result is needed, choose one eligible 24-hour alert naturally later in the same session by setting a due time just over 24 hours ahead, enabling that stage only and deleting the fixture after the advance alert. Record the device's effective permission conditions. A separate inexact delivery comparison, longer recovery edges and direct platform registration stay unverified unless observed. Do not alter settings affecting genuine reminders just to manufacture a test result.

For each observation record PASS, FINDING or NOT VERIFIED, scheduled and actual time where applicable, sound and vibration separately, and a screenshot only for useful failure or presentation evidence. Remove only test data, dismiss test notifications and restore any voluntarily changed settings. This session gives DEV runtime evidence. Candidate-specific behavior and upgrade recovery remain separate.

**Final accessibility · REQUIRED.** Group a live TalkBack pass over the navigation pill, representative task and Calendar flows, Activity management/check-in and dialogs. Verify spoken labels, traversal, actionable status, focus on return and manageable countdown announcements. Check enlarged text and the recorded dark-mode Calendar date, Activity secondary action, Home Weekly Progress, Personal Insights link and secondary task date contrast. The centered countdown treatment remains accepted. Seek separate approval for evidence-based corrections.

**Controlled Google Play internal test · FEASIBLE WITH PREREQUISITES.** Separately authorize secure V3 signing setup, release version implementation, one production-variant candidate build, the controlled Play upload and opt-in, and the isolated upgrade run. Use a dedicated eligible tester and a spare or disposable Play-capable Android environment with no genuine Tsk.R data. Install and record Play production 13 before tester opt-in. Capture app-signing and upload certificate roles, package/version and candidate commit, AAB digest and Play release reference. Seed only synthetic pending/recurring and completed history, linked Plan and document, notes/checklist, and a pending legacy alarm if observable. Confirm Welcome completed and baseline alarm, permissions and channels before the Play in-place update. Afterward check Room 22 with separately approved read-only evidence where obtainable on the release build, retention of records/settings, one eligible V3 introduction and Skip or completion persistence. Check prior alarm retirement, exact recovery with effective access, no stale or duplicate delivery, notification presentation and sound. Distinguish actual registrations from observable delivery. This can verify only the tested start, candidate and conditions. Older supported starts and other candidate checks remain separately dispositioned.

Same-package testers can receive the highest compatible code on eligible tracks. Keep the tester account away from personal production installs. Stop on a discrepancy and retain evidence without clearing or downgrading the fixture. Remove the disposable installation and tester opt-in after evidence collection. If the approved candidate is promoted, select the same uploaded bundle. A replacement bundle requires a new unused code once 14 has been uploaded. Internal acceptance alone does not approve production rollout. [Internal testing](https://support.google.com/googleplay/android-developer/answer/9845334) · [Release artifact library](https://support.google.com/googleplay/android-developer/answer/9859348) · [Versioning](https://developer.android.com/studio/publish/versioning)

**Next bounded step.** See the final signing and Play review below for the current owner decisions and verification order.


### Phase 6 · Final signing comparison, Play review and accessibility readiness

**Production acceptance · PENDING. SkyDive inspection · OWNER ACCEPTED, COMPLETE WITH FINDINGS.** SkyDive observed Tsk.R `com.brixavier.tskr` 2.2.0 (13) at 100% production rollout. The highest code seen was 13. Intended 3.0.0 (14) appears unused, subject to actual Play upload validation and separate authorization. Internal testing stays **PAUSED**. Its latest release is 2.1.0 (7) with 17 selected testers. SkyDive observed no app-specific policy issue or console-level blocker, 12 app-content declarations actioned with none requiring attention, a general policy/deadline notice, a privacy policy on file, and advertising/Ad ID declared. This is console evidence for the existing app. Play validation of the V3 bundle, signature, manifest and target remains pending. Future SkyDive assignments should report concise results directly in the existing ChatGPT conversation named **Branch . Tsk.r**.

**Owner reminder verification · OWNER REPORTED PASS.** Accept the overall Pixel 11 Pro result for the approved practical checklist covering Normal recurring reminders, snooze and occurrence completion, Important reminders and restart recovery, Work Period Start and Progress, Activity check-in notification actions and cleanup. No per-check timings, effective permissions, counts or screenshots were supplied. Optional advance-alert coverage remains unverified. Do not repeat the accepted session or reopen the closed Work Period END gate. Real post-upgrade alert behavior remains separate.

**Initial signing comparison · REPORTED MISMATCH, SUPERSEDED.** This historical comparison used a transcription error. The downloaded certificate and corrected Console copy match as recorded below. The resolved local Tsk.R upload keystore previously opened using the existing Tsk.R signing mechanism and has the configured private-key entry. The local public certificate matches the recorded V2 bundle and remains valid through 2051-08-13 UTC. The public PEM was independently reread using keytool. Exact normalized SHA-256 comparison against owner-supplied Play evidence differs at byte six, `DB` locally and `D8` in the Play upload evidence.

| Certificate role | Public SHA-256 fingerprint |
| --- | --- |
| Locally verified Tsk.R upload | `80:2C:04:46:58:DB:A5:B3:A7:C2:EA:2D:98:E5:EF:E5:FC:FF:1D:F4:13:84:20:3C:5C:53:DB:00:83:BF:E6:64` |
| Current Google Play upload · owner-supplied | `80:2C:04:46:58:D8:A5:B3:A7:C2:EA:2D:98:E5:EF:E5:FC:FF:1D:F4:13:84:20:3C:5C:53:DB:00:83:BF:E6:64` |
| Current Play app signing · classical | `D8:3A:B3:D1:2D:29:6F:E1:64:86:47:C1:05:67:16:9D:31:39:70:A0:54:5A:30:5B:AC:F0:DF:94:9F:F6:10:74` |
| Previous Play app signing | `25:6C:6D:88:BE:A8:F0:B6:C7:57:D0:F7:98:52:FA:65:5A:F4:48:7B:F6:5D:82:70:DF:DC:F1:27:E7:0A:09:36` |
| Current Play app signing · post-quantum | `2A:A4:84:3A:24:0A:C5:B8:AF:59:38:7C:6F:88:93:3F:10:28:93:4B:96:04:63:D3:12:D9:58:91:AF:98:CB:6B` |

Signing progression was paused on this evidence. The follow-up verification below closed the upload-key compatibility requirement. Release wiring remains in place. The V3 worktree still requires secure provisioning in a separately authorized candidate task. No provisioning, key modification, key reset or signing operation occurred. [Play app signing](https://developer.android.com/studio/publish/app-signing)

| Area | Source-level disposition and next evidence |
| --- | --- |
| Version and artifact | **REQUIRED RELEASE CONFIGURATION.** Gradle still declares 2.2.0 (13), release `com.brixavier.tskr`, DEV `com.brixavier.tskr.debug`, min API 26, compile/target 37, release R8 and shrinking and separate release signing. Configured target 37 meets the published mobile minimum of 36 at this review. A retained code-13 release manifest provides historical merge evidence and predates the current promoted-notification declaration. Codex must validate the actual candidate AAB, target/package/version, merged permissions, exported components, signing and any applicable 16 KB native packaging on an authorized build. [Play target API](https://developer.android.com/google/play/requirements/target-sdk) · [16 KB compatibility](https://developer.android.com/guide/practices/page-sizes) |
| Reminders, special access and components | **VERIFIED source purpose.** `POST_NOTIFICATIONS` covers reminders and Activity check-ins, `SCHEDULE_EXACT_ALARM` uses user-controlled special access with an inexact fallback, boot/package replacement supports recovery, and `POST_PROMOTED_NOTIFICATIONS` supports Activity Live Updates with standard fallback. The source uses `SCHEDULE_EXACT_ALARM` rather than the restricted `USE_EXACT_ALARM`. App exports are for launcher, plain-text capture, protected tile/AppFunctions binding, boot and widgets. Alarm/actions/disposition receivers are internal. Historical merge includes protected SDK services, a Google Ads provider and WorkManager's foreground-service capability without a type. No app-owned foreground service or foreground Worker invocation was found. Verify effective dependency components, permissions and any declaration that the candidate triggers. [Schedule alarms](https://developer.android.com/develop/background-work/services/alarms/schedule) · [Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update) |
| Full-screen intent | **EVIDENCE REQUIRED.** Mission Mode is tied to Important alerts, including the configured advance stages in the receiver. `USE_FULL_SCREEN_INTENT` requires its own Play declaration and Android special-access treatment. The aggregate inspection did not establish the declaration answer, automatic-grant eligibility or candidate behavior without access. SkyDive should confirm the submitted declaration and intended behavior. Codex should validate eligible presentation and notification fallback on the authorized candidate. No removal or behavior change is authorized. [Full-screen and foreground service requirements](https://support.google.com/googleplay/android-developer/answer/13392821) |
| Ads and consent | **CONSISTENT at source.** Production and debug ad IDs are separated, AD_ID and network access support Mobile Ads, UMP updates consent and gates explicit SDK initialization/native requests via `canRequestAds`, and required Privacy Choices is exposed in Settings. Existing Home and Task Library eligibility remains unchanged. **EVIDENCE REQUIRED** for actual production IDs, published regional UMP messages/CMP and consent/privacy-options behavior. The test-ad validator did not establish production behavior. No real ad request was made. [UMP](https://developers.google.com/admob/android/privacy) · [AdMob consent requirements](https://support.google.com/admob/answer/13554020) |
| Data safety and disclosures | **CONSISTENT** with the observed approximate-location, interactions and diagnostics collection/sharing categories for Mobile Ads, and TLS for its traffic. Approximate location can be inferred from IP without a location permission. **DECLARATION UPDATE REQUIRED if omitted.** The supplied inventory lacks **Device or other IDs** despite AD_ID and documented SDK identifier collection/sharing. The separate advertising ID declaration does not cover this Data safety field. SkyDive should confirm the full category list, collection/sharing, purposes and optionality and correct omissions with approval. No first-party analytics/crash-reporting dependency or task-content upload path was identified in this scope. [Mobile Ads disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure) · [Play Data safety](https://support.google.com/googleplay/android-developer/answer/10787469) |
| Backup, privacy and integrations | **REQUIRED PRIVACY RECONCILIATION.** The repository policy promises strictly device-local task content. Release `allowBackup=true` and the reviewed merge show no production database exclusions. OS-managed backup or transfer may include app-private Room data under eligible device settings. The accepted user-initiated portable export uses the system document picker, which can target a provider selected by the user. Verify the hosted policy, effective candidate rules and disclosures for these paths separately from developer collection. Owner approval is required for any policy or backup behavior adjustment. Source shows no account creation, authentication, billing or purchase path. Account deletion and subscription lifecycle are **NOT APPLICABLE** to this scoped configuration. Local deletion is separate from a developer-operated deletion request. Preserve Free/Plus governance. The protected AppFunctions entry accepts a title and returns a one-use review action. It does not send existing Room content to Gemini. Gemini preview and publishing remain external and deferred. [Android Auto Backup](https://developer.android.com/identity/data/autobackup) · [Play User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311) |

**Final owner accessibility session · PENDING.** Use the accepted Pixel 11 Pro Tsk.R DEV 2.2.0 (13). Note current TalkBack, shortcut, theme and display/font settings. Use Android Settings > Accessibility > TalkBack to enable it. Establish the way back first, using the volume-key shortcut only if configured, or return to the same Settings screen. Swipe left/right for focus, double-tap to activate and use two fingers to scroll. Restore original settings afterward. [Turn on TalkBack](https://support.google.com/accessibility/android/answer/6007100) · [Turn off TalkBack](https://support.google.com/accessibility/android/answer/14252950)

1. From Home, traverse the floating bar and verify destination names and selected state. Open Task Library, hear a card's title, date/status and Complete/Restore action, then check focus when returning from Details.
2. Launch Quick Capture using the plus button. Check title and scheduling labels, keyboard reachability and focus after closing. In Calendar select a date, a task and a Work Period, and verify selection, date and actionable focus.
3. In Plans open a disposable document. Check spoken names and state for essential formatting controls, focus after closing and toolbar reachability when scrolling. Keep editor behavior protected.
4. Open Manage activity on a short disposable session. Verify dialog focus, actions, readable countdown without repeated per-tick announcements, the check-in transition and notification labels if available. End and remove the fixture.
5. From Settings replay What's New. Hear page title, navigation/indicator and Skip, then check focus on return. Use enlarged text only for remaining combinations such as control and keyboard fit in Quick Capture or dialog buttons. Separately check dark-mode Calendar secondary dates, Activity secondary actions, Home Personal Insights link, Weekly Progress value/indicator and task dates. The accepted centered countdown contrast and other enlarged-text/design evidence remain accepted. Report the screen, control and actual spoken/navigation behavior. Capture screenshots only for a visual finding.

Source confirms selected-tab semantics, labeled task actions and a polite live region for Activity status only. Weekly Progress uses primary on a secondary-container surface and a low-alpha progress track. Dynamic colors and font scale require device evidence for contrast, effective target sizes and focus. No measured contrast ratio or live TalkBack result is claimed. Remediation requires separate authorization. [Android accessibility guidance](https://developer.android.com/guide/topics/ui/accessibility/apps)

**Next bounded owner decision.** See the verified upload certificate closure, compliance preparation and retained accessibility checklist below. Then separately authorize version 3.0.0 (14), secure provisioning, one signed production AAB and focused validation. Record exact source commit, artifact SHA-256 and signer, verify merged manifest, release packaging, ads/consent and relevant checks. Leave internal testing paused until an approved candidate and limited tester scope exist. Keep the intended isolated Play-installed 13→14 experiment for data continuity, onboarding, active legacy alarm retirement, registration/recovery, delivery/audibility, duplicate suppression and permission/channel continuity. The local signed upgrade predates the introduction. The oldest supported installed start and exact historical Play artifact equivalence remain outstanding.


### Phase 6 · Upload certificate closure and Play compliance preparation

**SkyDive follow-up · OWNER ACCEPTED, COMPLETE WITH FINDINGS. Upload-key compatibility · PASS, CLOSED.** Before, the copied Play value showed `D8` at byte six. SkyDive's direct copy and the downloaded public certificate confirm `DB`. All four complete certificate SHA-256 fingerprints match.

| Evidence | Result |
| --- | --- |
| Directly copied current Google Play upload fingerprint | `80:2C:04:46:58:DB:A5:B3:A7:C2:EA:2D:98:E5:EF:E5:FC:FF:1D:F4:13:84:20:3C:5C:53:DB:00:83:BF:E6:64` |
| Downloaded Play upload DER, read with keytool | **EXACT MATCH** |
| Public certificate of the configured Tsk.R keystore private-key entry, read independently | **EXACT MATCH**. Certificate expires 2051-08-13 UTC. |
| Retained signed V2 release AAB, archive verified and signer extracted | **EXACT MATCH**. Jarsigner reported standard self-signed/untrusted-chain, timestamp and file-attribute warnings. |

No upload-key reset or replacement is required based on this evidence. Google's app-signing certificates keep their separate roles and recorded fingerprints. Secure V3 provisioning, signing the actual candidate and Play validation remain future authorized work. Local archive verification leaves exact historical Play artifact equivalence open. [Play app signing](https://developer.android.com/studio/publish/app-signing)

**Data safety · CORRECTION REQUIRED.** SkyDive confirmed approximate location, app interactions and diagnostics are already declared collected and shared. **Device or other IDs** is unselected even though Advertising ID use is declared and acknowledged in the policy. No Tsk.R accounts or account-based deletion mechanism are declared. V3 declares Mobile Ads 25.5.0 and UMP 4.0.0. The production source manifest and retained release merge declare AD_ID. UMP refreshes consent, offers Privacy Choices where required and gates explicit Mobile Ads initialization and native requests through `canRequestAds`. Production message coverage and effective consent behavior remain candidate checks. No separate first-party identifier collector or analytics/crash uploader was found in the reviewed paths. Play Update and Review use Google Play services. Their published disclosures do not establish a separate persistent-device-identifier purpose in this app. The current Mobile Ads Legacy disclosure is for 25.6.0. Its identifier guidance, the 25.5.0 integration, the manifest and existing disclosure support the recommendation. Recheck the resolved SDKs and regional options on the authorized candidate. [Mobile Ads disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure) · [SDK release notes](https://developers.google.com/admob/android/rel-notes) · [UMP](https://developers.google.com/admob/android/privacy) · [Play Updates](https://developer.android.com/guide/playcore/in-app-updates#data-safety) · [Play Reviews](https://developer.android.com/guide/playcore/in-app-review#data-safety)

**Prepared SkyDive instructions, separate authorization required.** In Tsk.R > App content > Data safety, select **Device or other IDs**. Set **Collected = Yes**, **Shared = Yes**, **Processed ephemerally = No**, and **Required** for collection. Select **Advertising or marketing**, **Analytics**, and **Fraud prevention, security, and compliance** for both collection and sharing. The category covers SDK Android Advertising ID, app set ID and applicable identifiers. Required is the conservative category-level answer because a universal opt-out from all identifiers across regions and devices is unverified. Ad ID removal and applicable consent choices can limit processing. They do not establish universal opt-out for the whole category. Google documents TLS for Mobile Ads traffic. Preserve the accurate existing categories, Advertising ID answer, account answers and existing in-transit answer. Preview the change, report the proposed answers, and save or submit only within explicitly authorized scope. Do not touch internal testing, testers, artifacts or releases. Return to **Branch . Tsk.r**, paste concise findings into the existing message box and submit there. Use that existing conversation for future separately authorized, tightly bounded SkyDive assignments. [Play Data safety definitions and purposes](https://support.google.com/googleplay/android-developer/answer/10787469)

**Privacy policy · AMENDMENT PREPARED.** Reviewed the October 19, 2026 website source (`bbindi/bbindi.github.io`, `privacy-policy.html`, blob `e080f07a5c6efbbc4d6354258b5a1cfc4da91457`). The deployed URL could not be fetched independently. The site's Section 2 already states that the developer does not operate a cloud service for productivity content, but its advertising introduction says that the content “remains local.” It lacks the Android backup and portable export exceptions. Release source and the retained release merge enable `allowBackup=true` without release backup/data-extraction rules excluding Room or preferences. Databases, preferences and eligible app-private files can be included subject to Android, device and backup settings. DEV backup is disabled in its overlay. Portable export and restore use Android CreateDocument/OpenDocument and the selected provider. Available providers can include external storage or cloud storage. [Website source](https://github.com/bbindi/bbindi.github.io/blob/main/privacy-policy.html) · [Android Auto Backup](https://developer.android.com/identity/data/autobackup) · [Android document picker](https://developer.android.com/training/data-storage/shared/documents-files)

Add this after **Local Task and Productivity Data** in Section 2:

> Tsk.R stores your tasks, plans, notes and preferences primarily on your device. Depending on your Android version, device and backup settings, Android may include this data in system-managed backups or transfer it to another device. If you create a backup file or restore one in Tsk.R, you choose the location or file using Android's document picker. Available choices can include local or external storage and cloud storage providers you use. Tsk.R does not operate a cloud service that stores or synchronizes your productivity content.

In **Device and Advertising Information**, replace only the opening local-only clause with “Separately from its productivity features, Tsk.R uses Google Mobile Ads and related Google services, which may process information needed to provide advertising and related functionality.” Keep the existing identifiers and advertising disclosures. Add after the local removal list in Section 5: “Removing local app data does not itself remove backup files you saved elsewhere or copies held by Android backup or your chosen storage provider.” Preserve unaffected policy sections. Verify the deployed text before separately authorized publication.

**Declarations and next release stage.** Record the owner-accepted Console declarations as **Full-screen intent · Alarm clock**, **Pre-granted at installation · Yes**, **Actioned**, and **Advertising ID · Uses Advertising ID**. This establishes the existing answers. Candidate checks remain for eligibility and behavior with and without access, Mission Mode fallback, notification permission handling, and production ads/consent. Intended release remains **com.brixavier.tskr 3.0.0 (14), Room 22**. The current configuration stays 2.2.0 (13); code 14 is subject to Play validation. Keep internal testing paused with existing membership. Preserve the owner-led Pixel 11 Pro TalkBack, contrast and enlarged-text checklist above, including Quick Capture, Calendar, protected editor controls, Activity/check-in and What's New.

**Next decision.** Separately authorize the bounded SkyDive correction and approval/publication of the privacy amendment. Run the owner accessibility session in parallel, disposition demonstrated findings, then consider authorizing one securely provisioned signed production AAB with candidate manifest, consent and notification verification. Retain accepted host Room 15→22 and isolated signed-upgrade evidence. Final Play-delivered upgrade, integrated onboarding, active legacy alarm retirement, exact recovery/registration, post-update delivery and audibility, duplicate prevention, applicable settings continuity, the oldest supported installed version and historical artifact provenance remain open. The Work Period END gate remains closed. Production acceptance and rollout authorization remain pending.


### Phase 6 · Privacy policy publication and compliance reconciliation

- **Upload-key compatibility · OWNER ACCEPTED — PASS, CLOSED.** The downloaded Play upload certificate, configured Tsk.R upload key entry, retained signed V2 AAB and corrected Play Console fingerprint match exactly. No key reset, replacement or configuration change is required by the certificate comparison. Secure provisioning and actual candidate signing remain outstanding.
- **Tsk.R privacy policy · PUBLISHED AND LIVE VERIFIED.** The pre-publication page matched the previously assessed website source byte for byte. The separately authorized website commit `9e1a79104d5759ae6c8419e836f5329ac806bc6b` on `bbindi/bbindi.github.io` changed only `privacy-policy.html`. It contains the approved Android-managed backup, device transfer, document-picker destination and no developer-operated productivity sync wording. Nearby storage and retention sentences were reconciled, and the effective date was advanced to December 21, 2026. Existing layout, links, contact and advertising disclosures were preserved. Basic HTML and Git whitespace checks passed. GitHub Pages deployed successfully, and the public URL returned HTTP 200 with an exact match to the validated committed HTML. [Published policy](https://bbindi.github.io/privacy-policy.html) · [Website commit](https://github.com/bbindi/bbindi.github.io/commit/9e1a79104d5759ae6c8419e836f5329ac806bc6b) · [Pages deployment](https://github.com/bbindi/bbindi.github.io/actions/runs/50913526236)
- **Play Data safety · OWNER APPROVED, PENDING SKYDIVE SUBMISSION EVIDENCE AND APPLICABLE PLAY REVIEW.** Device or other IDs: collected and shared, non-ephemeral, required. Purposes for both are Advertising or marketing, Analytics, and Fraud prevention, security, and compliance. SkyDive has separate authorization to submit the correction and report in **Branch . Tsk.r**. No duplicate Console action was taken. Preserve the Actioned Alarm clock full-screen intent declaration, pre-granted status and Advertising ID declaration. Keep internal testing paused with existing tester membership.
- **Production readiness · PENDING.** Intended release remains `com.brixavier.tskr` 3.0.0 (14), Room 22, pending version implementation approval and Play code validation. Obtain SkyDive evidence and complete the owner-led Pixel 11 Pro accessibility checklist. Then separately authorize secure signing provisioning and one signed production AAB with candidate validation. Follow with separately controlled Play internal testing and an integrated V2-to-V3 upgrade covering data and onboarding continuity, observable legacy alarm retirement, post-update recovery, delivery and audibility, duplicate suppression and applicable permission/channel continuity. The supported oldest installed upgrade and historical Play artifact provenance remain open. Final production release and rollout require explicit owner authorization. Work Period END remains closed, with the design freeze intact.


### Phase 6 · Signed production release candidate

**Owner compliance dispositions.** Final live accessibility verification is **NOT PERFORMED — OWNER DEFERRED**. The owner accepts the residual uncertainty and authorizes release preparation. Preserve the outstanding TalkBack and contrast observations. The owner accepts the privacy policy amendment as **COMPLETE, PUBLISHED AND VERIFIED** at the recorded website checkpoint. SkyDive submitted the one Device or other IDs Data safety correction on 21 December 2026 at 22:17 UTC. Google Play showed one change sent for review, quick checks running and managed publishing off. **CORRECTION SUBMITTED — PLAY APPROVAL AND PUBLICATION NOT YET CONFIRMED.** No other declaration or store listing content changed. Upload-key compatibility and the Work Period END ledger gate remain **CLOSED**.

**Authorized candidate configuration.** The production variant is `com.brixavier.tskr` **3.0.0 (14)**, min API 26, target/compile API 37 and Room 22, with the existing release shrinker, signing wiring and production ad configuration. The current Play production release remains 2.2.0 (13) at full rollout. Code 14 awaits actual Play upload validation. V3 design and feature scope remain frozen.


**Candidate engineering validation · PASS.** One `:app:bundleRelease` invocation completed, including release compilation, R8/resource shrinking, vital lint and bundle signing. Bundletool 1.18.3 validated the base-only production bundle. Its embedded manifest verifies `com.brixavier.tskr` 3.0.0 (14), min API 26, target API 37, and a non-debuggable, non-test application. The embedded alarm, check-in, boot/package-update, notification, Live Update and Advertising ID declarations were checked. Packaged resources, production AdMob App ID and native ad unit were verified, with the sample configuration excluded. The bundle declares 16 KB alignment and both packaged 64-bit ELF libraries have 16 KB load-segment alignment. Jarsigner verified the archive and signed-entry coverage, with self-signed/upload trust-chain, timestamp and file-attribute warnings. Keytool verified the sole actual signer SHA-256 as `802C044658DBA5B3A7C2EA2D98E5EFE5FCFF1DF41384203C5C53DB0083BFE664`, exactly matching the accepted upload certificate. Signing values were provided only to the build process using the established Tsk.R configuration.

- **Artifact and source trace.** `app/build/outputs/bundle/release/app-release.aab`, 14,477,422 bytes. File SHA-256 `9B3E27B10104621721404262874235693090074B0DAF277C8B4D0732BD383E66`. Build-time HEAD was `61b1e906a6ec1f596862e5c55dde450b65ae2f55` with the two authorized Gradle version fields changed (build-input blob `74b8942573cb3bfc244cf1da6d16b7ad25c20a30`) and roadmap edits. This checkpoint records the same build inputs. Subsequent validation reconciliation is documentation only. No test suite or runtime device check was run in this assignment.
- **Initial Play handoff · superseded.** The initial 3.0.0 (14) AAB was rejected. See the replacement trace below. Keep internal testing paused and tester membership unchanged until scope is approved. Suggested notes: “Tsk.R V3 adds Work Period planning and Calendar views, Personal Insights and Weekly Review, Activity Mode timers with supported Android Live Updates, and local Backup & Recovery. For this internal test, please check upgrade, the What's New introduction and reminder recovery.” Return any separately authorized SkyDive results to **Branch . Tsk.r**.
- **Production acceptance · PENDING.** Retain Play validation of code 14, Data safety approval/publication, controlled tester scope, Play-delivered signing, production consent and notification behavior, and the integrated V2-to-V3 upgrade with data/Room continuity and What's New. Verify observable legacy alarm retirement, registration and recovery, exact-alarm conditions, delivery, audibility, duplicate prevention and applicable settings continuity on the signed upgrade path. The accepted local signed upgrade remains **PASS WITH OBSERVATIONS**. Supported oldest installed version, exact historical Play artifact provenance and final rollout authorization remain open.


### Phase 6 · Play App Functions metadata rejection

**SkyDive internal-testing assignment · COMPLETE WITH FINDINGS. OPEN RELEASE BLOCKER — APP FUNCTIONS METADATA.** SkyDive independently verified the rejected `com.brixavier.tskr` 3.0.0 (14) production AAB at 14,477,422 bytes, SHA-256 `9B3E27B10104621721404262874235693090074B0DAF277C8B4D0732BD383E66`. Upload transfer completed and Play rejected the bundle because the App Functions metadata XML could not be parsed or lacked a non-empty description or display description. Bundletool and Jarsigner results cover structure and signature. The rejected bundle was preserved separately as `app-release-3.0.0-14-play-rejected-9B3E27B1.aab` and its digest was verified again.

**Source and binary evidence.** Tsk.R intentionally registers the Quick Capture App Function. The manifest merger attributes the app metadata property to Tsk.R's main manifest. It resolves through the rejected bundle's resource table to its present compiled `res/xml/app_metadata.xml`. Decoding the binary XML showed only `appfn:instructions`. Both `displayDescription` and the legacy `description` named in Play's error were absent. The installed AndroidX AppFunctions 1.0.0 AAR declares `instructions` and `displayDescription`, and the AndroidX release notes document the rename from `description`. App-level XML is authored by Tsk.R, separate from the KSP-generated function service and schema assets. The missing fields are absent in source and in the artifact. No evidence indicates that resource shrinking removed them. [Android metadata configuration](https://developer.android.com/agents/skills/device-ai/appfunctions/references/implementation-configuration) · [AndroidX release notes](https://developer.android.com/jetpack/androidx/releases/appfunctions) · [Play AppFunctions upload troubleshooting](https://developer.android.com/ai/appfunctions/create-manage-connected-apps#troubleshoot-issues-related-to-appfunctions)

**Scoped correction.** Preserve the current Quick Capture instructions, supply the same real behavior in the legacy description field, and add a default user-facing display description resource. Service, function, manifest, SDK, toolchain, R8, ads, signing and release version remain unchanged.

**Play governance.** Restricted Testers (1), the owner-confirmed Pixel 11 Pro Play account, is selected. Tsk.R Tester (17) is preserved and unselected. Internal testing is paused, V3 has not been submitted or activated, and production V2 is unchanged. Data safety was submitted and remained in review. Publication was unconfirmed at 08:28 UTC on 22 December 2026 and managed publishing was off. Any subsequent authorized SkyDive assignment must submit its findings in **Branch . Tsk.r**. Confirm availability of code 14 before the next separately authorized upload. Code 15 requires separate authorization and Play evidence.


**Replacement validation · PASS LOCALLY. Play blocker · OPEN pending Play acceptance.** One `:app:bundleRelease` completed, including resource processing, R8 and vital lint. The replacement compiled XML resolves the manifest property to the same app metadata XML, retains the current instructions, includes the non-empty legacy description, and resolves the display description through the default string resource to “Prepare an unscheduled task for you to review and save in Tsk.R.” The embedded base manifest and generated Quick Capture function/schema assets are unchanged from the rejected bundle. Bundletool structure and Jarsigner archive verification passed. Jarsigner reported self-signed/trust-chain, timestamp and file-attribute warnings. The sole actual signer SHA-256 is `802C044658DBA5B3A7C2EA2D98E5EFE5FCFF1DF41384203C5C53DB0083BFE664`. The non-debuggable, non-test production bundle remains `com.brixavier.tskr` 3.0.0 (14), min API 26, target API 37 and Room 22. Bundled production AdMob app and native unit configuration, notification and recovery components, and 16 KB bundle/64-bit ELF alignment passed. The local binary checks establish the packaged correction. Google Play's server validator was not run.

- **Replacement trace.** `app/build/outputs/bundle/release/app-release.aab`, **14,477,590 bytes**, SHA-256 `F823DA97A0065506B6A72B586AA0ECB6F885CBD737B9A3F0A8C7BE0BFFC6FA0F`. Build-time HEAD was `eca3f832c908068c320eef34c86e66d1afd64df4` plus the authorized metadata XML (blob `9db85011670a74c731c5cf5faee683eff3cf2ac7`) and strings (blob `ec092116e5e285ad5627b3bcda2ac4dd6875f7b9`) changes. This checkpoint preserves those build inputs. The subsequent validation record is documentation only. No tests or device sessions were run.
- **Next separately authorized SkyDive action.** In **Branch . Tsk.r**, report whether Play permits reuse of code 14 and, only once separately authorized and confirmed available, retry with the replacement AAB and verify Play's metadata result. Keep the track, selected tester and production state as recorded above.
- **Readiness remains pending.** Data safety approval/publication, controlled activation, Play app-signing and integrated upgrade, Room/data and What's New continuity, live legacy alarm retirement, exact-alarm and post-update reminder recovery, delivery/audibility and duplicate prevention, production consent and notifications, the supported oldest install, artifact provenance, and final owner acceptance/rollout are open. Live accessibility is **NOT PERFORMED — OWNER DEFERRED**. Work Period END remains closed.


## Release acceptance

- Run populated upgrades from supported installed versions and clean installs. Verify preserved UUIDs, recurrence templates and history, Plans/notes/checklists, recoverable committed documents and database integrity. Never resolve an incompatibility with destructive migration.
- Verify core offline operation across Tasks, Home, Calendar, Plans and widgets. Exercise add/edit/start/extend/stop/complete/delete, three reminder stages, recurring occurrence isolation, flexible snooze versus reschedule, work-period edge cases and alarms across reboot, update, process death, permission changes, DST and restore. Check duplicate and stale delivery.
- Perform full live Android TalkBack verification with spoken labels, actionable controls, traversal and focus restoration. This release-readiness check was deferred from P2-01 by owner authorization.
- Verify accessible Material 3 UI, calendar overlap and non-color range cues, performance, privacy, local export/transactional restoration, interruption handling and account boundaries. If connected features ship, test isolation, sync conflicts and reconciliation, subscription purchase/restore/expiry, hold/grace/refunds/revocation and access to existing data.
- Verify applicable Play/Android policies, exact alarm/full-screen behavior, billing and consent if shipped, release lint and R8/resource shrinking, versioning, signed bundle and upload provenance. Require owner review and controlled rollout authorization. Assistant preview or mascot availability does not gate core V3.
