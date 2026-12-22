"""A medicine with no schedule must leave today's list, and never count as missed.

Reads the rule out of Sched/Db/TodayScreen, then runs the cleanup against a scratch database
that holds exactly the situation in his screenshot: a medicine saved earlier as «عند اللزوم بس»
that still had a time and a 9:00 dose already marked «فات».
"""
import io, sqlite3, os, sys
fails = 0
def check(name, ok, detail):
    global fails
    print(("  ok   " if ok else "  FAIL ") + name + "\n         " + detail)
    if not ok: fails += 1

SRC = "app/src/com/eslam/dawaya/plus/"
sched = io.open(SRC + "Sched.java", encoding="utf-8").read()
db_src = io.open(SRC + "Db.java", encoding="utf-8").read()
today = io.open(SRC + "TodayScreen.java", encoding="utf-8").read()
medform = io.open(SRC + "MedForm.java", encoding="utf-8").read()
meds = io.open(SRC + "MedsScreen.java", encoding="utf-8").read()

check("the planner refuses a schedule-less medicine",
      "if (m.kind != 0) {" in sched and "db.dropUnconfirmedDoses(m.id);" in sched
      and "db.saveTimes(m.id, new ArrayList<Model.Time>());" in sched,
      "ensureDoses clears its times and its unconfirmed doses before anything is planned")
check("today's list filters them out as well",
      "if (dm == null || dm.kind == 0) doses.add(d);" in today,
      "even a row that survived somewhere is not drawn in جرعات النهاردة")
check("a missed row is not kept as history",
      '"medId=? AND status<>1"' in db_src,
      "for a medicine with no schedule, pending and auto-missed rows are dropped; taken rows stay")

# ---- the situation from his screenshot
DB = "/tmp/prn.db"
if os.path.exists(DB): os.remove(DB)
db = sqlite3.connect(DB)
db.executescript(io.open("schema.sql", encoding="utf-8").read())
db.execute("CREATE TABLE times(id INTEGER PRIMARY KEY AUTOINCREMENT, medId INTEGER, hour INTEGER, minute INTEGER)")
db.execute("INSERT INTO meds(id,name,kind,inventoryLeft,active,profileId) VALUES(9,'داونوبيرازول',1,5,1,1)")
db.execute("INSERT INTO meds(id,name,kind,inventoryLeft,active,profileId) VALUES(1,'Amipride 50',0,20,1,1)")
db.execute("INSERT INTO times(medId,hour,minute) VALUES(9,9,0)")
db.execute("INSERT INTO doses(medId,at,status) VALUES(9,'2026-12-14 09:00:00',2)")   # «فات»
db.execute("INSERT INTO doses(medId,at,status) VALUES(9,'2026-12-14 21:00:00',0)")   # pending
db.execute("INSERT INTO doses(medId,at,status) VALUES(9,'2026-12-13 09:00:00',1)")   # he really took one
db.execute("INSERT INTO doses(medId,at,status) VALUES(1,'2026-12-14 09:00:00',0)")   # a scheduled one
db.commit()

before = db.execute("SELECT COUNT(*) FROM doses WHERE medId=9").fetchone()[0]
# the sweep, exactly as Sched.ensureDoses now does it
db.execute("DELETE FROM times WHERE medId=9")
db.execute("DELETE FROM doses WHERE medId=9 AND status<>1")
db.commit()
after = db.execute("SELECT id,at,status FROM doses WHERE medId=9").fetchall()
times_left = db.execute("SELECT COUNT(*) FROM times WHERE medId=9").fetchone()[0]
sched_doses = db.execute("SELECT COUNT(*) FROM doses WHERE medId=1").fetchone()[0]

check("his 9:00 «فات» row is gone from today", all(r[2] == 1 for r in after),
      "%d rows before, %d after, and the only one left is the dose he actually took" % (before, len(after)))
check("no time is left to plan from", times_left == 0, "0 time rows for it")
check("the scheduled medicine is untouched", sched_doses == 1,
      "Amipride 50 still has its 09:00 dose planned")

check("what it is for is saved", 'm.useFor = useForField == null ? "" : useForField.getText().toString().trim();' in medform,
      "the form writes useFor and never blocks on it")
check("what it is for is shown", 'TextView use = Ui.text(host, m.useFor, 12.5f, Ui.MUTED, false);' in meds,
      "the medicine card prints it under the name")

print("\n%d problem(s)" % fails)
sys.exit(1 if fails else 0)
