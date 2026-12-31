# Privacy Policy for Tsk.R: Procrastinateless

**Effective Date:** December 29, 2026
**App Version:** 3.0.0 (`com.brixavier.tskr`)
**Developer:** Brixavier
**Contact Email:** [brixavier03@gmail.com](mailto:brixavier03@gmail.com)

---

### 1. Overview
Tsk.R: Procrastinateless ("the App") is committed to protecting your privacy. Tsk.R is designed as an **offline-first productivity app**, meaning your tasks, Loose Ends, Work Periods, Plans, rich notes, Activity Mode sessions, and Insights stay strictly on your device. This Privacy Policy explains what information is stored locally, what permissions the App uses, and how third-party services integrated into the App (such as Google AdMob and Google Play Services) handle data.

---

### 2. Information Collection, Local Storage & Backups
* **No Account Required:** Tsk.R does not require account registration and does not collect personally identifiable information (PII) such as your name, email address, phone number, or physical location.
* **Local Productivity Data:** All reminders, recurring schedules, Work Periods, Loose Ends (unscheduled captures), Plans, plan steps, rich-text notes, and Activity Mode session records are stored locally on your device in an application-private SQLite/Room database.
* **Preferences & Settings:** Theme mode (`System` / `Light` / `Dark`), streak counters, onboarding state, notification sound selections (URIs chosen via your device's sound picker), and widget display preferences (such as hiding Loose Ends titles) are stored locally in Android `SharedPreferences`.
* **Offline Insights & Personality:** All habit analytics (punctuality rates, snooze statistics, elapsed Activity Mode session times, productive time-of-day windows, aging nudges, and coaching messages) are calculated **100% locally and deterministically on your device**. No AI APIs, analytics trackers, or external servers receive your task content.
* **Quick Capture & Share Intents:** When you capture text using the Quick Settings tile, launcher shortcut, Android Share sheet (`text/plain`), or Android AppFunctions integration, the shared text is processed locally on your device to create a draft in Loose Ends. It is never uploaded by Tsk.R.
* **Local Backup & Recovery:** If you choose to export or restore a backup via **Settings → Backup & recovery**, Tsk.R uses Android's Storage Access Framework so **you** select the destination or file. Tsk.R only reads or writes the specific backup archive you select and does not upload backups to developer-operated servers.
* **Android Auto Backup:** Android's standard system backup (`allowBackup="true"`) is enabled so your device may back up app data to your personal Google account according to your device's system backup settings.

---

### 3. Permissions Used
Tsk.R requests only the permissions needed to deliver reliable alarms, widgets, quick capture, and advertising support:

* **Internet & Network Access (`INTERNET`, `ACCESS_NETWORK_STATE`):** Used solely to load Google AdMob ads and display User Messaging Platform (UMP) privacy consent choices.
* **Advertising ID (`com.google.android.gms.permission.AD_ID`):** Used by Google Mobile Ads (AdMob) for ad serving, frequency capping, and fraud prevention in accordance with your consent choices and Android privacy settings.
* **Exact Alarms (`SCHEDULE_EXACT_ALARM`):** Used to fire scheduled reminders, snoozes, and Work Period deadlines accurately on time (including Doze-resilient alarm clock scheduling for due-now alerts).
* **Notifications (`POST_NOTIFICATIONS`):** Used to show task alerts, Work Period reminders, and Activity Mode check-in prompts on Android 13+.
* **Promoted Ongoing Notifications (`POST_PROMOTED_NOTIFICATIONS`):** On Android 16+ devices that support live updates, allows an active Activity Mode countdown timer to appear as a compact ongoing status-bar chip while you use other apps.
* **Full-Screen Alerts (`USE_FULL_SCREEN_INTENT`):** Used exclusively for Important **due-now** reminders so Mission Mode can wake the lock screen when a critical task is due. Advance warnings (7-day and 24-hour reminders) use standard notifications.
* **Vibration & Wake Lock (`VIBRATE`, `WAKE_LOCK`):** Used for alarm haptics and keeping the screen awake briefly during an active Mission Mode alarm.
* **Boot & Time Sync (`RECEIVE_BOOT_COMPLETED`):** Used to automatically restore active reminders and alarm schedules after a device restart, app update, clock change, or time zone change.

> **Note on Background Battery Settings:** Tsk.R does **not** request the `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission. Users who want extra reliability on aggressive battery-saving devices can optionally open Tsk.R's App Info page via the in-app guide in **Settings → Staying on Track**.

---

### 4. Home-Screen Widgets
Tsk.R provides two Jetpack Glance home-screen widgets: **Tsk.R Dashboard** and **Loose Ends**. Both read directly from the App's local database on your device. The **Loose Ends** widget includes an optional privacy toggle (eye icon) to hide captured task titles on your home screen.

---

### 5. Third-Party Services & Advertising
* **Google Mobile Ads (AdMob) & User Messaging Platform (UMP):** Tsk.R displays compact, clearly labeled *"Sponsored"* native ads using the Google Mobile Ads SDK (`play-services-ads`) and manages consent using Google's UMP SDK (`user-messaging-platform`). Google may collect or process advertising identifiers, IP address, device/OS information, and diagnostic/ad interaction data as described in [Google's Privacy Policy](https://policies.google.com/privacy) and [How Google uses information from sites or apps that use our services](https://policies.google.com/technologies/partner-sites).
  * **Your task titles, notes, plans, Work Periods, Loose Ends, and Insights are never shared with AdMob or any advertiser.**
* **Google Play In-App Updates & In-App Reviews:** Tsk.R uses official Google Play Core APIs to notify you when a newer version is available and to optionally display Google Play's in-app review prompt. Tsk.R does not collect or store any review text or personal account details from these APIs.
* **Managing Privacy Choices:** Users in applicable regions (such as the EEA, UK, and Switzerland) can review, change, or withdraw advertising consent at any time inside the App under **Settings → About & Extras → Privacy Choices**. You can also reset or delete your Android Advertising ID at any time in your device's **Settings → Privacy → Ads**.

---

### 6. Data Retention & Deletion
Because Tsk.R stores your productivity data locally on your device:
* You can edit or delete individual tasks, Loose Ends, Work Periods, and Plans directly inside the App at any time.
* You can remove all local App data by clearing Tsk.R's storage in Android **Settings → Apps → Tsk.R → Storage & cache → Clear storage**, or by uninstalling the App.
* Any local backup archive you exported remains under your control until you delete it from your chosen folder or cloud drive.

---

### 7. Children's Privacy
Tsk.R does not knowingly collect personal information from children under the age of 13. The App is a general productivity tool intended for users aged 13 and older. If you believe a child has provided personal information to us, please contact us so we can address it.

---

### 8. Open-Source Notices
Tsk.R bundles the **Outfit** variable font for the Activity Mode countdown timer under the SIL Open Font License 1.1. The full license text is included inside the application package (`assets/licenses/OFL-Outfit.txt`).

---

### 9. Changes to This Privacy Policy
We may update this Privacy Policy as Tsk.R evolves. Updates will be posted on this page with a revised **Effective Date**.

---

### 10. Contact Us
If you have any questions, feedback, or privacy inquiries regarding Tsk.R: Procrastinateless, please contact:

**Developer:** Brixavier
**Email:** [brixavier03@gmail.com](mailto:brixavier03@gmail.com)
