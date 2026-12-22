# Dawaya - outside review backlog (record only, nothing approved)

Status: reference notes. Do not build any of this until main says so.
Source: user pasted an outside review; priorities relayed by main 2026-12-10 01:19 EET.
App at time of note: 2.14 / versionCode 27.

## His stated readiness read
- Idea completeness 9/10.
- Real-world readiness 6/10.
- The gap: backup, alarm reliability, transactional data integrity.

## Priorities as given

### P0
- Encrypted backup and restore.
- Real-device testing of alarms: after reboot, after a time change, with battery
  optimisation on, and after the app is killed.

### P1
- Treatment calendar: monthly adherence view, tap a day for that day's detail.
- Predicted run-out date from actual consumption, not from the schedule alone.
- Caregiver mode: a second person's medicines on the same phone.

### P2
- On-device OCR of prescriptions, always with user confirmation before anything is saved.
- Symptom tracking with severity 1-5 and a chart.
- Travel kit: trip length in, required quantity per medicine, flag shortfalls.

### P3
- Adherence achievements (7 days, 30 days without a missed dose), non-judgemental tone.

### Smaller items
Blood pressure log, blood sugar log, weight log, favourite medicines, prescription
renewal reminder, PDF export, multiple profiles, voice search, travel mode that
temporarily shifts reminder times, emergency screen.

## Explicitly out of scope without a trustworthy medical source
Drug interaction warnings. Dose suggestions. Symptom diagnosis.
OCR output must always be confirmed by the user.

## Draft order of work (drafted, NOT sent, hold until asked)
1. Encrypted backup and restore.
   - Backup.java already does a full JSON export and import (meds, times, versions,
     doses, doctors, symptoms, photos). No screen uses it today.
   - Needs: a screen in المزيد, a file picker (SAF), a passphrase, AES-GCM with
     PBKDF2, and a hard confirmation before an import replaces everything.
   - DB: no schema change. Add a format version field to the JSON.
2. Alarm reliability.
   - Exact alarms on 12+ need SCHEDULE_EXACT_ALARM / USE_EXACT_ALARM; BOOT_COMPLETED
     receiver already exists; add ACTION_TIME_CHANGED and ACTION_TIMEZONE_CHANGED;
     offer a battery optimisation exemption; WorkManager as a fallback path.
   - DB: no schema change.
3. Treatment calendar.
   - Reads doses by month; doses.at is already indexed. New screen only.
4. Predicted run-out date.
   - Computed from taken scheduled doses over the last N days against inventoryLeft,
     falling back to the schedule when there is not enough history.
   - DB: no schema change; cache on the med row if it turns out to be slow.
5. Symptom severity 1-5 and a chart.
   - DB: symptoms gains severity INTEGER DEFAULT 0 and a kind column.
6. Travel kit.
   - Computed from the schedule and inventory; needs a small trips table only if the
     trip is saved.
7. OCR with confirmation.
   - Needs an offline OCR dependency; photos gains ocrText; the confirm step is the
     only path that writes anything.
8. Caregiver mode / multiple profiles.
   - The biggest change: either a profileId on meds, times, versions, doses, doctors,
     symptoms, photos, or a database per profile. Do this last, behind a migration.
9. Achievements.
   - Computed from doses; add a small awarded table so a badge is not re-awarded.
10. Readings (BP, sugar, weight).
    - One new table: readings(kind, at, value1, value2, note).

## Notes for whoever picks this up
- Every stock change already goes through moveDose / removeAsNeeded with the stocked
  flag. Any new feature that touches stock must use the same path.
- As-needed doses (kind=1) are excluded from adherence everywhere. Keep that rule.
- The lock state is decided from stored mode plus stored leave time, not from a fresh
  process. Any new entry point (widget, notification, backup import) must call the
  same gate.
