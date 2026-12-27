package com.brixavier.tskr.personality

object MessagePools {
    const val FALLBACK_MESSAGE = "Stay focused."

    const val ONBOARDING = "onboarding"
    const val HOME_GREETING = "home_greeting"
    const val HOME_GREETING_MORNING = "home_greeting_morning"
    const val HOME_GREETING_LATE_NIGHT = "home_greeting_late_night"
    const val HOME_GREETING_FRESH_START = "home_greeting_fresh_start"
    const val TASK_CREATED = "task_created"
    const val TASK_CAPTURED = "task_captured"
    const val TASK_FIRST_SCHEDULED = "task_first_scheduled"
    const val ONE_UNSCHEDULED_COMMITMENT = "one_unscheduled_commitment"
    const val ONE_UNSCHEDULED_COMMITMENT_AGING = "one_unscheduled_commitment_aging"
    const val MULTIPLE_UNSCHEDULED_COMMITMENTS = "multiple_unscheduled_commitments"
    const val MULTIPLE_UNSCHEDULED_COMMITMENTS_AGING = "multiple_unscheduled_commitments_aging"
    const val TASK_CREATED_LATE_NIGHT = "task_created_late_night"
    const val TASK_UPDATED = "task_updated"
    const val TASK_DELETED = "task_deleted"
    const val TASK_RESTORED = "task_restored"
    const val TASK_APPROACHING = "task_approaching"
    const val TASK_PERIOD_IN_PROGRESS = "task_period_in_progress"
    const val TASK_PERIOD_START = "task_period_start"
    const val TASK_PERIOD_MID = "task_period_mid"
    const val TASK_PERIOD_FINAL_DAY = "task_period_final_day"
    const val TASK_DUE_NORMAL = "task_due_normal"
    const val TASK_DUE_IMPORTANT = "task_due_important"
    const val TASK_OVERDUE_EARLY = "task_overdue_early"
    const val TASK_OVERDUE_LATE = "task_overdue_late"
    const val TASK_SNOOZED = "task_snoozed"
    const val TASK_SNOOZED_REPEATED = "task_snoozed_repeated"
    const val TASK_SNOOZED_REPEATED_HIGH = "task_snoozed_repeated_high"
    const val COMPLETION_NORMAL = "completion_normal"
    const val COMPLETION_EARLY_MORNING = "completion_early_morning"
    const val COMPLETION_LATE_NIGHT = "completion_late_night"
    const val COMPLETION_EARLY = "completion_early"
    const val COMPLETION_RECURRING = "completion_recurring"
    const val COMPLETION_STREAK = "completion_streak"
    const val CALENDAR_EMPTY = "calendar_empty"
    const val EMPTY_STATE_NO_TASKS = "empty_state_no_tasks"
    const val EMPTY_STATE_ALL_CAUGHT_UP = "empty_state_all_caught_up"
    const val MISSION_MODE_WARNING = "mission_mode_warning"
    const val MISSION_MODE_WARNING_PLAN = "mission_mode_warning_plan"
    const val MISSION_MODE_DUE = "mission_mode_due"
    const val MISSION_MODE_DUE_OVERDUE = "mission_mode_due_overdue"
    const val MISSION_MODE_DUE_SNOOZED = "mission_mode_due_snoozed"
    const val MISSION_MODE_DUE_SNOOZED_REPEATED = "mission_mode_due_snoozed_repeated"
    const val MISSION_MODE_DUE_RECURRING = "mission_mode_due_recurring"
    const val MISSION_MODE_DUE_PLAN = "mission_mode_due_plan"
    const val MISSION_MODE_COMPLETION = "mission_mode_completion"
    const val MISSION_MODE_COMPLETION_EARLY = "mission_mode_completion_early"
    const val MISSION_MODE_COMPLETION_STREAK = "mission_mode_completion_streak"
    const val MISSION_MODE_COMPLETION_RECURRING = "mission_mode_completion_recurring"
    const val WIDGET = "widget"
    const val WIDGET_OVERDUE = "widget_overdue"
    const val WIDGET_OVERDUE_LATE = "widget_overdue_late"

    const val PLAN_CREATED = "plan_created"
    const val PLAN_START = "plan_start"
    const val PLAN_NO_TASKS = "plan_no_tasks"
    const val PLAN_PROGRESS_START = "plan_progress_start"
    const val PLAN_PROGRESS_MID = "plan_progress_mid"
    const val PLAN_PROGRESS_COMPLETE = "plan_progress_complete"
    const val PLAN_DEADLINE_APPROACHING = "plan_deadline_approaching"
    const val PLAN_DEADLINE_TODAY = "plan_deadline_today"
    const val PLAN_DEADLINE_PASSED = "plan_deadline_passed"
    const val PLAN_COMPLETED = "plan_completed"
    const val PLAN_ARCHIVED = "plan_archived"
    const val PLAN_REOPENED = "plan_reopened"

    // V3 Activity Mode & Focus Check-In pools
    const val ACTIVITY_SESSION_START = "activity_session_start"
    const val ACTIVITY_SESSION_EXTEND = "activity_session_extend"
    const val ACTIVITY_SESSION_EARLY = "activity_session_early"
    const val ACTIVITY_CHECK_DISMISSED = "activity_check_dismissed"

    // V3 Insights personality pools
    const val INSIGHT_ON_TIME_HIGH = "insight_on_time_high"
    const val INSIGHT_ON_TIME_MID = "insight_on_time_mid"
    const val INSIGHT_ON_TIME_LOW = "insight_on_time_low"
    const val INSIGHT_SNOOZE_CLEAN = "insight_snooze_clean"
    const val INSIGHT_SNOOZE_LIGHT = "insight_snooze_light"
    const val INSIGHT_SNOOZE_HEAVY = "insight_snooze_heavy"
    const val INSIGHT_FOCUS_SHORT = "insight_focus_short"
    const val INSIGHT_FOCUS_MEDIUM = "insight_focus_medium"
    const val INSIGHT_FOCUS_LONG = "insight_focus_long"
    const val INSIGHT_WINDOW_MORNING = "insight_window_morning"
    const val INSIGHT_WINDOW_AFTERNOON = "insight_window_afternoon"
    const val INSIGHT_WINDOW_EVENING = "insight_window_evening"
    const val INSIGHT_WINDOW_NIGHT = "insight_window_night"
    const val INSIGHT_COMPARE_UP = "insight_compare_up"
    const val INSIGHT_COMPARE_FLAT = "insight_compare_flat"
    const val INSIGHT_COMPARE_DOWN = "insight_compare_down"
    const val INSIGHT_LOOSE_END_FRESH = "insight_loose_end_fresh"
    const val INSIGHT_LOOSE_END_AGED = "insight_loose_end_aged"
    const val INSIGHT_PLAN_ZERO_STEPS = "insight_plan_zero_steps"
    const val INSIGHT_WEEKLY_EMPTY = "insight_weekly_empty"

