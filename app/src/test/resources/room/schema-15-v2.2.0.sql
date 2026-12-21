CREATE TABLE IF NOT EXISTS `plans` (
    `id` TEXT NOT NULL,
    `name` TEXT NOT NULL,
    `description` TEXT NOT NULL,
    `icon` TEXT NOT NULL,
    `deadline` TEXT,
    `status` TEXT NOT NULL,
    `createdAtMs` INTEGER NOT NULL,
    `category` TEXT NOT NULL,
    `categorySource` TEXT NOT NULL,
    `color` TEXT NOT NULL,
    `colorSource` TEXT NOT NULL,
    `completedAtMs` INTEGER,
    PRIMARY KEY(`id`));
CREATE TABLE IF NOT EXISTS `reminders` (
    `id` TEXT NOT NULL,
    `title` TEXT NOT NULL,
    `date` TEXT NOT NULL,
    `time` TEXT NOT NULL,
    `isActive` INTEGER NOT NULL,
    `priority` TEXT NOT NULL,
    `notes` TEXT NOT NULL,
    `subTasksRaw` TEXT NOT NULL,
    `motivation` TEXT NOT NULL,
    `recurrenceType` TEXT NOT NULL,
    `recurrenceInterval` INTEGER NOT NULL,
    `notify7Days` INTEGER NOT NULL,
    `notify24Hours` INTEGER NOT NULL,
    `notifyDueNow` INTEGER NOT NULL,
    `planId` TEXT,
    `recurrenceDaysOfWeek` TEXT NOT NULL,
    `recurrenceMonthlyMode` TEXT NOT NULL,
    `recurrenceYearlyMode` TEXT NOT NULL,
    `recurrenceOrdinal` TEXT NOT NULL,
    `recurrenceWeekday` TEXT NOT NULL,
    `recurrenceYearlyMonth` INTEGER NOT NULL,
    PRIMARY KEY(`id`),
    FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL );
CREATE TABLE IF NOT EXISTS `reminder_occurrences` (
    `id` TEXT NOT NULL,
    `templateId` TEXT,
    `title` TEXT NOT NULL,
    `priority` TEXT NOT NULL,
    `date` TEXT NOT NULL,
    `time` TEXT NOT NULL,
    `status` TEXT NOT NULL,
    `completedAtMs` INTEGER,
    `subTasksRaw` TEXT NOT NULL,
    `snoozedUntilMs` INTEGER,
    `notify7Days` INTEGER NOT NULL,
    `notify24Hours` INTEGER NOT NULL,
    `notifyDueNow` INTEGER NOT NULL,
    `planId` TEXT,
    `snoozeCount` INTEGER NOT NULL,
    PRIMARY KEY(`id`),
    FOREIGN KEY(`templateId`) REFERENCES `reminders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL ,
    FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL );
CREATE TABLE IF NOT EXISTS `plan_note_sections` (
    `id` TEXT NOT NULL,
    `planId` TEXT NOT NULL,
    `title` TEXT NOT NULL,
    `content` TEXT NOT NULL,
    `sortOrder` INTEGER NOT NULL,
    `createdAtMs` INTEGER NOT NULL,
    `updatedAtMs` INTEGER NOT NULL,
    PRIMARY KEY(`id`),
    FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE TABLE IF NOT EXISTS `plan_steps` (
    `id` TEXT NOT NULL,
    `planId` TEXT NOT NULL,
    `text` TEXT NOT NULL,
    `isCompleted` INTEGER NOT NULL,
    `sortOrder` INTEGER NOT NULL,
    `createdAtMs` INTEGER NOT NULL,
    `updatedAtMs` INTEGER NOT NULL,
    PRIMARY KEY(`id`),
    FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE INDEX IF NOT EXISTS `index_plan_note_sections_planId_sortOrder` ON `plan_note_sections` (`planId`, `sortOrder`);
CREATE INDEX IF NOT EXISTS `index_plan_note_sections_planId` ON `plan_note_sections` (`planId`);
CREATE INDEX IF NOT EXISTS `index_plan_steps_planId_sortOrder` ON `plan_steps` (`planId`, `sortOrder`);
CREATE INDEX IF NOT EXISTS `index_plan_steps_planId` ON `plan_steps` (`planId`);
CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_date_time` ON `reminder_occurrences` (`date`, `time`);
CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_planId` ON `reminder_occurrences` (`planId`);
CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_status` ON `reminder_occurrences` (`status`);
CREATE INDEX IF NOT EXISTS `index_reminder_occurrences_templateId` ON `reminder_occurrences` (`templateId`);
CREATE INDEX IF NOT EXISTS `index_reminders_planId` ON `reminders` (`planId`);
CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT);
INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '4663e394602dcb63997987021a68ace0');
PRAGMA user_version = 15;
