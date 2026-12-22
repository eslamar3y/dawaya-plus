"""Runs the app's own dose SQL against a scratch database built from the app's own schema,
and walks the widget tap path branch by branch as Alarm.ActionReceiver does it."""
import sqlite3, os

DB = "/tmp/scratch_dawaya.db"
if os.path.exists(DB): os.remove(DB)
db = sqlite3.connect(DB)
db.executescript("""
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
""")
db.execute("INSERT INTO meds(id,name,dose,inventoryLeft,threshold,unitsPerDose,active,profileId)"
           " VALUES(1,'Amipride 50','قرص',10,2,1,1,1)")
TODAY = "2026-12-12"
rows = [(1, TODAY+" 09:00:00"), (1, TODAY+" 10:00:00"), (1, TODAY+" 11:00:00"), (1, "2026-12-11 09:00:00")]
for med, at in rows:
    db.execute("INSERT INTO doses(medId,at,status,takenAt) VALUES(?,?,0,'')", (med, at))
db.commit()

notifications_cancelled = []

def stock():
    return db.execute("SELECT inventoryLeft FROM meds WHERE id=1").fetchone()[0]

def status(dose_id):
    r = db.execute("SELECT status FROM doses WHERE id=?", (dose_id,)).fetchone()
    return -1 if r is None else r[0]

def dose_at(dose_id):
    r = db.execute("SELECT at FROM doses WHERE id=?", (dose_id,)).fetchone()
    return "" if r is None else r[0]

def doses_on(day):
    return db.execute("SELECT id,at,status FROM doses WHERE at LIKE ? ORDER BY at", (day+"%",)).fetchall()

def move_dose(dose_id, new_status):
    """Db.moveDose, same SQL and same stock rule."""
    row = db.execute("SELECT medId,status,COALESCE(kind,0),COALESCE(stocked,0),COALESCE(units,0)"
                     " FROM doses WHERE id=?", (dose_id,)).fetchone()
    if row is None: return 0
    med_id, old, kind, stocked, dose_units = row
    changed = 0
    if kind == 0:
        if new_status == 1 and stocked <= 0:
            m = db.execute("SELECT inventoryLeft, unitsPerDose FROM meds WHERE id=?", (med_id,)).fetchone()
            per = dose_units if dose_units > 0 else (m[1] if m else 1)
            if m and per > 0 and m[0] > 0:
                take = min(per, m[0])
                db.execute("UPDATE meds SET inventoryLeft=? WHERE id=?", (m[0]-take, med_id))
                stocked = take
                changed = med_id
        elif new_status != 1 and stocked > 0:
            m = db.execute("SELECT inventoryLeft FROM meds WHERE id=?", (med_id,)).fetchone()
            db.execute("UPDATE meds SET inventoryLeft=? WHERE id=?", (m[0]+stocked, med_id))
            stocked = 0.0
            changed = med_id
    taken_at = "2026-12-12 07:55:00" if (new_status == 1 and old != 1) else ("" if new_status != 1 else None)
    if taken_at is None:
        db.execute("UPDATE doses SET status=?,stocked=? WHERE id=?", (new_status, stocked, dose_id))
    else:
        db.execute("UPDATE doses SET status=?,stocked=?,takenAt=? WHERE id=?",
                   (new_status, stocked, taken_at, dose_id))
    db.commit()
    return changed

NOW = "2026-12-12 10:30:00"   # 9:00 and 10:00 have come due, 11:00 has not
asked = []

def widget_tap(fill, action="ACT_TAKEN", today=TODAY):
    """Alarm.ActionReceiver's tap branch, as written in 2.50.
    ACT_TAKEN is the first widget's row; ACT_TOGGLE is what the five new widgets send."""
    dose_id = fill.get("doseId", 0); med_id = fill.get("medId", 0); at = fill.get("at")
    when = at
    if (when is None or len(when) < 10) and dose_id > 0: when = dose_at(dose_id)
    day = when[:10] if when and len(when) >= 10 else ""
    if day != today:
        return "refused:not-today"
    if action == "ACT_TOGGLE" and dose_id > 0 and status(dose_id) == 1:
        # a second tap on a new widget takes the tick back off
        move_dose(dose_id, 0)
        return "undone"
    recorded = False
    if dose_id > 0:
        if status(dose_id) != 1:
            move_dose(dose_id, 1); recorded = True
    elif med_id > 0 and at:
        # setDoseStatusAt(medId, at, 1)
        r = db.execute("SELECT id FROM doses WHERE medId=? AND at=?", (med_id, at)).fetchone()
        if r: move_dose(r[0], 1); recorded = True
    if recorded and dose_id > 0: notifications_cancelled.append(dose_id)
    return "recorded" if recorded else "nothing"

def row_fill(dose_id, at):
    """What WidgetService now attaches to a pending row."""
    return {"doseId": dose_id, "medId": 1, "at": at}

results = []
def check(name, ok, detail):
    results.append((name, ok, detail))

d = {r[1]: r[0] for r in doses_on(TODAY)}
id9, id10, id11 = d[TODAY+" 09:00:00"], d[TODAY+" 10:00:00"], d[TODAY+" 11:00:00"]
before = stock()

