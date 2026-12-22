"""Every widget, in each of the four states he named, decided from the app's own records.

This is a port of the branch logic in Widgets.java, run against a scratch database built from
the app's schema. It shows what each card puts on each view in each state, which is the thing
that has to hold in the code. It does not render anything.
"""
import sqlite3, os, sys

DB = "/tmp/states.db"
if os.path.exists(DB): os.remove(DB)
db = sqlite3.connect(DB)
db.executescript(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'schema.sql')).read())
db.execute("INSERT INTO meds(id,name,dose,inventoryLeft,threshold,unitsPerDose,active,profileId)"
           " VALUES(1,'Amipride 50','قرص',20,2,1,1,1)")
db.commit()

TODAY = "2026-12-13"

def reset(doses):
    db.execute("DELETE FROM doses")
    for at, st in doses:
        db.execute("INSERT INTO doses(medId,at,status,takenAt) VALUES(1,?,?,?)",
                   (TODAY + " " + at, st, "t" if st == 1 else ""))
    db.commit()

def doses_on(day):
    return db.execute("SELECT id,at,status,medId FROM doses WHERE at LIKE ? ORDER BY at",
                      (day + "%",)).fetchall()

def hm(at): return at[11:16].lstrip("0") if at[11:13] != "00" else at[11:16]
def ampm(at): return "ص" if int(at[11:13]) < 12 else "م"
def dayword(at): return "النهاردة"

# ---------- 1 · الجرعة الجاية (ported from Widgets.next)
def w1():
    today = doses_on(TODAY)
    nextd, taken = None, []
    for d in today:
        if d[2] == 1: taken.append(d)
        elif nextd is None and d[2] == 0: nextd = d
    out = {}
    if nextd:
        out["timerow"] = "VISIBLE"; out["empty"] = "GONE"; out["med"] = "VISIBLE"
        out["time"] = hm(nextd[1]); out["ampm"] = ampm(nextd[1]); out["day"] = dayword(nextd[1])
        out["medText"] = "Amipride 50"
    else:
        out["timerow"] = "GONE"; out["empty"] = "VISIBLE"; out["med"] = "GONE"
        out["emptyText"] = "خلصت جرعات النهاردة" if taken else "مفيش جرعات النهارده"
    shown = taken[-3:]
    out["side"] = "GONE" if not shown else "VISIBLE"
    out["sideRows"] = [hm(d[1]) + " " + ampm(d[1]) for d in shown]
    out["chip"] = ("لسه مفيش جرعة اتاخدت" if not taken
                   else "خلصت %d %s النهارده" % (len(taken), "جرعة" if len(taken) == 1 else "جرعات"))
    return out

