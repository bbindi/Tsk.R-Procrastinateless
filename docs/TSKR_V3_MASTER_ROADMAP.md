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
- Existing docs are root-level README, release checklist, privacy policy and AGENTS.md. This requested roadmap lives under `docs/`. [AGENTS.md](../AGENTS.md) describes Room schema 6. [Database source](../app/src/main/java/com/brixavier/tskr/data/ReminderDatabase.kt) declares 15. The owner authorized changing this reference to 15 in the V3 workspace during FND-02.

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

`ReminderDatabase` opens `reminder_database`, schema 15, registering every migration from 6→7 through 14→15. The chain introduces recurrence and backfills occurrences (6→7), adds stage flags (7→8), adds Plans/FKs (8→9), adds notes/steps (9→10), evolves occurrence snooze and recurrence configuration (10→12), adds Plan category and color metadata (12→14), then adds Plan completion timestamps/status normalization (14→15). No production destructive fallback was found. Schema export is disabled and no checked-in Room schema snapshots were located. An earlier installed schema below 6 would need separate provenance and upgrade-path evidence before claiming support.

DAO transactions cover completion with single pending successor generation, restore with a pending guard, assignment/detachment, template deletion, Plan deletion and complete/reopen, and editing the template plus pending occurrence. The single-pending rule is enforced by operations, with no unique pending constraint found. FND-02 should specify upgrade fixtures and a reproducible schema-15 baseline before a schema bump. Test installed-data upgrades with active, snoozed and completed occurrences, checklists, detached history, Plans/steps/notes and document formats. Include clean install and convergence of migrated versus fresh schema. Verify migration from the oldest supported installed starting point using release evidence.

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
| FND-D01 · Lifecycle ownership | Existing UUID occurrence and completion transaction already isolate recurring work. Reuse that identity for scheduled sessions, including one-offs. Specify how an unscheduled definition can own work when Quick Capture arrives. Persist session identity, state, start/target timestamps and target linkage. Use the approved single-active-session rule with occurrence ownership. | Multiple active sessions require parallel uniqueness/UX and more completion checks. A template-only model conflates occurrences. A separate session row keeps checklist and task state independent, allows transactional end/completion and gives backup a stable reference. Define concurrent starts, starting without a schedule, completion while active, extension, stop/defer, missed checks, restart and future cross-device conflicts before coding. | Owner before implementation |
| FND-D02 · Scheduling semantics and delivery | Date/time mutation on snooze and masked hash identities warrant one narrow shared lifecycle command path across UI, Mission Mode and notification actions. Separate scheduled time from effective snooze, update by exact occurrence, and derive alarm intent from persisted committed state. Use collision-resistant identity for new alarm purposes and preserve legacy cancellation. | Continuing caller-specific writes risks stale notifications and divergent recurrence. Migrating all existing identities at once requires compatibility cancellation and more upgrade risk. Choose duplicate/stale-delivery guards and reconciliation before adding an outbox or any scheduler table. Backups contain commitments and session timing. Device alarms are reconstructed. | Owner for snooze/reschedule semantics and alert behavior |
| FND-D03 · Event semantics | Completion rows and streaks already supply partial history. Reuse contextual Personality inputs; emit transient reactions from lifecycle results. Add only durable, idempotent event records required for insights that cannot be derived, with stable references, event timestamp and retention rules. | Derive metrics from current rows where possible. Full event sourcing would duplicate the Room source of truth. If durable events accompany mutations, commit them in the same transaction, define deletion and occurrence semantics, and export only eligible history. Replayed sync/restore must avoid user-facing reactions or duplicate alarms. | Owner for retention, deletion and insights semantics |
| FND-D04 · Data evolution and ownership | Preserve UUIDs and explicitly name logical owners for new records. Keep local data unbound by default, design an adoption boundary, and capture schema-15 evidence before a bump. Defer provider-specific IDs, per-entity ownership/revision columns and tombstones until a dataset boundary and conflict model justify them. | Per-row metadata supports mixed ownership at greater query and migration cost. Dataset-scoped ownership simplifies isolation but needs explicit adoption/switch rules and an account-bound routing boundary. Evaluate account switching, conflicts, deletion, backup portability and device alarm rebuild with realistic V2.2 fixtures. | Owner before connected design or destructive replacement semantics |
| FND-D05 · Extended scheduling | Reuse task/occurrence and Plan relations. Model a work period as an optional window and define timing and reminder purpose before selecting columns or a related row. | Embedding a single window is simpler. A related row favors independently editable or multiple windows but adds lifecycle/sync complexity. Decide date-only/time-zone/DST behavior, overlaps, early completion, overdue rules, recurrence and backup representation before anything schedules. | Owner before Phase 2 |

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

- **FND-D01.** Only one active Activity Mode session at a time. Each session belongs to a specific task occurrence. FND-02 will define the transition and concurrency contract and the treatment of unscheduled work.
- **FND-D02.** Notification snoozing, individual occurrence rescheduling and recurring schedule editing are distinct operations. Preserve recurrence anchors unless the recurring schedule is explicitly edited. Alarm identity and reconciliation details remain for FND-02.
- **FND-D03.** Use existing persistent records and add only essential durable lifecycle events that cannot reliably be reconstructed. Event retention and deletion semantics remain open.