    private val allPools = mapOf(
        HOME_GREETING to listOf(
            "One thing at a time. You've got this.",
            "Pick one small thing. I'll keep track of the rest.",
            "A little progress counts.",
            "Day one or day one hundred, starting is still the hardest part.",
            "No dramatic speeches today—just one clean checkmark."
        ),
        HOME_GREETING_MORNING to listOf(
            "Early riser energy noted—let's put it to work.",
            "Morning coffee, light ambition, zero excuses.",
            "Fresh morning, clean slate—pick one small win.",
            "One thing at a time. You've got this.",
            "No dramatic speeches today—just one clean checkmark."
        ),
        HOME_GREETING_LATE_NIGHT to listOf(
            "Still awake? Let's clear one tiny thing and call it a win.",
            "Late-night focus mode—wrap one small thing and get some rest.",
            "Quiet hours, zero distractions—one quick checkmark."
        ),
        HOME_GREETING_FRESH_START to listOf(
            "Missed yesterday? Cool, today is a fresh scoreboard.",
            "Bouncing back is a skill, and you're practicing it right now.",
            "Your streak starts the second you check off one honest task.",
            "Back on the wagon before the dust even settled.",
            "A little progress counts."
        ),
        ONBOARDING to listOf(
            "The app that cares about your schedule more than you do. Possibly too much.",
            "Your tasks are waiting. They aren't angry, just... disappointed.",
            "Procrastination ends here. Or at least, it gets much noisier.",
            "We will remind you. We will find you. And we will notify you.",
            "Helping you remember things you'll probably still forget. But elegantly."
        ),
        TASK_CREATED to listOf(
            "Another task added. Future-you is already sighing.",
            "Successfully scheduled. Now comes the hard part: actually doing it.",
            "Task saved. I'll remember it, but will you?",
            "It is written. You can't un-write it. Well, you can, but I'll judge you.",
            "Great, another thing to nag you about. Let's do this. 🎯",
            "Task locked in. I'm starting the countdown. ⏰",
            "Your optimism in scheduling this is inspiring."
        ),
        TASK_CREATED_LATE_NIGHT to listOf(
            "Late-night planning? Bold time to start reorganizing your life.",
            "Creating tasks at this hour? I respect the commitment.",
            "It's late. At least future-you has a plan.",
            "After-hours productivity. Interesting strategy. I'll allow it.",
            "Scheduling tasks this late. Your optimism is noted.",
            "Night-owl planning session logged; morning-you will have opinions.",
            "Late-night clarity is a superpower until the alarm rings.",
            "Building tomorrow late at night—bold, slightly reckless, deeply human."
        ),
        TASK_CAPTURED to listOf(
            "Got it. Your brain can relax now.",
            "One less thought to keep track of.",
            "It's here when you're ready.",
            "Safely parked in Loose Ends before it escapes your memory.",
            "Caught it mid-flight—no mental sticky notes required.",
            "Tucked away neatly so you can actually finish what you're doing.",
            "Logged in seconds; future-you owes you a coffee.",
            "Freshly captured and waiting patiently without judging you.",
            "Out of your head, onto the shelf—clean move.",
            "Saved for later, when you have actual brainpower to spare.",
            "Consider it held hostage until you give it a date."
        ),
        ONE_UNSCHEDULED_COMMITMENT to listOf(
            "Remember that thing you asked me to keep?",
            "One thought is here whenever you're ready.",
            "Still holding onto this one thought—want to give it a day?",
            "One quiet thought left in limbo; ready to promote it?"
        ),
        ONE_UNSCHEDULED_COMMITMENT_AGING to listOf(
            "{days} days later and this loose end is still waiting politely.",
            "That one Loose End has been here {days} days—it's starting to recognize my wallpaper.",
            "{days} days with zero date—it's basically living rent-free here.",
            "Been waiting {days} days—give this lone loose end a slot before it becomes folklore.",
            "Still holding onto this after {days} days—ready to give it a day?"
        ),
        MULTIPLE_UNSCHEDULED_COMMITMENTS to listOf(
            "No rush. I haven't forgotten these.",
            "Your captured thoughts are right here.",
            "Your Loose Ends shelf is getting cozy—pick one to schedule.",
            "Pick one floating thought today—no need to sort the whole pile.",
            "Scheduling even one of these shrinks the mental clutter immediately."
        ),
        MULTIPLE_UNSCHEDULED_COMMITMENTS_AGING to listOf(
            "Your oldest loose end has been waiting {days} days for a home.",
            "A few unscheduled thoughts have been hanging out up to {days} days now.",
            "{days} days without a date on the oldest one—pick one to schedule today.",
            "Old ideas aren't bad ideas, they just need a calendar invite.",
            "Give one of these aging loose ends a date and let the others breathe.",
            "Your inbox of 'someday' tasks is quietly clearing its throat."
        ),
        TASK_FIRST_SCHEDULED to listOf(
            "It's a date!",
            "A little more organized already."
        ),
        TASK_UPDATED to listOf(
            "Task updated. Modifying history, are we?",
            "I've updated the details. Please don't tell me you're just stalling.",
            "Changes saved. Stick to the new plan, alright?",
            "Got it. Adjusting the nagging parameters.",
            "Updated. Because apparently the first plan wasn't good enough."
        ),
        TASK_DELETED to listOf(
            "Task deleted. Did you actually do it, or just give up? I won't ask.",
            "Erased from existence. Like it never happened.",
            "Task removed. One less thing to worry about.",
            "Poof. It's gone. I'm assuming it was a mistake anyway.",
            "Deleted. Quitting is an option, I suppose. 😏"
        ),
        TASK_RESTORED to listOf(
            "Task restored. Oh, we're doing this again?",
            "It's back! Did you miss it?",
            "Welcome back to the active roster, little task.",
            "Task resurrected. Hope you are ready this time. 🚀",
            "Restored. I knew you couldn't stay away."
        ),
        TASK_PERIOD_IN_PROGRESS to listOf(
            "The window's open. Pick a small step and make it count.",
            "You're inside the Work Period. A little progress still counts.",
            "Multi-day push engaged—small bites beat last-minute panic.",
            "Quiet progress during the window makes the final day boring.",
            "Still time on the Work Period clock; chip away at one corner.",
            "Check-in energy: even twenty focused minutes changes the math.",
            "The calendar window is open just for this—use a slice of it.",
            "Big windows hide big procrastination; grab a small win early.",
            "No heroics needed—just move the needle before the window closes."
        ),
        TASK_PERIOD_START to listOf(
            "Work Period started—no need to finish it all in one sprint.",
            "Day one of this stretch; set the pace you can actually keep.",
            "Fresh Work Period open—grab a small early win."
        ),
        TASK_PERIOD_MID to listOf(
            "You're in the middle stretch now; steady hands win this.",
            "Halfway through the Work Period—keep the momentum quietly rolling.",
            "Mid-window check-in: even twenty focused minutes changes the math."
        ),
        TASK_PERIOD_FINAL_DAY to listOf(
            "Final day of this Work Period—time to stick the landing.",
            "Last stretch of the window; wrap up the loose bits cleanly.",
            "Home stretch today—future-you is rooting for a clean finish.",
            "One last push inside this Work Period and it's off your mind.",
            "Closing out a multi-day push always feels better than extending it."
        ),
        TASK_APPROACHING to listOf(
            "Just a heads up, this is coming for you soon.",
            "You have time, but don't get too comfortable.",
            "Looming in the distance... a task approaches.",
            "I'm giving you advanced warning. Don't say I didn't tell you.",
            "The scheduled deadline is quietly creeping closer. ⏰",
            "Preparation prevents poor performance. Or so they say.",
            "It's on the horizon. Start mentally preparing."
        ),
        TASK_DUE_NORMAL to listOf(
            "It's time. Don't make me repeat myself.",
            "Your scheduled procrastination break is officially over.",
            "It's due. You can do this. I believe in you. Mildly.",
            "Time's up. Time to actually do the thing.",
            "The moment has arrived. Make it happen. 🎯",
            "A task is due. Surprised? You wrote it down.",
            "The clock is running. Time to check this off."
        ),
        TASK_DUE_IMPORTANT to listOf(
            "CRITICAL: Drop what you're doing. It's time. ⚠️",
            "This is not a drill. I repeat, not a drill.",
            "You marked this as important. Prove it.",
            "Urgent! Do not ignore this. Future-you will be furious.",
            "Maximum priority. Get moving, right now.",
            "I'm waving a giant red flag here. Pay attention! 🚨",
            "If you only do one thing today, make it this."
        ),
        TASK_OVERDUE_EARLY to listOf(
            "You're a little late. But I'll let it slide if you do it now.",
            "Missed the deadline by a bit. Let's pretend it was traffic.",
            "Overdue. Not great, not terrible. Yet.",
            "Fashionably late is for parties, not tasks.",
            "We're officially behind schedule. Pick up the pace.",
            "I noticed you haven't done this yet. Need a nudge?",
            "The schedule has slipped, but your momentum hasn't."
        ),
        TASK_OVERDUE_LATE to listOf(
            "Seriously? This is still sitting here?",
            "I'm starting to think you're deliberately ignoring me.",
            "Way overdue. Time is not on our side here.",
            "This task is gathering dust. Are we doing this or not?",
            "I'm judging you in binary. And it's not a 1. 🤖",
            "Is this task a joke to you? Because I don't get it.",
            "I'd do it for you if I had hands. But I don't. So get to work."
        ),
        TASK_SNOOZED to listOf(
            "Snoozed. I'll be back. I always come back.",
            "Kicking the can down the road, are we?",
            "A quick snooze won't make it disappear. But okay. 😅",
            "Snoozing doesn't make it disappear. Nice try though.",
            "Fine, take a breather. But I'm watching you.",
            "Delaying the inevitable. A classic human move.",
            "I'll give you a few minutes. Use them wisely.",
            "First snooze is free—no judgment, just a tiny eyebrow raise.",
            "Bought yourself a pocket of time; spend it better than scrolling.",
            "Pushed back slightly—fair enough, timing matters.",
            "Okay, brief pause granted; don't let the pause turn into a nap.",
            "I'll step aside for a moment and come back right on cue.",
            "One snooze keeps it realistic; let's actually hit the next ring.",
            "Noted—moving the nudge without moving your pride."
        ),
        TASK_SNOOZED_REPEATED to listOf(
            "Again? I noticed. ⏰",
            "That's two snoozes. We're developing a pattern. 😅",
            "Second snooze. Your alarm and I are starting to feel ignored.",
            "Two snoozes in. The task isn't going away on its own.",
            "Another snooze? Bold strategy. Let's see if it pays off.",
            "Round two of snoozing—shall we start calling it a hobby?",
            "Twice pushed back; at least you're consistent.",
            "Two strikes on snooze—next time try a 5-minute start instead.",
            "Snooze number two logged gently in the archives.",
            "Still dodging this one? Give me a real time if today isn't working."
        ),
        TASK_SNOOZED_REPEATED_HIGH to listOf(
            "Multiple snoozes? At this point, we're negotiating.",
            "Another snooze. I'm beginning to think 'later' is the actual plan. 😅",
            "Repeated snoozes detected. Your future self is quietly weeping.",
            "Snoozed again. The task is practically part of the furniture now.",
            "Snooze streak active. Let me know when you're ready to execute. ⏰",
            "We're well past a quick breather—want to reschedule properly?",
            "Serial snoozer badge unlocked; maybe shrink the task into step one.",
            "This task has been postponed so much it deserves a loyalty card.",
            "Procrastination loop detected—break it with two minutes of action.",
            "If you snooze it again, I'm going to ask if it even belongs on today.",
            "At this rate, the snooze button is doing more cardio than we are.",
            "No lecture, just math: snoozing takes longer than starting small.",
            "Plot twist—what if you actually opened the task instead of the snooze button?",
            "We've reached the 'just pick a realistic day' stage of snoozing."
        ),
        COMPLETION_NORMAL to listOf(
            "Task completed. Finally.",
            "Crossed off the list. Feels good, doesn't it? 📋",
            "One less thing to nag you about. Good job.",
            "Look at you, being all responsible.",
            "Done. I'm mildly impressed.",
            "Task annihilated. Well played. 🚀",
            "You did it! I always believed in you. Mostly.",
            "Another victory for productivity."
        ),
        COMPLETION_EARLY_MORNING to listOf(
            "Knocked it out before sunrise; that's rare main-character energy.",
            "Morning win locked in before the world even woke up.",
            "Early start, clean checkmark—this day is off to a sharp start."
        ),
        COMPLETION_LATE_NIGHT to listOf(
            "Late-night finish logged—now go get some actual sleep.",
            "After-hours completion counts double in spirit, single in stats.",
            "Midnight checkbox cleared—rest well, night owl."
        ),
        COMPLETION_EARLY to listOf(
            "Early? Well, look at you.",
            "You beat the clock. I wasn't ready for that.",
            "Done before the alarm. That's actually impressive. 🎯",
            "You finished early. The reminder didn't even get a chance to annoy you.",
            "Proactive completion. Look at us, staying ahead of schedule.",
            "Wrapped up with spare minutes—are you feeling okay?",
            "Finished before the chime; the timer looks mildly betrayed.",
            "Ahead of schedule and under stress—keep that secret formula."
        ),
        COMPLETION_RECURRING to listOf(
            "Completed! Until next time... because it never really ends. 🔁",
            "Done for now. See you at the next occurrence.",
            "Crossed off. But don't get too comfortable, it's coming back.",
            "Finished. The cycle continues.",
            "You won the battle, but the recurring war rages on.",
            "Completed. Resetting the trap for next time.",
            "Done! Another occurrence checked off the roster.",
            "Great job! It's like deja vu all over again."
        ),
        COMPLETION_STREAK to listOf(
            "Look at that streak! You're unstoppable. 🔥",
            "Another day, another victory. The streak lives on! 🏆",
            "You're on fire! Metaphorically, of course.",
            "Consistency is key, and you've got the whole keyring.",
            "A streak like that deserves a reward. But all I have is text.",
            "Killing it! Keep this momentum going.",
            "You're making this look easy. Don't stop now.",
            "Flawless execution. The streak continues!",
            "Bounced back and kept the momentum alive—that's the real win.",
            "Momentum stays locked in; yesterday's excuses don't steer today.",
            "Another streak checkmark secured—consistency looks good on you.",
            "Steady follow-through beats a loud excuse every single time."
        ),
        CALENDAR_EMPTY to listOf(
            "A little breathing room.",
            "An open day. I can be quiet about it. Probably.",
            "Some room to think. Or just enjoy the quiet."
        ),
        EMPTY_STATE_NO_TASKS to listOf(
            "Either you're incredibly organized, or you've forgotten to make a checklist. I'm choosing optimism.",
            "Nothing here yet. The silence is deafening.",
            "A blank canvas. Or a terrifying void. Your choice.",
            "Zero tasks. Are you a wizard?",
            "Add a task, or I might start inventing them for you."
        ),
        EMPTY_STATE_ALL_CAUGHT_UP to listOf(
            "Mission Complete! Your future self is proud of you.",
            "All caught up! You may now return to your scheduled doom-scrolling. 🏆",
            "Zero pending tasks. Is this what enlightenment feels like?",
            "You cleared the board. Take a well-deserved nap.",
            "Nothing left to do. I'm officially useless until tomorrow."
        ),
        MISSION_MODE_WARNING to listOf(
            "Warning! Your task is one week out. Do not let this surprise you!",
            "Alert! Incoming priority task on the horizon.",
            "This is your official Mission Mode early warning.",
            "Radar detects a massive task approaching. Prepare yourself.",
            "Advance notice: things are about to get real."
        ),
        MISSION_MODE_WARNING_PLAN to listOf(
            "Advance notice: A key task for your plan is coming up.",
            "Preparing the ground for your plan goal. Stay sharp.",
            "Target acquired on your plan horizon. Keep moving.",
            "Plan commitment ahead. Stay ahead of the deadline. 🎯",
            "Strategic roadmap alert: important milestone approaching."
        ),
        MISSION_MODE_DUE to listOf(
            "24 hours remaining! Panic mode optional, preparation mandatory!",
            "This task is DUE NOW! Do it now. Your future self has enough problems.",
            "MISSION CRITICAL: Drop everything and execute.",
            "No more delays. The mission starts now. 🚨",
            "Red alert. Get this done immediately."
        ),
        MISSION_MODE_DUE_OVERDUE to listOf(
            "We're past the deadline now. Let's handle this mission.",
            "Overdue territory. Time to clear the slate and execute.",
            "Better late than never. Let me know when you are ready.",
            "Deadline has passed. Time to face the music and complete it.",
            "Past due, but not lost. Execute now and recover."
        ),
        MISSION_MODE_DUE_SNOOZED to listOf(
            "We've bought ourselves extra time already. Let me know when you're ready.",
            "Snooze interval elapsed. The mission demands action now.",
            "Time's up for real this time. Let's get it done.",
            "No more snoozing. Time to finish what you started.",
            "Extension window closed. Execute the mission.",
            "One extra breather down—now let's actually clear this.",
            "Bonus minutes spent; time to turn intention into motion.",
            "Alarm's back from its brief coffee break—your move.",
            "Your snooze receipt just printed; ready to wrap this up?",
            "Pause button retired—let's knock out the first two minutes."
        ),
        MISSION_MODE_DUE_SNOOZED_REPEATED to listOf(
            "Snooze interval elapsed again. The mission requires execution, not negotiations.",
            "Repeated snooze detected. The deadline remains non-negotiable.",
            "Time's up for real this time. Multiple extensions expired. 🚨",
            "Extension window closed again. Execute the priority mission now.",
            "Another snooze cycle complete. It's showtime.",
            "Multiple snoozes logged—either start tiny or move it honestly.",
            "We're looping on snooze; break the spell with one quick step.",
            "The snooze button can't solve this one for you—open the task.",
            "Encore snooze finished; even a five-minute start beats round four.",
            "I'm officially out of polite ways to say 'it's still waiting'."
        ),
        MISSION_MODE_DUE_RECURRING to listOf(
            "Round two. Same mission, new occurrence. 🔁",
            "The routine continues. Let's knock out this occurrence.",
            "Another cycle of consistency. You know what to do.",
            "Recurring priority event active. Keep the routine alive.",
            "The cycle returns. Show it who is boss."
        ),
        MISSION_MODE_DUE_PLAN to listOf(
            "One more step toward the bigger picture. 🎯",
            "A key commitment for your plan. Let me know when you're ready to check it off.",
            "Crucial progress for your overarching goal. Time to execute.",
            "Plan objective active. This step pushes the goal forward.",
            "High impact milestone due. Execute for maximum progress."
        ),
        MISSION_MODE_COMPLETION to listOf(
            "Mission accomplished. The world is safe once more. 🫡",
            "Critical task neutralized. Excellent work.",
            "Mission success. Returning to base.",
            "You clutched it! Mission completed successfully. 🚀",
            "Priority threat eliminated. You earned a break.",
            "Target cleared without needing another alarm—clean work.",
            "Mission closed; your nervous system thanks you.",
            "From urgent buzz to silent victory—nicely handled.",
            "Checked off under pressure; solid follow-through.",
            "That one's off your mind for good—enjoy the quiet."
        ),
        MISSION_MODE_COMPLETION_EARLY to listOf(
            "Mission crushed ahead of schedule! Outstanding initiative.",
            "You neutralized the threat before the clock ran out.",
            "Early victory locked in. Peak efficiency achieved.",
            "Target eliminated early. Excellent work.",
            "Finished ahead of deadline. Return to base and celebrate."
        ),
        MISSION_MODE_COMPLETION_STREAK to listOf(
            "Streak protected! Mission complete! 🔥",
            "Another victory locked in. Look at that momentum! 🏆",
            "Flawless execution. The streak continues!",
            "Unstoppable momentum. Priority task conquered.",
            "Masterclass performance. Streak intact and thriving."
        ),
        MISSION_MODE_COMPLETION_RECURRING to listOf(
            "Mission success. See you at the next occurrence.",
            "Cycle complete! Resetting the trap for next time. 🔁",
            "Done for today. Consistency wins again.",
            "Recurring commitment cleared. The schedule stays clean.",
            "Occurrence checked off. Until the routine repeats."
        ),
        WIDGET to listOf(
            "Your tasks are waiting. Faithfully.",
            "Let's see what future-you has agreed to deal with.",
            "Quick glance at your impending responsibilities.",
            "Widget initialized. Get to work.",
            "Always watching. Always waiting. Do your tasks."
        ),
        WIDGET_OVERDUE to listOf(
            "Your widget has one small complaint: that overdue task. ⏰",
            "Your task list has an overdue situation developing.",
            "That task has been waiting. Your widget has noticed.",
            "Overdue task detected on your home screen. Shall we clear it?",
            "Notice anything overdue here? Your schedule certainly does. 🎯"
        ),
        WIDGET_OVERDUE_LATE to listOf(
            "Still overdue. I see we're giving it character development. ⏰",
            "That task has been sitting here long enough to acquire squatters' rights.",
            "Way past due. Your home screen is starting to look like a backlog exhibit.",
            "Overdue task still pending. Time is not on our side here. 🤖",
            "That overdue item is becoming part of the home screen furniture."
        ),
        PLAN_START to listOf(
            "Big plans? Start with a name.",
            "What's the goal? Even a big one can start small.",
            "Give it a title first—we'll figure out the steps together.",
            "Every finished project started as a slightly vague idea.",
            "Name the mission; perfection can show up later.",
            "Keep it simple enough that future-you still recognizes it."
        ),
        PLAN_CREATED to listOf(
            "Alright. Big ambitions. I respect the optimism. 🎯",
            "A fresh plan! Let's see how long our motivation lasts.",
            "Grand visions recorded. Now for the pesky execution part.",
            "Plan saved. I'm ready when you are. Or when you finally start.",
            "Another milestone on the roadmap of ambition.",
            "New plan on the board—let's turn vibes into checkpoints.",
            "Long-term goal locked in; future-you can't pretend it wasn't your idea.",
            "Fresh blueprint saved—now feed it one realistic first step.",
            "Ambitious, organized, slightly optimistic—classic plan launch."
        ),
        PLAN_NO_TASKS to listOf(
            "A noble goal. Now we just need to introduce it to some actual tasks.",
            "Plans are great, execution is better. Add a task when you're ready.",
            "This plan is currently operating entirely on good vibes. Let's add some tasks.",
            "An empty plan is just a daydream with a deadline. Let's populate it. 💡",
            "Waiting for your command. Add a task to get this show on the road.",
            "Zero steps yet—even one tiny checkbox makes it real.",
            "Nice title, mysterious lack of steps; care to fix that?",
            "A goal without steps is just a wish wearing a suit.",
            "Drop in the very next action—you don't need the whole roadmap yet."
        ),
        PLAN_PROGRESS_START to listOf(
            "First domino has fallen. Momentum has officially entered the chat. 🚀",
            "The journey of a thousand miles has begun. Don't trip on the first step.",
            "Progress detected! The plan is officially no longer theoretical.",
            "First task crossed off. We're actually doing this.",
            "And so it begins. Keep that energy going.",
            "Off the starting line—hardest percentage is always zero to one.",
            "First checkmark in the books; the plan is officially awake.",
            "Small start, real traction—let's keep nudging it forward."
        ),
        PLAN_PROGRESS_MID to listOf(
            "Halfway there. Look at us, actually following through.",
            "50% complete. The summit is in sight, keep climbing.",
            "Solid progress! You're past the halfway mark of resistance.",
            "Look at those completion bars move. Very satisfying.",
            "We are firmly in the middle. Time to power through.",
            "Half the plan is behind you—quit now and you wasted the good part.",
            "Fifty percent done; the messy middle is officially losing.",
            "Past the midpoint—momentum is finally working for you.",
            "Progress bar hits halfway, and my skepticism quietly retreats."
        ),
        PLAN_PROGRESS_COMPLETE to listOf(
            "100% of tasks completed. You actually pulled it off! 🏆",
            "Every single task checked off. Absolute masterclass in execution.",
            "All tasks complete! Feel free to bask in the glory.",
            "Peak productivity achieved. Well executed.",
            "Not a single loose step left—clean sweep across the board.",
            "Full bar, zero excuses left standing."
        ),
        PLAN_DEADLINE_APPROACHING to listOf(
            "That deadline is getting closer than personal space guidelines recommend. ⏰",
            "The deadline is quietly judging our pace.",
            "Approaching deadline alert! Time to shift into gear.",
            "The calendar is reminding us about that deadline. Just a heads up."
        ),
        PLAN_DEADLINE_TODAY to listOf(
            "The deadline is TODAY. Today is the day of destiny! ⚠️",
            "Zero days remaining until the deadline. Showtime!",
            "Today's the day the deadline arrives. Let's finish strong.",
            "Final countdown active. Goal deadline arrives today.",
            "The day has arrived. Push through the final stretch."
        ),
        PLAN_DEADLINE_PASSED to listOf(
            "The deadline has quietly slipped past us. Shall we adjust the timeline or conquer it today?",
            "Deadline came and went. No shame, let's pick up where we left off.",
            "Time travel isn't invented yet, but we can still crush this goal right now.",
            "Behind schedule, but the goal is still worth conquering.",
            "Past the target date. Let's clear the backlog and finish it."
        ),
        PLAN_COMPLETED to listOf(
            "Plan marked completed! Goal achieved and safely in the history books.",
            "Victory lap time. You set a goal and conquered it. 🎯",
            "Goal completed. Take a bow, you earned it.",
            "Masterpiece finished. Every milestone crossed off. 🏆",
            "Target achieved! Time to set an even bigger goal.",
            "From blank title to finished plan—seriously nice follow-through.",
            "Plan wrapped up cleanly; go enjoy the rare quiet satisfaction.",
            "Another long-term promise kept to yourself.",
            "Closed the loop on a big goal—that's the stuff that compounds."
        ),
        PLAN_ARCHIVED to listOf(
            "Plan archived. Resting peacefully in the archives of ambition.",
            "Filed away for another day. No loose ends left behind.",
            "Archived. Until we meet again, old goal.",
            "Preserved in history. Stored safely in the archives.",
            "Moved to cold storage. Ambition paused for now."
        ),
        PLAN_REOPENED to listOf(
            "Plan reactivated! The comeback tour starts right now. 🚀",
            "Dusting off an old ambition. Let's give it another round.",
            "Reopened. Unfinished business awaits!",
            "Back in action! Time to finish what we started.",
            "Goal reactivated. Let's conquer the remaining steps."
        ),
        ACTIVITY_SESSION_START to listOf(
            "Timer rolling—just focus on the next few minutes.",
            "Session started; I'll keep an eye on the clock for you.",
            "Focus mode engaged—ignore the tabs that don't pay rent.",
            "Clock is ticking gently; dive in before you overthink it.",
            "You hit start, which already beats half of your to-do list.",
            "One focused block, one honest attempt—let's go.",
            "Hands on the task, notifications on standby.",
            "No multitasking heroics—just this one thing for now.",
            "Starting small is still starting; I'll check in shortly.",
            "Timer set—time to turn 'I should' into 'I did'."
        ),
        ACTIVITY_SESSION_EXTEND to listOf(
            "Extra time granted—keep that groove going.",
            "Adding a few more minutes because you're actually in the zone.",
            "Extending the clock? Look at you protecting your momentum.",
            "More time on the board—finish strong without rushing.",
            "Fair extension; deep work hates being interrupted mid-sentence.",
            "Timer bumped—ride the focus wave while it lasts.",
            "A few more minutes added; make this stretch count.",
            "Extension locked in—no guilt when you're actually working."
        ),
        ACTIVITY_SESSION_EARLY to listOf(
            "Finished before the check-in? Someone's showing off.",
            "Done early—the timer didn't even get to clear its throat.",
            "Wrapped up with clock to spare; enjoy the bonus minutes.",
            "Beat your own estimate—rare and deeply respectable.",
            "Early finish logged; take the win and stretch your shoulders.",
            "Ahead of the buzzer—clean execution.",
            "That wrapped up faster than expected; nice focus.",
            "Check-in cancelled by sheer competence."
        ),
        ACTIVITY_CHECK_DISMISSED to listOf(
            "Check-in brushed aside—I'll assume you're busy crushing it.",
            "Dismissed the nudge; keep your momentum rolling.",
            "Silenced the check-in—just don't forget to finish strong.",
            "Okay, I'll step back quietly while you wrap up.",
            "Nudge cleared; drop back in when you're ready to close it out.",
            "No worries, check-in skipped—the task is still waiting cleanly."
        ),
        INSIGHT_ON_TIME_HIGH to listOf(
            "Alarm clocks are genuinely intimidated by your timing.",
            "Main-character punctuality detected across the board.",
            "The due time rang and you were already holding the broom.",
            "Clinically punctual; my dramatic reminders feel unemployed.",
            "Even the calendar is sitting up straighter right now.",
            "Arriving on time to your own checklist like a legend.",
            "Timing this crisp belongs in a productivity museum.",
            "Due dates barely get to blink before they're crossed off.",
            "You're basically speedrunning responsibility on hard mode.",
            "My nagging budget went completely unspent this round."
        ),
        INSIGHT_ON_TIME_MID to listOf(
            "Mild turbulence, mostly landing the plane upright.",
            "Chaotic-but-capable energy is keeping this ship afloat.",
            "Half precision pilot, half dramatic last-minute drift.",
            "Close enough to on time that I'll pretend I didn't sweat.",
            "The deadline gets slightly nervous, then everything works out.",
            "Solid rhythm with just enough plot twist to keep it spicy.",
            "Respectable landing; only a few tasks skidded past the cone.",
            "Not quite Swiss-watch territory, definitely not a dumpster fire.",
            "Mostly beating the clock, occasionally negotiating with it.",
            "A little zigzag on the runway, still stuck the landing."
        ),
        INSIGHT_ON_TIME_LOW to listOf(
            "Deadlines are currently being treated as polite suggestions.",
            "Bold move running entirely on 'eventually' vibes.",
            "The clock is decorative, apparently—and yet stuff got done.",
            "Fashionably late to the checklist, still making an entrance.",
            "Time is a flat circle, and those due dates know it.",
            "Dramatic forgiveness granted; late checkmarks still count.",
            "Schedule slippage achieved, morale somehow still intact.",
            "Not on time, not defeated—call it strategic delay energy.",
            "Those deadlines worked hard just to become loose vibes.",
            "Eventually is a valid timezone, and these tasks live there."
        ),
        INSIGHT_SNOOZE_CLEAN to listOf(
            "Zero snoozes—first-bell legend behavior.",
            "The snooze button is collecting dust and questioning its purpose.",
            "No negotiations with time, just pure checkbox dominance.",
            "Not a single tactical retreat; wildly clean finishes.",
            "The alarm barely finished its sentence before you moved.",
            "Snooze button officially ghosted this period.",
            "Straight to execution, zero detour through 'five more minutes'.",
            "Cleanest streak in the house; the buzzer approves.",
            "Zero postponements—did someone swap out your phone?",
            "Not one 'later' tapped; the alarm clock is shedding a proud tear."
        ),
        INSIGHT_SNOOZE_LIGHT to listOf(
            "A couple light snoozes—call it a tactical warm-up stretch.",
            "Only mild flirting with the snooze button this round.",
            "One or two polite delays before the real work kicked in.",
            "Brief coffee-grab detour logged; no permanent damage.",
            "Just a tiny negotiation with time before caving to progress.",
            "Snooze button got a cameo, not the starring role.",
            "Light delay energy; still wrapped it up cleanly.",
            "Tapped snooze politely once, then handled business.",
            "Minor buffer applied—honestly, pretty tame.",
            "One harmless postponement before momentum took the wheel."
        ),
        INSIGHT_SNOOZE_HEAVY to listOf(
            "Practically sharing rent with the snooze button at this point.",
            "Serial renegotiator of time detected in the logs.",
            "The snooze button is doing more cardio than the calendar.",
            "Three-plus pushes—might be time to give that task a real slot.",
            "Snooze button got promoted to executive assistant this week.",
            "At this pace, 'later' deserves its own recurring meeting.",
            "Strong loyalty to the snooze button; questionable strategy.",
            "That task has been deferred enough to qualify for frequent flyer miles.",
            "Bold commitment to hitting snooze—try shrinking step one instead.",
            "The snooze button just requested overtime pay."
        ),
        INSIGHT_FOCUS_SHORT to listOf(
            "Quick sprint logged—suspiciously efficient energy.",
            "Tiny focus burst, zero drama, still counts.",
            "Speedrun session detected; in, out, checkbox gone.",
            "Short block, clean dent in the list.",
            "Blink and you missed that sprint—nice start.",
            "Micro-focus mode activated; small timers beat zero timers.",
            "Quick cameo from your attention span, well spent.",
            "Just enough timer to break the starting-friction curse.",
            "Compact focus block—clean, snappy, respectful of your brain.",
            "Bite-sized timer deployed; procrastination didn't see it coming."
        ),
        INSIGHT_FOCUS_MEDIUM to listOf(
            "Locked in for a real block—actual adulting detected.",
            "Solid focus stretch; distractions got left on read.",
            "Respectable timer work—no tab-hopping chaos survived.",
            "Clean mid-length sprint right in the sweet spot.",
            "Steady groove achieved; future-you sends a fist bump.",
            "Real momentum hours—kept the noise outside the door.",
            "Focused long enough to make the checklist slightly nervous.",
            "Balanced session—enough time to ship, not enough to burn out.",
            "Proper deep-breath concentration logged in the ledger.",
            "Phone stayed down, progress went up—love that plotline."
        ),
        INSIGHT_FOCUS_LONG to listOf(
            "Deep-work wizardry confirmed—someone brought the montage music.",
            "Serious focus mileage logged; even the timer looked impressed.",
            "Full main-character montage energy across that stretch.",
            "Heavy-duty concentration achieved—remember to drink water.",
            "Over an hour locked in; distractions stood zero chance.",
            "Legendary focus block—your checklist just filed for mercy.",
            "Long-haul tunnel vision deployed cleanly.",
            "That wasn't a timer, that was a productivity expedition.",
            "Marathon focus session in the books; take a proper stretch.",
            "Deep-focus boss battle won without a single scroll detour."
        ),
        INSIGHT_WINDOW_MORNING to listOf(
            "Early-bird checkbox hunter strikes before noon.",
            "Morning brain is carrying the entire operation right now.",
            "Sunrise momentum confirmed—coffee clearly pulled its weight.",
            "Peak output happens before lunch; protect those golden hours.",
            "Knocking out tasks while the day is still stretching.",
            "Morning version of you is frighteningly organized.",
            "First half of the day is where the magic lives.",
            "Breakfast, ambition, and an unreasonable number of checkmarks.",
            "Early hours stay undefeated in this dataset.",
            "Before noon is your certified no-nonsense power zone."
        ),
        INSIGHT_WINDOW_AFTERNOON to listOf(
            "Post-lunch momentum is doing the heavy lifting here.",
            "Afternoon shift clocks in and actually clears the board.",
            "Caffeine and mid-day willpower joined forces seamlessly.",
            "Prime output hits while the sun is dead center.",
            "The 2pm slump tried, then politely walked away.",
            "Midday engine runs surprisingly smooth on this schedule.",
            "No morning heroics needed—just steady afternoon execution.",
            "Afternoon focus takes the crown this round.",
            "Right between lunch and dinner is your certified power zone.",
            "Midday checkboxes didn't stand a chance against that groove."
        ),
        INSIGHT_WINDOW_EVENING to listOf(
            "Golden-hour finisher energy—crushing it as the sky dims.",
            "Sunset sprint specialist detected in the charts.",
            "Evening brain shows up late and still carries the team.",
            "After-hours momentum beats the daylight shift cleanly.",
            "Closing out the day like it owes you money.",
            "Prime productivity waits until the streetlights flick on.",
            "Evening wins stack up quietly every single time.",
            "Late-afternoon wrap-up turns into the real main event.",
            "Calm evening groove keeps those checkboxes dropping.",
            "Daylight was just the trailer; evening is the feature film."
        ),
        INSIGHT_WINDOW_NIGHT to listOf(
            "Midnight gremlin productivity—shipping while everyone sleeps.",
            "Owl-hour legend confirmed; daylight is optional.",
            "The moon clocked in and so did your focus.",
            "Late-night brain unlocked forbidden efficiency levels.",
            "Crossed off tasks after bedtime—respect, plus go sleep.",
            "Nocturnal checkbox syndicate operating at peak output.",
            "Quiet house, zero pings, maximum late-night throughput.",
            "After-midnight wins hit different, even if morning disagrees.",
            "Running on moonbeams and sheer determination right now.",
            "The sun clocked out and your momentum immediately clocked in."
        ),
        INSIGHT_COMPARE_UP to listOf(
            "Climbing the charts—glow-up arc officially underway.",
            "Outpacing the last stretch cleanly; keep the tape rolling.",
            "Upward trajectory confirmed; momentum is feeling loud.",
            "Beating your previous self without even breaking character.",
            "Higher bar cleared—sequel is officially better than the original.",
            "Quiet glow-up spotted right in the comparison bars.",
            "More checkmarks than last time; trendline is beaming.",
            "Stronger pace this round—take the mini victory lap.",
            "Fresh high score energy brewing in the numbers.",
            "Last period just got politely outrun."
        ),
        INSIGHT_COMPARE_FLAT to listOf(
            "Dead heat with last time—tiebreaker drama unlocked.",
            "Consistency royalty behavior; carbon-copy rhythm.",
            "Exact same score—suspiciously balanced universe right now.",
            "Holding steady like a metronome in a thunderstorm.",
            "Zero drop, zero spike—pure reliable groove.",
            "Neck and neck with the previous stretch; respect the poise.",
            "Matching your own pace to the exact checkmark.",
            "Even steven—pick one tiny bonus task to tip the scale.",
            "Remarkably steady output; the chart is vibing.",
            "Same score twice in a row—the algorithm thinks it's deja vu."
        ),
        INSIGHT_COMPARE_DOWN to listOf(
            "Plot twist: lighter stretch—call it the rest arc.",
            "Filler episode in the season; the finale still slaps.",
            "Cooler pace than last time, zero shame—seasons breathe.",
            "Smaller number this round; recharge counts as strategy too.",
            "Quiet chapter before the next comeback montage.",
            "Not every week needs fireworks—steady recovery mode on.",
            "Took the foot off the gas briefly; engine's still warm.",
            "Lower tally, intact spirit—ready for a cheeky bounce-back.",
            "Pacing dip spotted; pick one easy win whenever you're game.",
            "Strategic cooldown arc logged; the comeback is already queued."
        ),
        INSIGHT_LOOSE_END_FRESH to listOf(
            "Just chilling without a date—light squatting detected.",
            "Fresh loose end keeping one foot on the couch.",
            "Newly parked with no calendar invite yet.",
            "Still fresh; give it a day before it gets comfy.",
            "Unscheduled and vibing—totally fine for now.",
            "Hanging out in limbo, not even dusty yet.",
            "Low-urgency floater waiting for its moment.",
            "Captured safely; zero pressure while it's brand new.",
            "Parked cleanly on the shelf for a calm minute later.",
            "No date yet, zero drama—just stretching its legs."
        ),
        INSIGHT_LOOSE_END_AGED to listOf(
            "Basically living rent-free in your Loose Ends at this point.",
            "This task is about to start watering your houseplants.",
            "Aging like fine cheese—either schedule it or release it.",
            "Been floating long enough to recognize my wallpaper.",
            "Needs an eviction notice or a proper calendar spot.",
            "Unscheduled for days—are we keeping it or setting it free?",
            "Quietly collecting dust while pretending to be 'soon'.",
            "Time to promote this veteran thought or wave goodbye.",
            "It's been waiting politely; give it a date or mercy.",
            "This loose end just asked where the spare keys are."
        ),
        INSIGHT_PLAN_ZERO_STEPS to listOf(
            "All title, zero plot so far—dramatic anticipation building.",
            "Gorgeous plan cover, mysteriously blank first chapter.",
            "Operating strictly on vibes and optimism right now.",
            "Big movie poster energy, waiting on the actual script.",
            "No steps completed yet—drop in one tiny first domino.",
            "That plan is staring at its own empty checklist waiting.",
            "Strong name, shy execution—add one bite-sized step.",
            "Currently a daydream wearing a fancy folder.",
            "Ready for scene one whenever you feel like typing it.",
            "Suspiciously empty checklist—one 2-minute step breaks the ice."
        ),
        INSIGHT_WEEKLY_EMPTY to listOf(
            "Stealth mode week—zero footprints left on the ledger.",
            "Suspiciously quiet week; we'll call it a tactical reset.",
            "Blank scoreboard this week—next one is wide open.",
            "Not a single checkmark spotted; the list missed you.",
            "Calmest week in recorded history—ready for a soft comeback?",
            "Plot armor week: taking a breather before act two.",
            "Zero completions logged, infinite potential still intact.",
            "The checkboxes took a vacation too, apparently.",
            "Quiet stretch on the books—one small win breaks the ice.",
            "Zero noise, zero clutter—prime runway for a fresh streak."
        )
    )

    fun getPool(poolId: String): List<String> = allPools[poolId] ?: emptyList()
}
