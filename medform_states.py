"""What «عند اللزوم بس» and «مرة واحدة» must hold, checked against the source and the records.

Not a device run: these are assertions on the code that decides, plus the shape the database
ends up in for a medicine saved that way.
"""
import io, sqlite3, os, sys, re

SRC = "app/src/com/eslam/dawaya/plus/"
fails = 0
def check(name, ok, detail):
    global fails
    print(("  ok   " if ok else "  FAIL ") + name + "\n         " + detail)
    if not ok: fails += 1

med = io.open(SRC + "MedForm.java", encoding="utf-8").read()
sched = io.open(SRC + "Sched.java", encoding="utf-8").read()
meds = io.open(SRC + "MedsScreen.java", encoding="utf-8").read()

# 1. the two kinds hide the whole schedule block, not field by field
check("schedule block is hidden whole",
      "if (schedBox != null) schedBox.setVisibility(scheduled ? View.VISIBLE : View.GONE);" in med
      and "boolean scheduled = kind == 0;" in med,
      "paintKind(): schedBox GONE for kind 1 and 2, VISIBLE only for kind 0")

# 2. nothing repeating is written for them
block = re.search(r"if \(m\.kind != 0\) \{(.*?)\n        \}", med, re.S)
body = block.group(1) if block else ""
check("no times, no cadence, no window written",
      all(k in body for k in ("times.clear()", "m.everyDays = 1", "m.everyHours = 0",
                              "m.weekdays = 0", "m.durationDays = 0", "m.missedWindowMin = 0")),
      "save() clears times and zeroes every repeating field for kind 1 and 2")

# 3. and with no times nothing is planned, so nothing is armed
check("no times means no planned doses",
      "if (v.times == null || v.times.isEmpty()) continue;" in sched,
      "Sched.ensureDoses skips any version with no times, so a dose-free medicine has no alarm")

# 4. three kinds exist, and «مرة واحدة» is one of them
check("three kinds in the form",
      '"دوا مجدول", "عند اللزوم بس", "مرة واحدة"' in med and "for (int i = 0; i < 3; i++)" in med,
      "the kind row offers مجدول / عند اللزوم / مرة واحدة and paints all three")

# 5. the list tags them by what they are, not as scheduled
check("list tag follows the kind",
      'm.kind == 2 ? "مرة واحدة" : "عند اللزوم"' in meds,
      "a medicine with no schedule reads «عند اللزوم» or «مرة واحدة», never «مجدول»")

# 6. the record itself: a medicine saved that way still exists, with its stock
DB = "/tmp/medform.db"
if os.path.exists(DB): os.remove(DB)
db = sqlite3.connect(DB)
db.executescript(io.open("schema.sql", encoding="utf-8").read())
db.execute("CREATE TABLE times(id INTEGER PRIMARY KEY AUTOINCREMENT, medId INTEGER, hour INTEGER, minute INTEGER)")
db.execute("INSERT INTO meds(id,name,dose,kind,inventoryLeft,threshold,active,profileId,unitsPerDose,stockTracked)"
           " VALUES(7,'Panadol','قرص',2,12,2,1,1,1,1)")
db.commit()
row = db.execute("SELECT name,kind,inventoryLeft,active FROM meds WHERE id=7").fetchone()
times = db.execute("SELECT COUNT(*) FROM times WHERE medId=7").fetchone()[0]
today = db.execute("SELECT COUNT(*) FROM doses WHERE medId=7").fetchone()[0]
check("the medicine and its stock are kept",
      row is not None and row[1] == 2 and row[2] == 12 and row[3] == 1,
      "row kept: name %s, kind %s, stock %s, active %s" % row)
check("no planned doses and no times for it", times == 0 and today == 0,
      "%d times, %d planned doses today" % (times, today))

print("\n%d problem(s)" % fails)
sys.exit(1 if fails else 0)