## Preserved baselines

- V2 maintenance remains on `v2.1-development` in `C:\Users\Brix\Desktop\R.Suite\Tsk.R-Procrastinateless`. Annotated tag `v2.2.0` and the GitHub maintenance branch resolve to reconstructed V2.2 source commit `8a18c09491e0606016dd179e2ec26c0380178272`. Exact source-to-upload provenance remains unverified.
- V3 starts from that commit on `v3-development` in `C:\Users\Brix\.codex\worktrees\v3-development\Tsk.R-V3`. Codex worktree placement uses the managed worktree directory. FND-02 awaits execution authorization. The AGENTS.md correction is authorized for FND-02 only.

## Work-item register and gates

| Phase | Item / feature | Status | Prerequisite or gate |
| --- | --- | --- | --- |
| 0 | TSKR-V3-FND-01 · Production Baseline Inspection and V3 Master Roadmap | ACCEPTED | Owner accepted FND-01 as complete with open decisions. Exact release provenance remains unverified. |
| 0 | TSKR-V3-FND-01A · V2.2 Baseline Preservation and V3 Worktree Initialization | VERIFIED | Reconstructed V2.2 baseline tagged, V3 worktree initialized and roadmap transferred with owner decisions recorded. |
| 0 | TSKR-V3-FND-02 · Phase 1 Lifecycle and Alarm Contract | PLANNED | Execution awaits owner authorization. |
| 1 | V3-B, V3-G | PLANNED | Agreed lifecycle, persisted session and snooze model, schema upgrade path, alarm identity/reconciliation contract. |
| 2 | V3-C, V3-D | PLANNED | Stable Phase 1 lifecycle and alarms, approved period/time-zone and Plan progress semantics. |
| 3 | V3-F, V3-H | PLANNED | Canonical task creation, explicit unscheduled semantics and agreed event/metric definitions. |
| 4 | V3-E | PLANNED | Verified platform access and viable creation intents. Access blocks assistant shipping only. |
| 5 | V3-A, V3-I | PLANNED | Stable feature models, ownership/backup design, cost/entitlement decisions and approved provider/account approach. |
| 6 | V3 production readiness | PLANNED | Applicable release acceptance checks and owner approval. |
| V4 | Mascot | DEFERRED | Separate owner authorization. |

Use PLANNED, READY, IN PROGRESS, IMPLEMENTED, VERIFIED, BLOCKED, DEFERRED and ACCEPTED. ACCEPTED requires owner acceptance. Feature IDs are permanent. Each subsequent work item must read the relevant sections, run targeted checks and update this roadmap incrementally for status, consequential decisions, dependencies, blockers and acceptance. Keep one agent, sequential work and separate approval for commits, deployment and publication.

### Proposed TSKR-V3-FND-02

**Phase 1 Lifecycle and Alarm Contract.** Specify the executable transition and scheduling contract for V3-B/V3-G without adding features or cloud scaffolding. Compare existing BLoC, AlarmActivity and NotificationActionReceiver operations. Apply the approved occurrence ownership, single-session rule and preserved recurrence anchors. Specify start/extend/stop/defer/complete outcomes, temporary snooze, occurrence reschedule and recurring schedule edits, missed checks, device-local clock behavior and future multi-device conflict boundary. Specify compatibility cancellation and a targeted verification matrix for duplicate and late delivery, reboot/update, process death, permission changes, race cases, widget and checklist integrity. Establish the reproducible schema-15 fixture/upgrade plan and correct the authorized schema reference in AGENTS.md from 6 to 15. Seek the accepted release artifact hash/source mapping and installed upgrade range from the owner. Use the initialized V3 worktree and preserve the V2 maintenance baseline.

Acceptance requires agreed transition and ownership tables, acceptance examples for each affected entry point, one alarm identity/reconciliation approach with legacy compatibility, a scoped migration/fixture plan and an explicit review record for unresolved owner decisions. Update this roadmap with outcomes. Dependencies are execution authorization, the approved FND-D01–D03 decisions, available release provenance and schema-15 fixture evidence. Exclude Kotlin implementation, schema changes, builds of production artifacts, backend/account work and Git changes unless separately authorized.

## Release acceptance

- Run populated upgrades from supported installed versions and clean installs. Verify preserved UUIDs, recurrence templates and history, Plans/notes/checklists, recoverable committed documents and database integrity. Never resolve an incompatibility with destructive migration.
- Verify core offline operation across Tasks, Home, Calendar, Plans and widgets. Exercise add/edit/start/extend/stop/complete/delete, three reminder stages, recurring occurrence isolation, flexible snooze versus reschedule, work-period edge cases and alarms across reboot, update, process death, permission changes, DST and restore. Check duplicate and stale delivery.
- Verify accessible Material 3 UI, calendar overlap and non-color range cues, performance, privacy, local export/transactional restoration, interruption handling and account boundaries. If connected features ship, test isolation, sync conflicts and reconciliation, subscription purchase/restore/expiry, hold/grace/refunds/revocation and access to existing data.
- Verify applicable Play/Android policies, exact alarm/full-screen behavior, billing and consent if shipped, release lint and R8/resource shrinking, versioning, signed bundle and upload provenance. Require owner review and controlled rollout authorization. Assistant preview or mascot availability does not gate core V3.
