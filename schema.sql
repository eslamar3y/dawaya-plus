CREATE TABLE meds(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, dose TEXT, mode INTEGER,
 everyHours INTEGER, weekdays INTEGER, startDate TEXT, durationDays INTEGER, endDate TEXT,
 inventoryLeft INTEGER, threshold INTEGER, doctorId INTEGER, notes TEXT, active INTEGER,
 trackFrom TEXT, pausedUntil TEXT, packStrips INTEGER, packTabs INTEGER, kind INTEGER DEFAULT 0,
 useFor TEXT, unit TEXT, asNeeded INTEGER DEFAULT 0, maxPerDay INTEGER DEFAULT 0,
 unitsPerDose REAL DEFAULT 1, doseUnclear INTEGER DEFAULT 0, favourite INTEGER DEFAULT 0,
 missedWindowMin INTEGER DEFAULT 120, food INTEGER DEFAULT 0, minGapMin INTEGER DEFAULT 0,
 expiry TEXT, openedAt TEXT, everyDays INTEGER DEFAULT 1, taperPlan TEXT,
 stopWhenEmpty INTEGER DEFAULT 0, stockTracked INTEGER DEFAULT 0, priceBox REAL DEFAULT 0,
 profileId INTEGER DEFAULT 1);
CREATE TABLE doses(id INTEGER PRIMARY KEY AUTOINCREMENT, medId INTEGER, at TEXT, status INTEGER,
 takenAt TEXT, bulkMarked INTEGER DEFAULT 0, prevStatus INTEGER DEFAULT 0, versionId INTEGER DEFAULT 0,
 kind INTEGER DEFAULT 0, stocked REAL DEFAULT 0, units REAL DEFAULT 0, UNIQUE(medId, at));