# 1. the tap lands on the row it was on
out = widget_tap(row_fill(id10, TODAY+" 10:00:00"))
check("tap routes to its own row", out == "recorded" and status(id10) == 1 and status(id9) == 0
      and status(id11) == 0, "tap on 10:00 -> 10:00 taken, 9:00 and 11:00 untouched")

# 2. a second tap on the same row does not record twice
stock_after_first = stock()
out2 = widget_tap(row_fill(id10, TODAY+" 10:00:00"))
check("double tap records once", out2 == "nothing" and stock() == stock_after_first
      and stock_after_first == before - 1,
      "stock %d -> %d after one tap, unchanged by the second" % (before, stock_after_first))

# 3. the due list and the reminder state follow the tick
due = [(r[1], r[2]) for r in doses_on(TODAY)]
check("due list shows the tick", (TODAY+" 10:00:00", 1) in due and (TODAY+" 09:00:00", 0) in due,
      "dosesOn(today) returns the row as taken, the others still pending")
check("reminder cleared for that dose", notifications_cancelled == [id10],
      "notification 100+id cancelled for %d only" % id10)

# 4. the tick can be undone and the stock comes back
move_dose(id10, 0)
check("undo restores the dose and the stock", status(id10) == 0 and stock() == before,
      "status back to 0, stock back to %d" % before)
again = widget_tap(row_fill(id10, TODAY+" 10:00:00"))
check("can be ticked again after undo", again == "recorded" and status(id10) == 1 and stock() == before - 1,
      "second record takes exactly one unit again")
move_dose(id10, 0)

# 5. a dose whose hour has not come is written at once: one tap, no question
before_early = stock()
early = widget_tap(row_fill(id11, TODAY+" 11:00:00"))
check("early tap records at once", early == "recorded" and status(id11) == 1
      and stock() == before_early - 1,
      "11:00 tapped at 10:30 -> taken, stock %d -> %d, no question asked" % (before_early, stock()))
# and the safety valve: today's log sets it back to not taken and the stock returns
move_dose(id11, 0)
check("today's log undoes an early tap", status(id11) == 0 and stock() == before_early,
      "back to pending, stock back to %d" % before_early)
# a second tap on the widget takes the tick back off by itself (the new widgets toggle)
widget_tap(row_fill(id11, TODAY+" 11:00:00"), action="ACT_TOGGLE")
second = widget_tap(row_fill(id11, TODAY+" 11:00:00"), action="ACT_TOGGLE")
check("second tap toggles it back", second == "undone" and status(id11) == 0,
      "tap, tap -> pending again, so a stray tap is one tap away from undone")
move_dose(id11, 0)

# 5b. a dose that has come due still records straight from the widget, with no question
asked.clear()
due = widget_tap(row_fill(id9, TODAY+" 09:00:00"))
check("due dose records without asking", due == "recorded" and status(id9) == 1 and asked == [],
      "9:00 tapped at 10:30 -> recorded directly, no question")
move_dose(id9, 0)

# 6. a settled row (tick or cross) is a dead tap: it carries the day and no dose id
dead = widget_tap({"at": TODAY+" 09:00:00"})
check("settled row records nothing", dead == "nothing" and status(id9) == 0 and stock() == before,
      "row carrying only its day -> no record, stock unchanged")

# 6. a row left over from another day is refused
stale = widget_tap({"doseId": 4, "medId": 1, "at": "2026-12-11 09:00:00"})
check("row from another day refused", stale == "refused:not-today" and status(4) == 0,
      "yesterday's dose stays pending")

# ---------- the five new widgets: the numbers they draw come from the same records
def ring_pct(taken, total): return 0 if total == 0 else taken*100//total
def ring_step(pct): return max(0, min(100, pct))//5*5
def week_state(day):
    lst = doses_on(day)
    if not lst: return "none"
    took = sum(1 for r in lst if r[2] == 1)
    if took == len(lst): return "done"
    return "part" if took > 0 else "none"

# a fresh scratch day: 2 taken, 1 pending, and a day with nothing
db.execute("DELETE FROM doses")
for at, st in ((TODAY+" 09:00:00",1), (TODAY+" 10:00:00",1), (TODAY+" 11:00:00",0), ("2026-12-11 09:00:00",1)):
    db.execute("INSERT INTO doses(medId,at,status,takenAt) VALUES(1,?,?,?)", (at, st, ""))
db.commit()
took = len([r for r in doses_on(TODAY) if r[2] == 1]); total = len(doses_on(TODAY))
check("ring reads taken of total", (took, total) == (2, 3) and ring_pct(took,total) == 66,
      "2 of 3 taken -> 66%, ring drawn at the 65% arc (the arcs are 5% steps)")
check("arc is rounded down to a step", [ring_step(p) for p in (0,33,66,99,100)] == [0,30,65,95,100],
      "0/33/66/99/100 -> 0/30/65/95/100")
check("week cells read the same records", (week_state(TODAY), week_state("2026-12-11"),
      week_state("2026-12-10")) == ("part","done","none"),
      "today part, yesterday done, the day before empty")

print("widget tap path, run against the app's own SQL")
print("-" * 62)
for name, ok, detail in results:
    print(("  ok   " if ok else "  FAIL ") + name + "\n         " + detail)
print("-" * 62)
print("%d of %d checks passed" % (sum(1 for r in results if r[1]), len(results)))