# ---------- 2 · دايرة الالتزام
def w2():
    today = doses_on(TODAY); total = len(today)
    done = sum(1 for d in today if d[2] == 1)
    pct = 0 if total == 0 else done * 100 // total
    return {"pct": "—" if total == 0 else str(pct), "sign": "INVISIBLE" if total == 0 else "VISIBLE",
            "line": "مفيش جرعات متسجلة النهارده" if total == 0
                    else "%d من %d %s اتاخدت" % (done, total, "جرعة" if total == 1 else "جرعات"),
            "ring": "ring_%03d" % (max(0, min(100, pct)) // 5 * 5),
            "mark": "VISIBLE" if total and pct == 100 else "INVISIBLE"}

# ---------- 3 · خط زمن اليوم
def w3():
    today = doses_on(TODAY); done = sum(1 for d in today if d[2] == 1)
    start = 0
    if len(today) > 4:
        first = next((i for i, d in enumerate(today) if d[2] == 0), 0)
        start = max(0, min(first - 1, len(today) - 4))
    slots = []
    for i in range(4):
        if start + i < len(today):
            d = today[start + i]
            slots.append({"name": "Amipride 50", "time": hm(d[1]) + " " + ampm(d[1]),
                          "dot": "w_dot_on" if d[2] == 1 else ("w_dot_missed" if d[2] in (2, 3) else "w_dot_off")})
        else:
            slots.append(None)
    return {"row": "GONE" if not today else "VISIBLE", "empty": "VISIBLE" if not today else "GONE",
            "count": "%d من %d" % (done, len(today)), "slots": slots, "start": start}

# ---------- 4 · شريط التزام الأسبوع
def w4():
    today = doses_on(TODAY); done = sum(1 for d in today if d[2] == 1)
    days, walk = [], TODAY
    # seven days ending today
    import datetime
    base = datetime.date(2026, 12, 13)
    for i in range(6, -1, -1):
        days.append((base - datetime.timedelta(days=i)).isoformat())
    cells, anydata, allgood = [], False, True
    for day in days:
        lst = doses_on(day); took = sum(1 for d in lst if d[2] == 1)
        complete = bool(lst) and took == len(lst)
        if lst: anydata = True
        if lst and not complete: allgood = False
        cells.append("done" if complete else ("part" if took else ("none" if not lst else "miss")))
    return {"count": "%d من %d" % (done, len(today)), "cells": cells,
            "state": ("مفيش جرعات الأسبوع ده" if not anydata else
                      ("كل الجرعات في معادها" if allgood else "فيه أيام ناقصة"))}

# ---------- 5 · جرعة واحدة
def w5():
    today = doses_on(TODAY); done = sum(1 for d in today if d[2] == 1)
    current, after = None, None
    for d in today:
        if d[2] == 0:
            if current is None: current = d
            elif after is None: after = d
    if current is None and today: current = today[-1]
    out = {"count": "%d من %d" % (done, len(today))}
    if current is None:
        out.update({"name": "مفيش جرعات النهارده", "time": "(hidden)", "state": "(hidden)",
                    "dot": "w_dot_big_off"})
    else:
        out.update({"name": "Amipride 50", "time": hm(current[1]) + " " + ampm(current[1]),
                    "state": ("اتاخدت" if current[2] == 1 else ("فاتت" if current[2] in (2, 3) else "مستنية")),
                    "dot": "w_dot_big" if current[2] == 1 else "w_dot_big_off"})
    left = len(today) - done
    out["rest"] = "الباقي النهارده: مفيش" if left == 0 else "الباقي النهارده: %d %s" % (left, "جرعة" if left == 1 else "جرعات")
    out["next"] = "الجاية: مفيش" if after is None else "الجاية: Amipride 50 " + hm(after[1]) + " " + ampm(after[1])
    return out

STATES = {
    "no doses at all": [],
    "one dose coming": [("21:00:00", 0)],
    "some taken, one coming": [("09:00:00", 1), ("14:00:00", 1), ("21:00:00", 0)],
    "every dose taken": [("09:00:00", 1), ("14:00:00", 1), ("21:00:00", 1)],
    "many doses (8)": [("07:00:00", 1), ("09:00:00", 1), ("11:00:00", 1), ("13:00:00", 1),
                       ("15:00:00", 0), ("17:00:00", 0), ("19:00:00", 0), ("21:00:00", 0)],
}
fails = 0
for label, doses in STATES.items():
    reset(doses)
    print("=" * 78)
    print("STATE: %s  (%d doses today)" % (label, len(doses)))
    print("=" * 78)
    for name, fn in (("1 الجرعة الجاية", w1), ("2 دايرة الالتزام", w2), ("3 خط زمن اليوم", w3),
                     ("4 شريط الأسبوع", w4), ("5 جرعة واحدة", w5)):
        out = fn()
        print("  %-16s %s" % (name, out))
        # every state must produce a decision for every dynamic field, never an empty one
        for k, v in out.items():
            if v is None or v == "":
                print("      !! %s left unset in this state" % k); fails += 1
    print()
print("%d unset fields across all states" % fails)
sys.exit(1 if fails else 0)
