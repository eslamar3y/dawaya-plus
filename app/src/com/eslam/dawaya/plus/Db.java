package com.eslam.dawaya.plus;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class Db extends SQLiteOpenHelper {

    private static Db instance;
    private final Context ctx;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) {
        super(c, "dawaya.db", null, 14);
        ctx = c;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE meds(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, dose TEXT,"
                + " mode INTEGER, everyHours INTEGER, weekdays INTEGER, startDate TEXT,"
                + " durationDays INTEGER, endDate TEXT, inventoryLeft INTEGER, threshold INTEGER,"
                + " doctorId INTEGER, notes TEXT, active INTEGER, trackFrom TEXT, pausedUntil TEXT,"
                + " packStrips INTEGER, packTabs INTEGER, kind INTEGER DEFAULT 0, useFor TEXT,"
                + " unit TEXT, asNeeded INTEGER DEFAULT 0, maxPerDay INTEGER DEFAULT 0,"
                + " unitsPerDose REAL DEFAULT 1, doseUnclear INTEGER DEFAULT 0,"
                + " favourite INTEGER DEFAULT 0, missedWindowMin INTEGER DEFAULT 120,"
                + " food INTEGER DEFAULT 0, minGapMin INTEGER DEFAULT 0, expiry TEXT,"
                + " openedAt TEXT, everyDays INTEGER DEFAULT 1, taperPlan TEXT,"
                + " stopWhenEmpty INTEGER DEFAULT 0, stockTracked INTEGER DEFAULT 0, priceBox REAL DEFAULT 0,"
                + " profileId INTEGER DEFAULT 1)");
        db.execSQL("CREATE TABLE profiles(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, createdAt TEXT)");
        db.execSQL("CREATE TABLE times(id INTEGER PRIMARY KEY AUTOINCREMENT, medId INTEGER, hour INTEGER, minute INTEGER)");
        db.execSQL("CREATE TABLE doses(id INTEGER PRIMARY KEY AUTOINCREMENT, medId INTEGER, at TEXT,"
                + " status INTEGER, takenAt TEXT, bulkMarked INTEGER DEFAULT 0, prevStatus INTEGER DEFAULT 0,"
                + " versionId INTEGER DEFAULT 0, kind INTEGER DEFAULT 0, stocked REAL DEFAULT 0, units REAL DEFAULT 0,"
                + " UNIQUE(medId, at))");
        db.execSQL("CREATE TABLE doctors(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, specialty TEXT,"
                + " phone TEXT, lastVisit TEXT, nextVisit TEXT, notes TEXT, profileId INTEGER DEFAULT 1)");
        db.execSQL("CREATE TABLE symptoms(id INTEGER PRIMARY KEY AUTOINCREMENT, at TEXT, text TEXT,"
                + " severity INTEGER DEFAULT 0, profileId INTEGER DEFAULT 1)");
        db.execSQL("CREATE TABLE photos(id INTEGER PRIMARY KEY AUTOINCREMENT, at TEXT, path TEXT,"
                + " label TEXT, profileId INTEGER DEFAULT 1)");
        db.execSQL("CREATE INDEX idx_doses_at ON doses(at)");
        createMessageTables(db);
        createPurchaseTables(db);
        createVersionTables(db);
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        try {
            ensureColumns(db);
            repair(db);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Whatever state the file came from, the screens must never be able to hide a row: there is
     * always at least one profile, and every record belongs to one that exists.
     */
    /** A database file from any older build must never be able to crash a save. */
    private static void ensureColumns(SQLiteDatabase db) {
        try { db.execSQL("ALTER TABLE meds ADD COLUMN stopWhenEmpty INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
        try { db.execSQL("ALTER TABLE meds ADD COLUMN stockTracked INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
        // A file whose version number says otherwise still gets the message tables.
        try { createMessageTables(db); } catch (Throwable ignored) {}
        try { db.execSQL("ALTER TABLE meds ADD COLUMN priceBox REAL DEFAULT 0"); } catch (Throwable ignored) {}
        try { createPurchaseTables(db); } catch (Throwable ignored) {}
    }

    /** True when the table really has that column, so a write can never target a missing one. */
    public static boolean hasColumn(SQLiteDatabase db, String table, String col) {
        Cursor c = null;
        try {
            c = db.rawQuery("PRAGMA table_info(" + table + ")", null);
            while (c.moveToNext()) {
                int ni = c.getColumnIndex("name");
                if (ni >= 0 && col.equals(c.getString(ni))) return true;
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return false;
    }

    private static void repair(SQLiteDatabase db) {
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM profiles", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        if (n == 0) {
            ContentValues pv = new ContentValues();
            pv.put("id", 1);
            pv.put("name", "أنا");
            pv.put("createdAt", Sched.nowStamp());
            db.insert("profiles", null, pv);
        }
        String[] tables = new String[]{"meds", "doctors", "symptoms", "photos"};
        for (int i = 0; i < tables.length; i++) {
            try {
                db.execSQL("UPDATE " + tables[i] + " SET profileId=1 WHERE profileId IS NULL"
                        + " OR profileId=0 OR profileId NOT IN (SELECT id FROM profiles)");
            } catch (Throwable ignored) {
            }
        }
        // A stored profile id that no longer exists would leave every screen empty.
        try {
            Cursor pc = db.rawQuery("SELECT COUNT(*) FROM profiles WHERE id="
                    + Db.getAppProfile(), null);
            int exists = pc.moveToFirst() ? pc.getInt(0) : 0;
            pc.close();
            if (exists == 0) {
                ContentValues pv = new ContentValues();
                pv.put("id", 1);
                pv.put("name", "أنا");
                pv.put("createdAt", Sched.nowStamp());
                db.insertWithOnConflict("profiles", null, pv, SQLiteDatabase.CONFLICT_IGNORE);
            }
        } catch (Throwable ignored) {
        }
    }

    /** The profile id the app last had open, read without going through the open helper. */
    static long getAppProfile() {
        return appProfile;
    }

    private static long appProfile = 1;

    @Override
    public void onUpgrade(SQLiteDatabase db, int a, int b) {
        if (a < 2) {
            try { db.execSQL("ALTER TABLE meds ADD COLUMN trackFrom TEXT"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE doses ADD COLUMN bulkMarked INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE doses ADD COLUMN prevStatus INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            // Older builds bulk-marked many doses in one press, all sharing the same takenAt stamp.
            // Flag those rows so the press can be undone one medicine at a time.
            try {
                db.execSQL("UPDATE doses SET bulkMarked=1, prevStatus=0 WHERE status=1 AND takenAt<>''"
                        + " AND takenAt IN (SELECT takenAt FROM doses WHERE status=1 AND takenAt<>''"
                        + " GROUP BY takenAt HAVING COUNT(*)>=3)");
            } catch (Throwable ignored) {}
        }
        if (a < 3) {
            try { db.execSQL("ALTER TABLE meds ADD COLUMN pausedUntil TEXT"); } catch (Throwable ignored) {}
        }
        if (a < 4) {
            try { db.execSQL("ALTER TABLE meds ADD COLUMN packStrips INTEGER"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN packTabs INTEGER"); } catch (Throwable ignored) {}
        }
        if (a < 6) {
            try { db.execSQL("ALTER TABLE meds ADD COLUMN kind INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN useFor TEXT"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN unit TEXT"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN asNeeded INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN maxPerDay INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE doses ADD COLUMN kind INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
        }
        if (a < 7) {
            // Which doses have actually taken a unit out of the stock. A dose can only give one
            // back if it took one, so toggling the same dose twice cannot invent stock.
            try { db.execSQL("ALTER TABLE doses ADD COLUMN stocked INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            // Every dose already marked taken had its unit taken by the older builds.
            try { db.execSQL("UPDATE doses SET stocked=1 WHERE status=1 AND COALESCE(kind,0)=0"); } catch (Throwable ignored) {}
        }
        if (a < 10) {
            // Scheduling and stock detail that a real course needs: a per-medicine window before a
            // dose counts as missed, food timing, a minimum gap for as-needed doses, an expiry and
            // an opened date, an every-N-days schedule, a taper plan, and the amount a single dose
            // carries when it differs from the medicine's default.
            try { db.execSQL("ALTER TABLE meds ADD COLUMN missedWindowMin INTEGER DEFAULT 120"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN food INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN minGapMin INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN expiry TEXT"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN openedAt TEXT"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN everyDays INTEGER DEFAULT 1"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN taperPlan TEXT"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE doses ADD COLUMN units REAL DEFAULT 0"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE symptoms ADD COLUMN severity INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
        }
        if (a < 12) {
            // 2.23 shipped these two columns without bumping the schema version, so a database
            // created by 2.21 or 2.22 never received them and every save crashed on an unknown
            // column. This step is what actually adds them on his install.
            try { db.execSQL("ALTER TABLE meds ADD COLUMN stopWhenEmpty INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN stockTracked INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
        }
        if (a < 14) {
            // What a box costs, and the log of every box he bought. Nothing here touches a row
            // that is already there.
            try { db.execSQL("ALTER TABLE meds ADD COLUMN priceBox REAL DEFAULT 0"); } catch (Throwable ignored) {}
            createPurchaseTables(db);
        }
        if (a < 13) {
            // The doctor message feature: saved messages plus a change log. Nothing here touches
            // an existing row.
            createMessageTables(db);
        }
        if (a < 11) {
            // More than one person on the same phone: every row already there belongs to the first
            // profile, so nothing he recorded moves or disappears.
            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS profiles(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + " name TEXT, createdAt TEXT)");
            } catch (Throwable ignored) {}
            try {
                Cursor pc = db.rawQuery("SELECT COUNT(*) FROM profiles", null);
                int pn = pc.moveToFirst() ? pc.getInt(0) : 0;
                pc.close();
                if (pn == 0) {
                    ContentValues pv = new ContentValues();
                    pv.put("id", 1);
                    pv.put("name", "أنا");
                    pv.put("createdAt", Sched.nowStamp());
                    db.insert("profiles", null, pv);
                }
            } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN profileId INTEGER DEFAULT 1"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE doctors ADD COLUMN profileId INTEGER DEFAULT 1"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE symptoms ADD COLUMN profileId INTEGER DEFAULT 1"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE photos ADD COLUMN profileId INTEGER DEFAULT 1"); } catch (Throwable ignored) {}
        }
        if (a < 9) {
            try { db.execSQL("ALTER TABLE meds ADD COLUMN favourite INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
        }
        if (a < 8) {
            // The stock now follows the dose amount, not a flat one unit per dose.
            try { db.execSQL("ALTER TABLE meds ADD COLUMN unitsPerDose REAL DEFAULT 1"); } catch (Throwable ignored) {}
            try { db.execSQL("ALTER TABLE meds ADD COLUMN doseUnclear INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            // Read what can be read out of the dose text the user already typed. Anything that
            // does not parse to a number is flagged, never guessed: he confirms those himself.
            try {
                Cursor c = db.rawQuery("SELECT id, dose FROM meds", null);
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    String txt = c.isNull(1) ? "" : c.getString(1);
                    double per = doseUnits(txt);
                    ContentValues v = new ContentValues();
                    v.put("unitsPerDose", per > 0 ? per : 1);
                    v.put("doseUnclear", per > 0 ? 0 : 1);
                    db.update("meds", v, "id=?", new String[]{String.valueOf(id)});
                }
                c.close();
            } catch (Throwable ignored) {}
        }
        if (a < 5) {
            createVersionTables(db);
            try { db.execSQL("ALTER TABLE doses ADD COLUMN versionId INTEGER DEFAULT 0"); } catch (Throwable ignored) {}
            backfillVersions(db);
        }
    }

    /**
     * The doctor message feature: saved messages, and a small log of the changes the app makes
     * to a medicine, so the message can say what changed and when instead of guessing.
     */
    private static void createMessageTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS consultations(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " at TEXT, general TEXT, side TEXT, body TEXT, doctorId INTEGER DEFAULT 0,"
                + " profileId INTEGER DEFAULT 1)");
        db.execSQL("CREATE TABLE IF NOT EXISTS med_events(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " medId INTEGER, name TEXT, at TEXT, kind TEXT, note TEXT, profileId INTEGER DEFAULT 1)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_events_at ON med_events(at)");
    }

    /** What he paid for the medicine, box by box. */
    private static void createPurchaseTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS purchases(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " at TEXT, medId INTEGER, name TEXT, boxes REAL DEFAULT 0, units REAL DEFAULT 0,"
                + " amount REAL DEFAULT 0, profileId INTEGER DEFAULT 1)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_purchases_at ON purchases(at)");
    }

    /** Schedule versions: every medicine keeps its own history of what the schedule was, and when. */
    private static void createVersionTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS versions(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " medId INTEGER, startDay TEXT, endDay TEXT, mode INTEGER, everyHours INTEGER,"
                + " weekdays INTEGER, doseText TEXT)");
        db.execSQL("CREATE TABLE IF NOT EXISTS version_times(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " versionId INTEGER, hour INTEGER, minute INTEGER)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_versions_med ON versions(medId, startDay)");
    }

    /** Existing installs: one open version per medicine from its own start date, so nothing looks new. */
    private static void backfillVersions(SQLiteDatabase db) {
        Cursor c = db.rawQuery("SELECT id, startDate, trackFrom, mode, everyHours, weekdays, dose,"
                + " active FROM meds", null);
        List<long[]> ids = new ArrayList<long[]>();
        List<String> starts = new ArrayList<String>();
        List<String> doses = new ArrayList<String>();
        List<int[]> nums = new ArrayList<int[]>();
        while (c.moveToNext()) {
            long medId = c.getLong(0);
            String sd = c.getString(1) == null ? "" : c.getString(1);
            String tf = c.getString(2) == null ? "" : c.getString(2);
            if (sd.length() < 10 && tf.length() >= 10) sd = tf;
            if (sd.length() < 10) sd = Sched.today();
            String dt = c.getString(6) == null ? "" : c.getString(6);
            ids.add(new long[]{medId});
            starts.add(sd);
            doses.add(dt);
            nums.add(new int[]{c.getInt(3), c.getInt(4), c.getInt(5)});
        }
        c.close();
        for (int i = 0; i < ids.size(); i++) {
            long medId = ids.get(i)[0];
            ContentValues v = new ContentValues();
            v.put("medId", medId);
            v.put("startDay", starts.get(i));
            v.put("endDay", "");
            v.put("mode", nums.get(i)[0]);
            v.put("everyHours", nums.get(i)[1]);
            v.put("weekdays", nums.get(i)[2] == 0 ? 127 : nums.get(i)[2]);
            v.put("doseText", doses.get(i));
            long vid = db.insert("versions", null, v);
            Cursor t = db.rawQuery("SELECT hour, minute FROM times WHERE medId=? ORDER BY hour, minute",
                    new String[]{String.valueOf(medId)});
            while (t.moveToNext()) {
                ContentValues tv = new ContentValues();
                tv.put("versionId", vid);
                tv.put("hour", t.getInt(0));
                tv.put("minute", t.getInt(1));
                db.insert("version_times", null, tv);
            }
            t.close();
            ContentValues av = new ContentValues();
            av.put("versionId", vid);
            db.update("doses", av, "medId=? AND (versionId IS NULL OR versionId=0)",
                    new String[]{String.valueOf(medId)});
        }
    }

    // ---------- profiles ----------
    private static final String P_CUR = "profile_id";

    /** Whose cabinet the screens are showing. 1 is the profile every older row landed in. */
    /** True only when the phone really holds more than one profile. */
    public boolean split() {
        try {
            Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM profiles", null);
            int n = c.moveToFirst() ? c.getInt(0) : 0;
            c.close();
            return n > 1;
        } catch (Throwable t) {
            return false;
        }
    }

    public long currentProfile() {
        long id = ctx.getSharedPreferences("dawaya", 0).getLong(P_CUR, 1);
        if (id <= 0) id = 1;
        appProfile = id;
        return id;
    }

    public void setCurrentProfile(long id) {
        if (id <= 0) return;
        appProfile = id;
        ctx.getSharedPreferences("dawaya", 0).edit().putLong(P_CUR, id).apply();
    }

    public List<Model.Profile> profiles() {
        List<Model.Profile> out = new ArrayList<Model.Profile>();
        Cursor c = getReadableDatabase().query("profiles", null, null, null, null, null, "id");
        while (c.moveToNext()) {
            Model.Profile p = new Model.Profile();
            p.id = c.getLong(c.getColumnIndexOrThrow("id"));
            p.name = str(c, "name");
            p.createdAt = str(c, "createdAt");
            out.add(p);
        }
        c.close();
        if (out.isEmpty()) {
            Model.Profile p = new Model.Profile();
            p.id = 1;
            p.name = "أنا";
            out.add(p);
        }
        return out;
    }

    /** How much is in the file, in three numbers: medicines, doses, profiles. */
    public int[] counts() {
        int[] out = new int[3];
        String[] q = new String[]{"SELECT COUNT(*) FROM meds", "SELECT COUNT(*) FROM doses",
                "SELECT COUNT(*) FROM profiles"};
        for (int i = 0; i < q.length; i++) {
            try {
                Cursor c = getReadableDatabase().rawQuery(q[i], null);
                out[i] = c.moveToFirst() ? c.getInt(0) : 0;
                c.close();
            } catch (Throwable t) {
                out[i] = -1;
            }
        }
        return out;
    }

    public Model.Profile profile(long id) {
        for (Model.Profile p : profiles()) if (p.id == id) return p;
        return null;
    }

    public long addProfile(String name) {
        ContentValues v = new ContentValues();
        v.put("name", name == null || name.trim().length() == 0 ? "بروفايل" : name.trim());
        v.put("createdAt", Sched.nowStamp());
        return getWritableDatabase().insert("profiles", null, v);
    }

    public void renameProfile(long id, String name) {
        ContentValues v = new ContentValues();
        v.put("name", name == null || name.trim().length() == 0 ? "بروفايل" : name.trim());
        getWritableDatabase().update("profiles", v, "id=?", new String[]{String.valueOf(id)});
    }

    /** How much is recorded in one profile. A profile with anything in it is never deleted blind. */
    public int profileRows(long id) {
        String[] a = new String[]{String.valueOf(id)};
        int n = 0;
        String[] q = new String[]{
                "SELECT COUNT(*) FROM meds WHERE COALESCE(profileId,1)=?",
                "SELECT COUNT(*) FROM doctors WHERE COALESCE(profileId,1)=?",
                "SELECT COUNT(*) FROM symptoms WHERE COALESCE(profileId,1)=?",
                "SELECT COUNT(*) FROM photos WHERE COALESCE(profileId,1)=?"};
        for (int i = 0; i < q.length; i++) {
            Cursor c = getReadableDatabase().rawQuery(q[i], a);
            if (c.moveToFirst()) n += c.getInt(0);
            c.close();
        }
        return n;
    }

    /** Deleting a profile takes its own rows with it; the last profile is never deleted. */
    public boolean deleteProfile(long id) {
        if (id == 1 || profiles().size() <= 1) return false;
        SQLiteDatabase db = getWritableDatabase();
        String[] a = new String[]{String.valueOf(id)};
        Cursor c = db.rawQuery("SELECT id FROM meds WHERE COALESCE(profileId,1)=?", a);
        List<Long> ids = new ArrayList<Long>();
        while (c.moveToNext()) ids.add(Long.valueOf(c.getLong(0)));
        c.close();
        db.beginTransaction();
        try {
            for (int i = 0; i < ids.size(); i++) {
                long medId = ids.get(i).longValue();
                String[] ma = new String[]{String.valueOf(medId)};
                db.delete("doses", "medId=?", ma);
                db.delete("times", "medId=?", ma);
                Cursor vc = db.rawQuery("SELECT id FROM versions WHERE medId=?", ma);
                List<Long> vids = new ArrayList<Long>();
                while (vc.moveToNext()) vids.add(Long.valueOf(vc.getLong(0)));
                vc.close();
                for (int k = 0; k < vids.size(); k++) {
                    db.delete("version_times", "versionId=?",
                            new String[]{String.valueOf(vids.get(k).longValue())});
                }
                db.delete("versions", "medId=?", ma);
                db.delete("meds", "id=?", ma);
            }
            db.delete("doctors", "COALESCE(profileId,1)=?", a);
            db.delete("symptoms", "COALESCE(profileId,1)=?", a);
            db.delete("photos", "COALESCE(profileId,1)=?", a);
            db.delete("profiles", "id=?", a);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        if (currentProfile() == id) setCurrentProfile(1);
        return true;
    }

    // ---------- meds ----------
    public long saveMed(Model.Med m) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("name", m.name);
        v.put("dose", m.dose);
        v.put("mode", m.mode);
        v.put("everyHours", m.everyHours);
        v.put("weekdays", m.weekdays);
        v.put("startDate", m.startDate);
        v.put("durationDays", m.durationDays);
        v.put("endDate", m.endDate);
        v.put("inventoryLeft", m.inventoryLeft);
        v.put("unitsPerDose", m.unitsPerDose);
        v.put("doseUnclear", m.doseUnclear);
        v.put("favourite", m.favourite);
        v.put("missedWindowMin", m.missedWindowMin);
        v.put("food", m.food);
        v.put("minGapMin", m.minGapMin);
        v.put("expiry", m.expiry);
        v.put("openedAt", m.openedAt);
        v.put("everyDays", m.everyDays);
        // Written only when the column is really there: a save must never crash on a schema
        // that predates the option.
        if (hasColumn(db, "meds", "stopWhenEmpty")) v.put("stopWhenEmpty", m.stopWhenEmpty);
        if (hasColumn(db, "meds", "stockTracked")) v.put("stockTracked", m.stockTracked);
        if (hasColumn(db, "meds", "priceBox")) v.put("priceBox", m.priceBox);
        v.put("taperPlan", m.taperPlan);
        v.put("threshold", m.threshold);
        v.put("doctorId", m.doctorId);
        v.put("notes", m.notes);
        v.put("active", m.active);
        v.put("trackFrom", m.trackFrom);
        v.put("pausedUntil", m.pausedUntil);
        v.put("packStrips", m.packStrips);
        v.put("packTabs", m.packTabs);
        v.put("kind", m.kind);
        v.put("useFor", m.useFor);
        v.put("unit", m.unit);
        v.put("asNeeded", m.asNeeded);
        v.put("maxPerDay", m.maxPerDay);
        if (m.id == 0) {
            v.put("profileId", m.profileId > 0 ? m.profileId : currentProfile());
            m.id = db.insert("meds", null, v);
        } else {
            db.update("meds", v, "id=?", new String[]{String.valueOf(m.id)});
        }
        return m.id;
    }

    public void deleteMed(long id) {
        Model.Med before = med(id);
        addEvent(id, before == null ? "" : before.name, "stop", "");
        SQLiteDatabase db = getWritableDatabase();
        db.delete("meds", "id=?", new String[]{String.valueOf(id)});
        db.delete("times", "medId=?", new String[]{String.valueOf(id)});
        db.delete("doses", "medId=?", new String[]{String.valueOf(id)});
        for (Model.Version v : versions(id)) db.delete("version_times", "versionId=?", new String[]{String.valueOf(v.id)});
        db.delete("versions", "medId=?", new String[]{String.valueOf(id)});
    }

    public List<Model.Med> meds() {
        List<Model.Med> out = new ArrayList<Model.Med>();
        boolean split = split();
        Cursor c = getReadableDatabase().query("meds", null,
                split ? "COALESCE(profileId,1)=" + currentProfile() : null,
                null, null, null, "name");
        while (c.moveToNext()) out.add(med(c));
        c.close();
        return out;
    }

    /** 0 = on a daily schedule, 1 = as-needed only. {@link #meds()} is the whole cabinet. */
    /** Every medicine on the phone, whatever profile it belongs to: schedules and alarms only. */
    public List<Model.Med> allMeds() {
        List<Model.Med> out = new ArrayList<Model.Med>();
        Cursor c = getReadableDatabase().query("meds", null, null, null, null, null, "name");
        while (c.moveToNext()) out.add(med(c));
        c.close();
        return out;
    }

    public List<Model.Med> meds(int kind) {
        List<Model.Med> out = new ArrayList<Model.Med>();
        boolean split = split();
        Cursor c = getReadableDatabase().query("meds", null,
                split ? "kind=" + kind + " AND COALESCE(profileId,1)=" + currentProfile()
                        : "kind=" + kind,
                null, null, null, "name");
        while (c.moveToNext()) out.add(med(c));
        c.close();
        return out;
    }

    public Model.Med med(long id) {
        Cursor c = getReadableDatabase().query("meds", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        Model.Med m = c.moveToFirst() ? med(c) : null;
        c.close();
        return m;
    }

    private Model.Med med(Cursor c) {
        Model.Med m = new Model.Med();
        m.id = c.getLong(c.getColumnIndexOrThrow("id"));
        m.name = str(c, "name");
        m.dose = str(c, "dose");
        m.mode = c.getInt(c.getColumnIndexOrThrow("mode"));
        m.everyHours = c.getInt(c.getColumnIndexOrThrow("everyHours"));
        m.weekdays = c.getInt(c.getColumnIndexOrThrow("weekdays"));
        m.startDate = str(c, "startDate");
        m.durationDays = c.getInt(c.getColumnIndexOrThrow("durationDays"));
        m.endDate = str(c, "endDate");
        m.inventoryLeft = c.getDouble(c.getColumnIndexOrThrow("inventoryLeft"));
        int upi = c.getColumnIndex("unitsPerDose");
        m.unitsPerDose = upi < 0 ? 1 : c.getDouble(upi);
        if (m.unitsPerDose <= 0) m.unitsPerDose = 1;
        int dui = c.getColumnIndex("doseUnclear");
        m.doseUnclear = dui < 0 ? 0 : c.getInt(dui);
        int fai = c.getColumnIndex("favourite");
        m.favourite = fai < 0 ? 0 : c.getInt(fai);
        int mwi = c.getColumnIndex("missedWindowMin");
        m.missedWindowMin = mwi < 0 ? 120 : c.getInt(mwi);
        if (m.missedWindowMin <= 0) m.missedWindowMin = 120;
        int foi = c.getColumnIndex("food");
        m.food = foi < 0 ? 0 : c.getInt(foi);
        int mgi = c.getColumnIndex("minGapMin");
        m.minGapMin = mgi < 0 ? 0 : c.getInt(mgi);
        int exi = c.getColumnIndex("expiry");
        m.expiry = exi < 0 ? "" : (c.getString(exi) == null ? "" : c.getString(exi));
        int opi = c.getColumnIndex("openedAt");
        m.openedAt = opi < 0 ? "" : (c.getString(opi) == null ? "" : c.getString(opi));
        int edi = c.getColumnIndex("everyDays");
        m.everyDays = edi < 0 ? 1 : c.getInt(edi);
        if (m.everyDays < 1) m.everyDays = 1;
        int tpi = c.getColumnIndex("taperPlan");
        m.taperPlan = tpi < 0 ? "" : (c.getString(tpi) == null ? "" : c.getString(tpi));
        int pfi = c.getColumnIndex("profileId");
        m.profileId = pfi < 0 ? 1 : c.getLong(pfi);
        int swi = c.getColumnIndex("stopWhenEmpty");
        m.stopWhenEmpty = swi < 0 ? 0 : c.getInt(swi);
        int sti = c.getColumnIndex("stockTracked");
        m.stockTracked = sti < 0 ? 0 : c.getInt(sti);
        int pbi = c.getColumnIndex("priceBox");
        m.priceBox = pbi < 0 ? 0 : c.getDouble(pbi);
        // A balance or a pack size that was ever entered means this medicine's stock is real,
        // so reaching zero is meaningful. A medicine with no stock entered is never touched.
        if (m.stockTracked == 0 && (m.inventoryLeft > 0 || m.packStrips > 0 || m.packTabs > 0)) {
            m.stockTracked = 1;
        }
        m.threshold = c.getInt(c.getColumnIndexOrThrow("threshold"));
        m.doctorId = c.getLong(c.getColumnIndexOrThrow("doctorId"));
        m.notes = str(c, "notes");
        m.active = c.getInt(c.getColumnIndexOrThrow("active"));
        m.trackFrom = str(c, "trackFrom");
        m.pausedUntil = str(c, "pausedUntil");
        int psi = c.getColumnIndex("packStrips");
        m.packStrips = psi < 0 ? 0 : c.getInt(psi);
        int pti = c.getColumnIndex("packTabs");
        m.packTabs = pti < 0 ? 0 : c.getInt(pti);
        int ki = c.getColumnIndex("kind");
        m.kind = ki < 0 ? 0 : c.getInt(ki);
        int ui = c.getColumnIndex("useFor");
        m.useFor = ui < 0 ? "" : (c.getString(ui) == null ? "" : c.getString(ui));
        int uni = c.getColumnIndex("unit");
        m.unit = uni < 0 ? "" : (c.getString(uni) == null ? "" : c.getString(uni));
        int ani = c.getColumnIndex("asNeeded");
        m.asNeeded = ani < 0 ? 0 : c.getInt(ani);
        int mpi = c.getColumnIndex("maxPerDay");
        m.maxPerDay = mpi < 0 ? 0 : c.getInt(mpi);
        return m;
    }

    private static String str(Cursor c, String col) {
        String s = c.getString(c.getColumnIndexOrThrow(col));
        return s == null ? "" : s;
    }

    // ---------- times ----------
    public void saveTimes(long medId, List<Model.Time> times) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("times", "medId=?", new String[]{String.valueOf(medId)});
        for (Model.Time t : times) {
            ContentValues v = new ContentValues();
            v.put("medId", medId);
            v.put("hour", t.hour);
            v.put("minute", t.minute);
            db.insert("times", null, v);
        }
    }

    public List<Model.Time> times(long medId) {
        List<Model.Time> out = new ArrayList<Model.Time>();
        Cursor c = getReadableDatabase().query("times", null, "medId=?",
                new String[]{String.valueOf(medId)}, null, null, "hour, minute");
        while (c.moveToNext()) {
            Model.Time t = new Model.Time();
            t.hour = c.getInt(c.getColumnIndexOrThrow("hour"));
            t.minute = c.getInt(c.getColumnIndexOrThrow("minute"));
            out.add(t);
        }
        c.close();
        return out;
    }

    // ---------- schedule versions ----------
    public List<Model.Version> versions(long medId) {
        List<Model.Version> out = new ArrayList<Model.Version>();
        Cursor c = getReadableDatabase().query("versions", null, "medId=?",
                new String[]{String.valueOf(medId)}, null, null, "startDay, id");
        while (c.moveToNext()) out.add(versionRow(c));
        c.close();
        for (Model.Version v : out) v.times = versionTimes(v.id);
        return out;
    }

    public Model.Version openVersion(long medId) {
        Model.Version best = null;
        for (Model.Version v : versions(medId)) {
            if (v.open()) best = v;
        }
        return best;
    }

    public List<Model.Time> versionTimes(long vid) {
        List<Model.Time> out = new ArrayList<Model.Time>();
        Cursor c = getReadableDatabase().query("version_times", null, "versionId=?",
                new String[]{String.valueOf(vid)}, null, null, "hour, minute");
        while (c.moveToNext()) {
            Model.Time t = new Model.Time();
            t.hour = c.getInt(c.getColumnIndexOrThrow("hour"));
            t.minute = c.getInt(c.getColumnIndexOrThrow("minute"));
            out.add(t);
        }
        c.close();
        return out;
    }

    private Model.Version versionRow(Cursor c) {
        Model.Version v = new Model.Version();
        v.id = c.getLong(c.getColumnIndexOrThrow("id"));
        v.medId = c.getLong(c.getColumnIndexOrThrow("medId"));
        v.startDay = str(c, "startDay");
        v.endDay = str(c, "endDay");
        v.mode = c.getInt(c.getColumnIndexOrThrow("mode"));
        v.everyHours = c.getInt(c.getColumnIndexOrThrow("everyHours"));
        v.weekdays = c.getInt(c.getColumnIndexOrThrow("weekdays"));
        v.doseText = str(c, "doseText");
        return v;
    }

    public long insertVersion(long medId, String startDay, String endDay, int mode, int everyHours,
                              int weekdays, String doseText, List<Model.Time> times) {
        ContentValues v = new ContentValues();
        v.put("medId", medId);
        v.put("startDay", startDay);
        v.put("endDay", endDay == null ? "" : endDay);
        v.put("mode", mode);
        v.put("everyHours", everyHours);
        v.put("weekdays", weekdays);
        v.put("doseText", doseText == null ? "" : doseText);
        long id = getWritableDatabase().insert("versions", null, v);
        setVersionTimes(id, times);
        return id;
    }

    public void setVersionTimes(long vid, List<Model.Time> times) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("version_times", "versionId=?", new String[]{String.valueOf(vid)});
        if (times == null) return;
        for (Model.Time t : times) {
            ContentValues v = new ContentValues();
            v.put("versionId", vid);
            v.put("hour", t.hour);
            v.put("minute", t.minute);
            db.insert("version_times", null, v);
        }
    }

    public void updateVersion(long vid, int mode, int everyHours, int weekdays, String doseText,
                              List<Model.Time> times) {
        ContentValues v = new ContentValues();
        v.put("mode", mode);
        v.put("everyHours", everyHours);
        v.put("weekdays", weekdays);
        v.put("doseText", doseText == null ? "" : doseText);
        getWritableDatabase().update("versions", v, "id=?", new String[]{String.valueOf(vid)});
        setVersionTimes(vid, times);
    }

    /** The amount written on one dose of a version, without touching its times. */
    public void setVersionDoseText(long vid, String doseText) {
        ContentValues v = new ContentValues();
        v.put("doseText", doseText == null ? "" : doseText);
        getWritableDatabase().update("versions", v, "id=?", new String[]{String.valueOf(vid)});
    }

    public void closeVersion(long vid, String endDay) {
        ContentValues v = new ContentValues();
        v.put("endDay", endDay);
        getWritableDatabase().update("versions", v, "id=?", new String[]{String.valueOf(vid)});
    }

    /** Make sure a medicine has a version that covers its current schedule. */
    public void ensureVersion(Model.Med m, List<Model.Time> times) {
        if (m == null || m.id == 0) return;
        if (openVersion(m.id) != null) return;
        String start = m.startDate != null && m.startDate.length() >= 10 ? m.startDate : Sched.today();
        insertVersion(m.id, start, "", m.mode, m.everyHours, m.weekdays == 0 ? 127 : m.weekdays,
                m.dose, times);
    }

    /**
     * The schedule changed. Close the version in force the day before the new one starts and open a
     * new one there. Past versions are never rewritten, and neither are past doses: only unconfirmed
     * doses from the change day onward are dropped, because they were never a record of anything.
     */
    public void applyScheduleChange(long medId, String changeDay, int mode, int everyHours,
                                    int weekdays, String doseText, List<Model.Time> times) {
        Model.Version open = openVersion(medId);
        if (open != null && open.startDay.equals(changeDay)) {
            // Same day it started: there is no history behind it yet, so it is the same version.
            updateVersion(open.id, mode, everyHours, weekdays, doseText, times);
        } else {
            if (open != null) closeVersion(open.id, Sched.dayBefore(changeDay));
            insertVersion(medId, changeDay, "", mode, everyHours, weekdays, doseText, times);
        }
        deletePendingFrom(medId, changeDay);
    }

    /**
     * A schedule change made today must not invent a dose earlier today that he never had the
     * chance to take. Same two-hour grace the overdue sweep uses.
     */
    public void dropPastPending(long medId, String day) {
        getWritableDatabase().delete("doses", "medId=? AND status=0 AND at>=? AND at<?",
                new String[]{String.valueOf(medId), day + " 00:00",
                        Sched.stamp(System.currentTimeMillis() - 2L * 3600L * 1000L)});
    }

    /** Drop doses that were only a plan: unconfirmed, and on or after the given day. */
    public void deletePendingFrom(long medId, String fromDay) {
        getWritableDatabase().delete("doses", "medId=? AND status=0 AND at>=?",
                new String[]{String.valueOf(medId), fromDay + " 00:00"});
    }

    /** Day the user actually started recording: the first dose marked taken, else today. */
    public String trackingStart() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MIN(at) FROM doses WHERE status=1", null);
        String v = null;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getString(0);
        c.close();
        if (v != null && v.length() >= 10) return v.substring(0, 10);
        return Sched.today();
    }

    private String trackFrom() {
        return trackingStart() + " 00:00";
    }

    /** First day this medicine is counted from: its own start date unless the user set a range. */
    public String trackFloor(Model.Med m) {
        if (m.trackFrom != null && m.trackFrom.length() >= 10) return m.trackFrom;
        if (m.startDate != null && m.startDate.length() >= 10) return m.startDate;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MIN(at) FROM doses WHERE medId=? AND status=1",
                new String[]{String.valueOf(m.id)});
        String v = null;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getString(0);
        c.close();
        if (v != null && v.length() >= 10) return v.substring(0, 10);
        return Sched.today();
    }

    /** Mark one medicine's doses from a day up to now as taken, remembering what each one was. */
    /** Marks the range taken and returns how many doses it actually changed. */
    public int markTakenRangeForMed(long medId, String fromDay) {
        SQLiteDatabase db = getWritableDatabase();
        List<Long> ids = new ArrayList<Long>();
        Cursor c = db.rawQuery("SELECT id FROM doses WHERE medId=? AND at>=? AND at<=?"
                        + " AND status IN (0,2,3) ORDER BY at",
                new String[]{String.valueOf(medId), fromDay + " 00:00", Sched.nowStamp()});
        while (c.moveToNext()) ids.add(Long.valueOf(c.getLong(0)));
        c.close();
        for (Long idObj : ids) {
            long id = idObj.longValue();
            Cursor r = db.rawQuery("SELECT status, COALESCE(bulkMarked,0), COALESCE(prevStatus,0)"
                    + " FROM doses WHERE id=?", new String[]{String.valueOf(id)});
            int st = 0, bulk = 0, prev = 0;
            if (r.moveToFirst()) {
                st = r.getInt(0);
                bulk = r.getInt(1);
                prev = r.getInt(2);
            }
            r.close();
            ContentValues v = new ContentValues();
            v.put("prevStatus", bulk == 1 ? prev : st);
            v.put("bulkMarked", 1);
            db.update("doses", v, "id=?", new String[]{String.valueOf(id)});
            // Correcting history does not consume pills. The status changes; the stock does not.
            ContentValues mk = new ContentValues();
            mk.put("status", 1);
            mk.put("takenAt", Sched.nowStamp());
            db.update("doses", mk, "id=?", new String[]{String.valueOf(id)});
        }
        return ids.size();
    }

    public int bulkMarkedCount(long medId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM doses WHERE medId=? AND bulkMarked=1",
                new String[]{String.valueOf(medId)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    /** Undo a bulk marking for one medicine: put every dose it touched back the way it was. */
    public int clearBulkMark(long medId) {
        SQLiteDatabase db = getWritableDatabase();
        List<Long> ids = new ArrayList<Long>();
        Cursor c = db.rawQuery("SELECT id FROM doses WHERE medId=? AND bulkMarked=1",
                new String[]{String.valueOf(medId)});
        while (c.moveToNext()) ids.add(Long.valueOf(c.getLong(0)));
        c.close();
        for (Long idObj : ids) {
            long id = idObj.longValue();
            Cursor r = db.rawQuery("SELECT COALESCE(prevStatus,0) FROM doses WHERE id=?",
                    new String[]{String.valueOf(id)});
            int prev = r.moveToFirst() ? r.getInt(0) : 0;
            r.close();
            // Back to what it was. Only what this dose actually took is handed back, so an undo
            // can never invent stock that was never deducted.
            double held = 0;
            long mid = 0;
            Cursor h = db.rawQuery("SELECT COALESCE(stocked,0), medId FROM doses WHERE id=?",
                    new String[]{String.valueOf(id)});
            if (h.moveToFirst()) {
                held = h.getDouble(0);
                mid = h.getLong(1);
            }
            h.close();
            if (held > 0) {
                Model.Med m = med(mid);
                if (m != null) {
                    m.inventoryLeft = m.inventoryLeft + held;
                    saveMed(m);
                }
                ContentValues z = new ContentValues();
                z.put("stocked", 0.0);
                db.update("doses", z, "id=?", new String[]{String.valueOf(id)});
            }
            ContentValues rv = new ContentValues();
            rv.put("status", prev);
            rv.put("takenAt", prev == 1 ? Sched.nowStamp() : "");
            db.update("doses", rv, "id=?", new String[]{String.valueOf(id)});
            ContentValues v = new ContentValues();
            v.put("bulkMarked", 0);
            db.update("doses", v, "id=?", new String[]{String.valueOf(id)});
        }
        return ids.size();
    }

    // ---------- doses ----------
    public void ensureDose(long medId, String at, long versionId, double units) {
        ContentValues v = new ContentValues();
        v.put("medId", medId);
        v.put("at", at);
        v.put("status", 0);
        v.put("takenAt", "");
        v.put("versionId", versionId);
        v.put("units", units);
        getWritableDatabase().insertWithOnConflict("doses", null, v, SQLiteDatabase.CONFLICT_IGNORE);
        // A row created before versions existed still has to learn which schedule it came from.
        getWritableDatabase().execSQL(
                "UPDATE doses SET versionId=? WHERE medId=? AND at=? AND (versionId IS NULL OR versionId=0)",
                new Object[]{Long.valueOf(versionId), Long.valueOf(medId), at});
    }

    /** Scheduled doses of a day. Doses taken when needed are not part of the day's plan. */
    public List<Model.Dose> dosesOn(String day) {
        return doseQuery("d.at LIKE ? AND COALESCE(d.kind,0)=0", new String[]{day + "%"}, "d.at", true);
    }

    /** Everyone's doses for the day: the alarm has to fire for every profile, not the open one. */
    public List<Model.Dose> dosesOnAll(String day) {
        return doseQuery("d.at LIKE ? AND COALESCE(d.kind,0)=0", new String[]{day + "%"}, "d.at", false);
    }

    public List<Model.Dose> dosesSince(String at, int limit) {
        return doseQuery("d.at >= ? AND COALESCE(d.kind,0)=0", new String[]{at}, "d.at DESC LIMIT " + limit, false);
    }

    /** The same window, but only the profile on screen. */
    public List<Model.Dose> dosesSinceMine(String at, int limit) {
        return doseQuery("d.at >= ? AND COALESCE(d.kind,0)=0", new String[]{at}, "d.at DESC LIMIT " + limit, true);
    }

    /** Every dose of one medicine from a day onwards, newest first. */
    public List<Model.Dose> dosesForMed(long medId, String fromDay) {
        return doseQuery("d.medId = ? AND d.at >= ?",
                new String[]{String.valueOf(medId), fromDay}, "d.at DESC", false);
    }

    private List<Model.Dose> doseQuery(String where, String[] args, String order) {
        return doseQuery(where, args, order, false);
    }

    private List<Model.Dose> doseQuery(String where, String[] args, String order, boolean mine) {
        List<Model.Dose> out = new ArrayList<Model.Dose>();
        String trk = trackFrom();
        String sql = "SELECT d.id, d.medId, d.at, d.status, d.takenAt, m.name, m.dose,"
                + " COALESCE(d.versionId,0), COALESCE(d.kind,0),"
                + " m.startDate, m.trackFrom, COALESCE(m.food,0), COALESCE(p.name,''),"
                + " COALESCE(m.profileId,1) FROM doses d"
                + " LEFT JOIN meds m ON m.id = d.medId"
                + " LEFT JOIN profiles p ON p.id = COALESCE(m.profileId,1)"
                + " WHERE " + where
                + (mine && split() ? " AND COALESCE(m.profileId,1)=" + currentProfile() : "")
                + " ORDER BY " + order;
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        while (c.moveToNext()) {
            Model.Dose d = new Model.Dose();
            d.id = c.getLong(0);
            d.medId = c.getLong(1);
            d.at = c.getString(2);
            d.status = c.getInt(3);
            d.takenAt = c.getString(4) == null ? "" : c.getString(4);
            d.medName = c.getString(5) == null ? "" : c.getString(5);
            d.medDose = c.getString(6) == null ? "" : c.getString(6);
            d.versionId = c.getLong(7);
            d.kind = c.getInt(8);
            String mStart = c.getString(9) == null ? "" : c.getString(9);
            String mTrack = c.getString(10) == null ? "" : c.getString(10);
            d.food = c.getInt(11);
            d.profileName = c.getString(12) == null ? "" : c.getString(12);
            d.profileId = c.getLong(13);
            String floor = mTrack.length() >= 10 ? mTrack : (mStart.length() >= 10 ? mStart : trk.substring(0, 10));
            if (d.status != 1 && d.at.compareTo(floor + " 00:00") < 0) d.status = 4;
            out.add(d);
        }
        c.close();
        return out;
    }

    // ---------- taken when needed ----------
    /**
     * One dose taken from the cabinet. It is a real record in the log, but it is not part of any
     * schedule: it never becomes a missed dose and never moves an adherence percentage.
     */
    public Model.Dose addAsNeeded(long medId, int qty) {
        SQLiteDatabase db = getWritableDatabase();
        long ms = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("medId", medId);
        v.put("status", 1);
        v.put("takenAt", Sched.nowStamp());
        v.put("kind", 1);
        v.put("versionId", 0);
        v.put("bulkMarked", 0);
        v.put("prevStatus", 0);
        long id = -1;
        for (int i = 0; i < 8 && id < 0; i++) {
            v.put("at", Sched.stampSec(ms));
            id = db.insertWithOnConflict("doses", null, v, SQLiteDatabase.CONFLICT_IGNORE);
            if (id < 0) ms += 1000L;
        }
        return id < 0 ? null : dose(id);
    }

    public List<Model.Dose> prnRecent(int limit) {
        return doseQuery("COALESCE(d.kind,0)=1", new String[0], "d.at DESC LIMIT " + limit);
    }

    public List<Model.Dose> prnForMed(long medId, int limit) {
        return doseQuery("COALESCE(d.kind,0)=1 AND d.medId=?", new String[]{String.valueOf(medId)},
                "d.at DESC LIMIT " + limit);
    }

    /** How many times he took this medicine when needed on a day, for the daily maximum. */
    public int prnCountOn(long medId, String day) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM doses WHERE medId=? AND COALESCE(kind,0)=1 AND at LIKE ?",
                new String[]{String.valueOf(medId), day + "%"});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    public String prnLastAt(long medId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MAX(at) FROM doses WHERE medId=? AND COALESCE(kind,0)=1",
                new String[]{String.valueOf(medId)});
        String v = "";
        if (c.moveToFirst() && !c.isNull(0)) v = c.getString(0);
        c.close();
        return v;
    }

    /** Flag a cabinet dose as having taken a unit out of the stock, so its removal can credit one. */
    public void markStocked(long doseId, double qty) {
        ContentValues v = new ContentValues();
        v.put("stocked", qty);
        getWritableDatabase().update("doses", v, "id=?", new String[]{String.valueOf(doseId)});
    }

    /**
     * Remove one dose taken from the cabinet, at any time, and give its unit back to the stock.
     *
     * The same flag that guards a scheduled dose guards this one: only a dose that actually took
     * a unit (stocked=1) credits one back, and the flag is cleared in the same transaction that
     * deletes the row, so one entry can never return stock twice. Returns true when the row went.
     */
    public boolean removeAsNeeded(long doseId) {
        SQLiteDatabase db = getWritableDatabase();
        long medId = 0;
        int kind = 0, status = 0;
        double stocked = 0;
        Cursor c = db.rawQuery("SELECT medId, COALESCE(kind,0), status, COALESCE(stocked,0),"
                + " COALESCE(units,0) FROM doses WHERE id=?", new String[]{String.valueOf(doseId)});
        if (!c.moveToFirst()) {
            c.close();
            return false;
        }
        medId = c.getLong(0);
        kind = c.getInt(1);
        status = c.getInt(2);
        stocked = c.getDouble(3);
        c.close();
        // Only a cabinet dose is reversible here; a scheduled dose is undone from its own card.
        if (kind != 1) return false;

        boolean removed = false;
        db.beginTransaction();
        try {
            if (status == 1 && stocked > 0) {
                Model.Med m = med(medId);
                if (m != null) {
                    m.inventoryLeft = m.inventoryLeft + stocked;
                    saveMed(m);
                }
                ContentValues z = new ContentValues();
                z.put("stocked", 0.0);
                db.update("doses", z, "id=?", new String[]{String.valueOf(doseId)});
            }
            removed = db.delete("doses", "id=?", new String[]{String.valueOf(doseId)}) > 0;
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return removed;
    }

    /**
     * How many stock units one dose takes, read from the dose text.
     *
     * Returns 0 when the text does not say a number: half, a quarter, one, two, three, or a plain
     * count. Nothing is assumed for text it cannot read, because a wrong number here silently
     * changes the user's stock.
     */
    public static double doseUnits(String text) {
        String t = text == null ? "" : text.trim();
        if (t.length() == 0) return 1;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch >= '\u0660' && ch <= '\u0669') b.append((char) ('0' + (ch - '\u0660')));
            else if (ch >= '\u06F0' && ch <= '\u06F9') b.append((char) ('0' + (ch - '\u06F0')));
            else if (ch == '\u066B' || ch == '\u066C') b.append(ch == '\u066B' ? '.' : ',');
            else b.append(ch);
        }
        String n = b.toString().replace('\u066B', '.').trim();
        if (n.contains("\u0646\u0635\u0641") || n.contains("\u0646\u0635 ")) return 0.5;
        if (n.contains("\u0631\u0628\u0639")) return 0.25;
        if (n.contains("1/2") || n.contains("\u0661/\u0662")) return 0.5;
        if (n.contains("1/4")) return 0.25;
        if (n.contains("\u0642\u0631\u0635\u064a\u0646") || n.contains("\u0643\u0628\u0633\u0648\u0644\u062a\u064a\u0646")) return 2;
        if (n.contains("\u062b\u0644\u0627\u062b") || n.contains("\u062a\u0644\u0627\u062a")) return 3;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("([0-9]+(?:[.,][0-9]+)?)").matcher(n);
        if (m.find()) {
            try {
                double v = Double.parseDouble(m.group(1).replace(',', '.'));
                if (v > 0 && v <= 20) return v;
            } catch (Throwable ignored) {
            }
        }
        if (n.contains("\u0648\u0627\u062d\u062f") || n.contains("\u0642\u0631\u0635")
                || n.contains("\u0643\u0628\u0633\u0648\u0644\u0629") || n.contains("\u0646\u0642\u0637\u0629")
                || n.contains("\u0645\u0644")) return 1;
        return 0;
    }

    /**
     * Names he has already typed before, for the form's suggestions.
     *
     * This is his own list, not a drug reference: picking a suggestion only repeats a name and a
     * use he entered himself earlier. Nothing is suggested from outside the app.
     */
    public java.util.List<Model.Med> nameSuggestions(String typed, long excludeId, int limit) {
        java.util.List<Model.Med> out = new java.util.ArrayList<Model.Med>();
        String q = typed == null ? "" : typed.trim().toLowerCase();
        for (Model.Med m : meds()) {
            if (m.id == excludeId) continue;
            if (m.name == null || m.name.trim().length() == 0) continue;
            if (q.length() > 0 && !m.name.toLowerCase().contains(q)) continue;
            out.add(m);
            if (out.size() >= limit) break;
        }
        return out;
    }

    /** Medicines whose dose text could not be read, so the stock cannot follow the dose yet. */
    public java.util.List<Model.Med> unclearDoseMeds() {
        java.util.List<Model.Med> out = new java.util.ArrayList<Model.Med>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM meds WHERE COALESCE(doseUnclear,0)=1 AND active=1 ORDER BY name", null);
        while (c.moveToNext()) out.add(med(c.getLong(0)));
        c.close();
        return out;
    }

    public SQLiteDatabase raw() {
        return getWritableDatabase();
    }

    /**
     * True when this medicine is not running any more: he paused it, the course ended when the
     * box finished, or it ran past its own end date. Nothing here is stored: it is all read from
     * what the record already says, so it can never drift from the schedule.
     */
    public boolean isStopped(Model.Med m) {
        if (m == null) return true;
        if (m.active != 1) return true;
        if (isPaused(m)) return true;
        if (m.endDate != null && m.endDate.length() >= 10 && m.endDate.compareTo(Sched.today()) < 0) return true;
        return m.stopWhenEmpty == 1 && m.stockTracked == 1 && m.inventoryLeft <= 0;
    }

    /** A paused medicine keeps its history but stops scheduling and alerting. */
    public boolean isPaused(Model.Med m) {
        if (m == null || m.pausedUntil == null || m.pausedUntil.length() < 10) return false;
        if (m.pausedUntil.startsWith("9999")) return true;
        return m.pausedUntil.compareTo(Sched.today()) >= 0;
    }

    public java.util.Set<Long> pausedIds() {
        java.util.Set<Long> out = new java.util.HashSet<Long>();
        for (Model.Med m : meds()) if (isPaused(m)) out.add(Long.valueOf(m.id));
        return out;
    }

    /** Pause a medicine: stop the schedule from now on, keep every recorded dose. */
    public void pauseMed(long medId, String until) {
        Model.Med before = med(medId);
        addEvent(medId, before == null ? "" : before.name, "pause",
                until != null && until.startsWith("9999") ? "" : until);
        ContentValues v = new ContentValues();
        v.put("pausedUntil", until);
        getWritableDatabase().update("meds", v, "id=?", new String[]{String.valueOf(medId)});
        getWritableDatabase().delete("doses", "medId=? AND at>? AND status=0",
                new String[]{String.valueOf(medId), Sched.nowStamp()});
    }

    public void resumeMed(long medId) {
        Model.Med before = med(medId);
        addEvent(medId, before == null ? "" : before.name, "resume", "");
        ContentValues v = new ContentValues();
        v.put("pausedUntil", "");
        getWritableDatabase().update("meds", v, "id=?", new String[]{String.valueOf(medId)});
    }

    /** One dose, read raw (no before-tracking rewrite). */
    public Model.Dose dose(long id) {
        List<Model.Dose> l = doseQuery("d.id = ?", new String[]{String.valueOf(id)}, "d.at");
        return l.isEmpty() ? null : l.get(0);
    }


    /**
     * Move a dose to a status and keep the stock in step.
     *
     * A dose that has taken a unit out of the stock gives exactly one back when it stops being
     * taken (back to انتظار, missed, skipped, deleted). A dose that never took a unit can never
     * give one back, so toggling the same dose twice cannot invent stock, and nothing is credited
     * for a dose that was never deducted. Returns the medicine whose stock changed, or 0.
     */
    public long moveDose(long doseId, int status) {
        SQLiteDatabase db = getWritableDatabase();
        long medId = 0;
        int old = 0, kind = 0;
        double stocked = 0, doseUnits = 0;
        Cursor c = db.rawQuery("SELECT medId, status, COALESCE(kind,0), COALESCE(stocked,0),"
                + " COALESCE(units,0) FROM doses WHERE id=?", new String[]{String.valueOf(doseId)});
        if (!c.moveToFirst()) {
            c.close();
            return 0;
        }
        medId = c.getLong(0);
        old = c.getInt(1);
        kind = c.getInt(2);
        stocked = c.getDouble(3);
        doseUnits = c.getDouble(4);
        c.close();

        ContentValues v = new ContentValues();
        v.put("status", status);
        if (status == 1) {
            if (old != 1) v.put("takenAt", Sched.nowStamp());
        } else {
            v.put("takenAt", "");
        }

        long changed = 0;
        db.beginTransaction();
        try {
            // kind 1 is a dose taken from the cabinet: that path owns its own quantity.
            if (kind == 0) {
                if (status == 1 && stocked <= 0) {
                    // The amount comes from the medicine, not from a flat one unit: half a tablet
                    // costs half. Never more than what is actually left in the stock.
                    Model.Med m = med(medId);
                    // A tapered course carries its own amount per dose; otherwise the medicine's.
                    double per = doseUnits > 0 ? doseUnits : (m == null ? 1 : m.unitsPerDose);
                    if (m != null && per > 0 && m.inventoryLeft > 0) {
                        double stockBefore = m.inventoryLeft;
                        double take = Math.min(per, m.inventoryLeft);
                        m.inventoryLeft = m.inventoryLeft - take;
                        saveMed(m);
                        logBoxEmptyIfNeeded(m, stockBefore);
                        v.put("stocked", take);
                        changed = medId;
                    }
                } else if (status != 1 && stocked > 0) {
                    Model.Med m = med(medId);
                    if (m != null) {
                        m.inventoryLeft = m.inventoryLeft + stocked;
                        saveMed(m);
                        v.put("stocked", 0.0);
                        changed = medId;
                    }
                }
            }
            db.update("doses", v, "id=?", new String[]{String.valueOf(doseId)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return changed;
    }

    /** Stored status straight from the row, -1 when the dose is gone. */
    /** Delete a dose. One that had taken a unit out of the stock gives it back first. */
    public void deleteDose(long doseId) {
        moveDose(doseId, 0);
        getWritableDatabase().delete("doses", "id=?", new String[]{String.valueOf(doseId)});
    }

    /**
     * A dose that was only a plan: never taken, never marked missed. Records are never touched,
     * so a medicine that ran out cannot invent missed doses and drag the adherence down.
     */
    /**
     * A medicine with no schedule can only ever have doses he actually took. Anything still
     * pending, or already counted missed, was planned by mistake before that rule existed, and
     * it would otherwise drag his adherence down for a dose that was never his to take.
     * Taken doses are real records and are never touched.
     */
    public void dropUnconfirmedDoses(long medId) {
        getWritableDatabase().delete("doses", "medId=? AND status<>1",
                new String[]{String.valueOf(medId)});
    }

    public void dropPendingDoses(long medId) {
        getWritableDatabase().delete("doses", "medId=? AND status=0",
                new String[]{String.valueOf(medId)});
    }

    /** When that dose is scheduled for, as a stamp string; empty when the row is gone. */
    public String doseAt(long doseId) {
        Cursor c = getReadableDatabase().rawQuery("SELECT at FROM doses WHERE id=?",
                new String[]{String.valueOf(doseId)});
        String at = "";
        if (c.moveToFirst()) at = c.isNull(0) ? "" : c.getString(0);
        c.close();
        return at;
    }

    public int rawStatus(long doseId) {
        Cursor c = getReadableDatabase().rawQuery("SELECT status FROM doses WHERE id=?",
                new String[]{String.valueOf(doseId)});
        int s = -1;
        if (c.moveToFirst()) s = c.getInt(0);
        c.close();
        return s;
    }

    /** Every status change goes through {@link #moveDose} so the stock can never drift. */
    public void setDoseStatus(long doseId, int status) {
        moveDose(doseId, status);
    }

    /** Put one dose back exactly as it was, for undo. */
    public void restoreDose(long doseId, int status, String takenAt) {
        ContentValues v = new ContentValues();
        v.put("status", status);
        v.put("takenAt", takenAt == null ? "" : takenAt);
        getWritableDatabase().update("doses", v, "id=?", new String[]{String.valueOf(doseId)});
    }

    public void setDoseStatusAt(long medId, String at, int status) {
        Cursor c = getReadableDatabase().rawQuery("SELECT id FROM doses WHERE medId=? AND at=?",
                new String[]{String.valueOf(medId), at});
        long id = c.moveToFirst() ? c.getLong(0) : 0;
        c.close();
        if (id == 0) {
            ContentValues v = new ContentValues();
            v.put("medId", medId);
            v.put("at", at);
            v.put("status", 0);
            v.put("takenAt", "");
            id = getWritableDatabase().insertWithOnConflict("doses", null, v,
                    SQLiteDatabase.CONFLICT_IGNORE);
            if (id <= 0) {
                Cursor r = getReadableDatabase().rawQuery("SELECT id FROM doses WHERE medId=? AND at=?",
                        new String[]{String.valueOf(medId), at});
                id = r.moveToFirst() ? r.getLong(0) : 0;
                r.close();
            }
        }
        if (id > 0) moveDose(id, status);
    }

    public int[] adherence(Model.Med m) {
        return adherence(m, trackFloor(m));
    }

    public int[] adherence(Model.Med m, String fromDay) {
        int taken = 0, missed = 0, pending = 0;
        // Count up to the end of today: a dose scheduled for next week is not "remaining today",
        // and mixing it into the count made the number disagree with the stock on the card.
        String tomorrow = Sched.day(System.currentTimeMillis() + 24L * 3600L * 1000L) + " 00:00";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT status, COUNT(*) FROM doses WHERE medId=? AND at>=? AND at<?"
                        + " AND COALESCE(kind,0)=0 GROUP BY status",
                new String[]{String.valueOf(m.id), fromDay + " 00:00", tomorrow});
        while (c.moveToNext()) {
            int s = c.getInt(0);
            int n = c.getInt(1);
            if (s == 1) taken += n;
            else if (s == 2 || s == 3) missed += n;
            else pending += n;
        }
        c.close();
        return new int[]{taken, missed, pending};
    }

    /**
     * A pending dose becomes missed once the medicine's own window has passed, not after a fixed
     * two hours: an antibiotic and a blood pressure tablet do not go stale at the same speed.
     */
    public void markOverdue() {
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        List<Long> late = new ArrayList<Long>();
        Cursor c = db.rawQuery("SELECT d.id, d.at, COALESCE(m.missedWindowMin,120),"
                + " COALESCE(NULLIF(m.trackFrom,''), NULLIF(m.startDate,''), ?) AS floor"
                + " FROM doses d JOIN meds m ON m.id = d.medId WHERE d.status=0",
                new String[]{trackingStart()});
        while (c.moveToNext()) {
            String at = c.getString(1) == null ? "" : c.getString(1);
            long ms = Sched.parse(at);
            if (ms <= 0) continue;
            int win = c.getInt(2);
            if (win <= 0) win = 120;
            String floor = c.getString(3) == null ? "" : c.getString(3);
            if (at.compareTo(floor + " 00:00") < 0) continue;
            if (ms < now - win * 60000L) late.add(Long.valueOf(c.getLong(0)));
        }
        c.close();
        if (late.isEmpty()) return;
        db.beginTransaction();
        try {
            for (int i = 0; i < late.size(); i++) {
                db.execSQL("UPDATE doses SET status=2 WHERE id=? AND status=0",
                        new Object[]{late.get(i)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public int missedTotal() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM doses d WHERE d.status IN (2,3)"
                        + " AND d.at >= (SELECT COALESCE(NULLIF(m.trackFrom,''), NULLIF(m.startDate,''), ?) || ' 00:00'"
                        + " FROM meds m WHERE m.id = d.medId)",
                new String[]{trackingStart()});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    // ---------- doctor ----------
    public long saveDoctor(Model.Doctor d) {
        ContentValues v = new ContentValues();
        v.put("name", d.name);
        v.put("specialty", d.specialty);
        v.put("phone", d.phone);
        v.put("lastVisit", d.lastVisit);
        v.put("nextVisit", d.nextVisit);
        v.put("notes", d.notes);
        SQLiteDatabase db = getWritableDatabase();
        if (d.id == 0) {
            v.put("profileId", d.profileId > 0 ? d.profileId : currentProfile());
            d.id = db.insert("doctors", null, v);
        }
        else db.update("doctors", v, "id=?", new String[]{String.valueOf(d.id)});
        return d.id;
    }

    public List<Model.Doctor> doctors() {
        List<Model.Doctor> out = new ArrayList<Model.Doctor>();
        boolean split = split();
        Cursor c = getReadableDatabase().query("doctors", null,
                split ? "COALESCE(profileId,1)=" + currentProfile() : null,
                null, null, null, "name");
        while (c.moveToNext()) {
            Model.Doctor d = new Model.Doctor();
            d.id = c.getLong(c.getColumnIndexOrThrow("id"));
            d.name = str(c, "name");
            d.specialty = str(c, "specialty");
            d.phone = str(c, "phone");
            d.lastVisit = str(c, "lastVisit");
            d.nextVisit = str(c, "nextVisit");
            d.notes = str(c, "notes");
            out.add(d);
        }
        c.close();
        return out;
    }

    public Model.Doctor doctor(long id) {
        for (Model.Doctor d : doctors()) if (d.id == id) return d;
        return null;
    }

    public void deleteDoctor(long id) {
        getWritableDatabase().delete("doctors", "id=?", new String[]{String.valueOf(id)});
    }

    // ---------- symptoms ----------
    public void addSymptom(String text) {
        addSymptom(text, 0);
    }

    public void addSymptom(String text, int severity) {
        ContentValues v = new ContentValues();
        v.put("at", Sched.nowStamp());
        v.put("text", text);
        v.put("severity", severity);
        v.put("profileId", currentProfile());
        getWritableDatabase().insert("symptoms", null, v);
    }

    // ---------- the doctor message: saved messages and the change log ----------

    public long saveConsultation(Model.Consultation c) {
        ContentValues v = new ContentValues();
        v.put("at", c.at);
        v.put("general", c.general);
        v.put("side", c.side);
        v.put("body", c.body);
        v.put("doctorId", c.doctorId);
        if (c.id == 0) {
            v.put("profileId", c.profileId > 0 ? c.profileId : currentProfile());
            c.id = getWritableDatabase().insert("consultations", null, v);
        } else {
            getWritableDatabase().update("consultations", v, "id=?", new String[]{String.valueOf(c.id)});
        }
        return c.id;
    }

    public List<Model.Consultation> consultations() {
        List<Model.Consultation> out = new ArrayList<Model.Consultation>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, at, general, side, body, doctorId FROM consultations ORDER BY at DESC, id DESC", null);
        while (c.moveToNext()) {
            Model.Consultation k = new Model.Consultation();
            k.id = c.getLong(0);
            k.at = c.isNull(1) ? "" : c.getString(1);
            k.general = c.isNull(2) ? "" : c.getString(2);
            k.side = c.isNull(3) ? "" : c.getString(3);
            k.body = c.isNull(4) ? "" : c.getString(4);
            k.doctorId = c.getLong(5);
            out.add(k);
        }
        c.close();
        return out;
    }

    public Model.Consultation lastConsultation() {
        List<Model.Consultation> all = consultations();
        return all.isEmpty() ? null : all.get(0);
    }

    public void deleteConsultation(long id) {
        getWritableDatabase().delete("consultations", "id=?", new String[]{String.valueOf(id)});
    }

    /** A change worth telling the doctor about, stamped when it happened. */
    /** The box ran out on a course that ends with it: keep the day for the doctor message. */
    public void logBoxEmptyIfNeeded(Model.Med m, double before) {
        try {
            if (m == null) return;
            if (m.stopWhenEmpty == 1 && m.stockTracked == 1 && before > 0 && m.inventoryLeft <= 0) {
                addEvent(m.id, m.name, "empty", "");
            }
        } catch (Throwable ignored) {
        }
    }

    // ---------- purchases ----------
    /** One box bought: the stock went up and the money is on record for the expense file. */
    public long addPurchase(long medId, String name, double boxes, double units, double amount) {
        ContentValues v = new ContentValues();
        v.put("at", Sched.today());
        v.put("medId", medId);
        v.put("name", name == null ? "" : name);
        v.put("boxes", boxes);
        v.put("units", units);
        v.put("amount", amount);
        v.put("profileId", currentProfile());
        return getWritableDatabase().insert("purchases", null, v);
    }

    public List<Model.Purchase> purchases() {
        List<Model.Purchase> out = new ArrayList<Model.Purchase>();
        String where = split() ? "profileId=" + currentProfile() : null;
        Cursor c = getReadableDatabase().query("purchases", null, where, null, null, null, "at DESC, id DESC");
        while (c.moveToNext()) {
            Model.Purchase p = new Model.Purchase();
            p.id = c.getLong(c.getColumnIndexOrThrow("id"));
            p.at = c.getString(c.getColumnIndexOrThrow("at")) == null ? "" : c.getString(c.getColumnIndexOrThrow("at"));
            int mi = c.getColumnIndex("medId");
            p.medId = mi < 0 ? 0 : c.getLong(mi);
            int ni = c.getColumnIndex("name");
            p.name = ni < 0 || c.isNull(ni) ? "" : c.getString(ni);
            int bi = c.getColumnIndex("boxes");
            p.boxes = bi < 0 ? 0 : c.getDouble(bi);
            int ui = c.getColumnIndex("units");
            p.units = ui < 0 ? 0 : c.getDouble(ui);
            int ai = c.getColumnIndex("amount");
            p.amount = ai < 0 ? 0 : c.getDouble(ai);
            out.add(p);
        }
        c.close();
        return out;
    }

    /** The day he last bought that medicine, empty when he never did. */
    public String lastPurchaseDay(long medId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT at FROM purchases WHERE medId=? ORDER BY at DESC, id DESC LIMIT 1",
                new String[]{String.valueOf(medId)});
        String at = c.moveToFirst() && !c.isNull(0) ? c.getString(0) : "";
        c.close();
        return at;
    }

    public void addEvent(long medId, String name, String kind, String note) {
        try {
            ContentValues v = new ContentValues();
            v.put("medId", medId);
            v.put("name", name == null ? "" : name);
            v.put("at", Sched.nowStamp());
            v.put("kind", kind);
            v.put("note", note == null ? "" : note);
            v.put("profileId", currentProfile());
            getWritableDatabase().insert("med_events", null, v);
        } catch (Throwable ignored) {
        }
    }

    public List<Model.Event> events(String fromDay) {
        List<Model.Event> out = new ArrayList<Model.Event>();
        String from = (fromDay == null || fromDay.length() < 10) ? "0000-01-01" : fromDay;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, medId, name, at, kind, note FROM med_events WHERE at>=? ORDER BY at ASC",
                new String[]{from});
        while (c.moveToNext()) {
            Model.Event e = new Model.Event();
            e.id = c.getLong(0);
            e.medId = c.getLong(1);
            e.name = c.isNull(2) ? "" : c.getString(2);
            e.at = c.isNull(3) ? "" : c.getString(3);
            e.kind = c.isNull(4) ? "" : c.getString(4);
            e.note = c.isNull(5) ? "" : c.getString(5);
            out.add(e);
        }
        c.close();
        return out;
    }

    /** Doses taken and missed between two days, inclusive. Pending doses are not counted. */
    public int[] adherenceBetween(String fromDay, String toDay) {
        int[] out = new int[]{0, 0};
        try {
            Cursor c = getReadableDatabase().rawQuery(
                    "SELECT status, COUNT(*) FROM doses WHERE at>=? AND at<=? AND status IN (1,2) GROUP BY status",
                    new String[]{fromDay + " 00:00", toDay + " 23:59"});
            while (c.moveToNext()) {
                if (c.getInt(0) == 1) out[0] = c.getInt(1);
                else out[1] = c.getInt(1);
            }
            c.close();
        } catch (Throwable ignored) {
        }
        return out;
    }

    public List<Model.Symptom> symptomsBetween(String fromDay, String toDay) {
        List<Model.Symptom> out = new ArrayList<Model.Symptom>();
        try {
            Cursor c = getReadableDatabase().rawQuery(
                    "SELECT id, at, text, COALESCE(severity,0) FROM symptoms WHERE at>=? AND at<=? ORDER BY at ASC",
                    new String[]{fromDay, toDay + " 23:59"});
            while (c.moveToNext()) {
                Model.Symptom s = new Model.Symptom();
                s.id = c.getLong(0);
                s.at = c.isNull(1) ? "" : c.getString(1);
                s.text = c.isNull(2) ? "" : c.getString(2);
                s.severity = c.getInt(3);
                out.add(s);
            }
            c.close();
        } catch (Throwable ignored) {
        }
        return out;
    }

    public List<Model.Symptom> symptoms(int limit) {
        List<Model.Symptom> out = new ArrayList<Model.Symptom>();
        boolean split = split();
        Cursor c = getReadableDatabase().query("symptoms", null,
                split ? "COALESCE(profileId,1)=" + currentProfile() : null,
                null, null, null, "at DESC", String.valueOf(limit));
        while (c.moveToNext()) {
            Model.Symptom s = new Model.Symptom();
            s.id = c.getLong(c.getColumnIndexOrThrow("id"));
            s.at = str(c, "at");
            s.text = str(c, "text");
            s.severity = c.getColumnIndex("severity") < 0 ? 0 : c.getInt(c.getColumnIndex("severity"));
            s.profileId = c.getColumnIndex("profileId") < 0 ? 1 : c.getLong(c.getColumnIndex("profileId"));
            out.add(s);
        }
        c.close();
        return out;
    }

    public void deleteSymptom(long id) {
        getWritableDatabase().delete("symptoms", "id=?", new String[]{String.valueOf(id)});
    }

    // ---------- photos ----------
    public void addPhoto(String path, String label) {
        ContentValues v = new ContentValues();
        v.put("at", Sched.nowStamp());
        v.put("path", path);
        v.put("label", label);
        v.put("profileId", currentProfile());
        getWritableDatabase().insert("photos", null, v);
    }

    public List<Model.Photo> photos() {
        List<Model.Photo> out = new ArrayList<Model.Photo>();
        boolean split = split();
        Cursor c = getReadableDatabase().query("photos", null,
                split ? "COALESCE(profileId,1)=" + currentProfile() : null,
                null, null, null, "at DESC");
        while (c.moveToNext()) {
            Model.Photo p = new Model.Photo();
            p.id = c.getLong(c.getColumnIndexOrThrow("id"));
            p.at = str(c, "at");
            p.path = str(c, "path");
            p.label = str(c, "label");
            out.add(p);
        }
        c.close();
        return out;
    }

    public void deletePhoto(Model.Photo p) {
        getWritableDatabase().delete("photos", "id=?", new String[]{String.valueOf(p.id)});
        try {
            new java.io.File(p.path).delete();
        } catch (Throwable ignored) {
        }
    }
}
