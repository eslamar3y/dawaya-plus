package com.eslam.dawaya.plus;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * One file that holds everything: medicines, schedules and their versions, the whole dose log,
 * doctors, symptom notes and the prescription images.
 *
 * The file is encrypted with a password the user chooses. Nothing leaves the phone unless the user
 * shares the file himself, and without the password the file is unreadable.
 */
public final class Backup {

    private static final String MAGIC = "DWY1";
    private static final String PREFS = "dawaya";
    private static final String LAST = "backup_last_at";
    private static final int ITER = 120000;
    public static final int FORMAT = 2;

    private Backup() { }

    // ---------- small readers ----------

    private static String s(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        if (i < 0) return "";
        String v = c.getString(i);
        return v == null ? "" : v;
    }

    private static int n(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 ? 0 : c.getInt(i);
    }

    private static double d(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 ? 0 : c.getDouble(i);
    }

    // ---------- export ----------

    public static String exportJson(Context c) throws Exception {
        SQLiteDatabase db = Db.get(c).raw();
        JSONObject root = new JSONObject();
        root.put("app", "dawaya");
        root.put("format", FORMAT);
        root.put("exported", Sched.nowStamp());

        // Profiles travel first so every row below can point at one by index.
        JSONArray profs = new JSONArray();
        List<Long> pids = new ArrayList<Long>();
        Cursor prc = db.rawQuery("SELECT id, name, createdAt FROM profiles ORDER BY id", null);
        while (prc.moveToNext()) {
            pids.add(Long.valueOf(prc.getLong(0)));
            JSONObject o = new JSONObject();
            o.put("name", s(prc, "name"));
            o.put("createdAt", s(prc, "createdAt"));
            profs.put(o);
        }
        prc.close();
        if (profs.length() == 0) {
            pids.add(Long.valueOf(1));
            JSONObject o = new JSONObject();
            o.put("name", "أنا");
            o.put("createdAt", "");
            profs.put(o);
        }
        root.put("profiles", profs);
        int currentProfile = pids.indexOf(Long.valueOf(Db.get(c).currentProfile()));
        root.put("currentProfile", currentProfile < 0 ? 0 : currentProfile);

        // Doctor ids are rebuilt on restore, so a medicine points at its doctor by position.
        List<Long> dids = new ArrayList<Long>();
        Cursor dq = db.rawQuery("SELECT id FROM doctors ORDER BY id", null);
        while (dq.moveToNext()) dids.add(Long.valueOf(dq.getLong(0)));
        dq.close();

        JSONArray meds = new JSONArray();
        List<Long> ids = new ArrayList<Long>();
        Cursor mc = db.rawQuery("SELECT * FROM meds ORDER BY id", null);
        while (mc.moveToNext()) {
            long id = mc.getLong(mc.getColumnIndex("id"));
            ids.add(Long.valueOf(id));
            JSONObject o = new JSONObject();
            o.put("name", s(mc, "name"));
            o.put("dose", s(mc, "dose"));
            o.put("mode", n(mc, "mode"));
            o.put("everyHours", n(mc, "everyHours"));
            o.put("weekdays", n(mc, "weekdays"));
            o.put("startDate", s(mc, "startDate"));
            o.put("durationDays", n(mc, "durationDays"));
            o.put("endDate", s(mc, "endDate"));
            o.put("inventoryLeft", d(mc, "inventoryLeft"));
            o.put("priceBox", d(mc, "priceBox"));
            o.put("unitsPerDose", d(mc, "unitsPerDose"));
            o.put("doseUnclear", n(mc, "doseUnclear"));
            o.put("threshold", n(mc, "threshold"));
            o.put("doctorId", n(mc, "doctorId"));
            int di = dids.indexOf(Long.valueOf(n(mc, "doctorId")));
            o.put("doctor", di < 0 ? -1 : di);
            o.put("notes", s(mc, "notes"));
            o.put("active", n(mc, "active"));
            o.put("trackFrom", s(mc, "trackFrom"));
            o.put("pausedUntil", s(mc, "pausedUntil"));
            o.put("packStrips", n(mc, "packStrips"));
            o.put("packTabs", n(mc, "packTabs"));
            o.put("kind", n(mc, "kind"));
            o.put("useFor", s(mc, "useFor"));
            o.put("unit", s(mc, "unit"));
            o.put("asNeeded", n(mc, "asNeeded"));
            o.put("maxPerDay", n(mc, "maxPerDay"));
            o.put("favourite", n(mc, "favourite"));
            o.put("missedWindowMin", n(mc, "missedWindowMin"));
            o.put("food", n(mc, "food"));
            o.put("minGapMin", n(mc, "minGapMin"));
            o.put("expiry", s(mc, "expiry"));
            o.put("openedAt", s(mc, "openedAt"));
            o.put("everyDays", n(mc, "everyDays"));
            o.put("stopWhenEmpty", n(mc, "stopWhenEmpty"));
            o.put("stockTracked", n(mc, "stockTracked"));
            o.put("taperPlan", s(mc, "taperPlan"));
            int pi = pids.indexOf(Long.valueOf(n(mc, "profileId")));
            o.put("profile", pi < 0 ? 0 : pi);

            JSONArray ts = new JSONArray();
            Cursor tc = db.rawQuery("SELECT hour, minute FROM times WHERE medId=? ORDER BY hour, minute",
                    new String[]{String.valueOf(id)});
            while (tc.moveToNext()) {
                JSONObject t = new JSONObject();
                t.put("h", tc.getInt(0));
                t.put("m", tc.getInt(1));
                ts.put(t);
            }
            tc.close();
            o.put("times", ts);

            JSONArray vs = new JSONArray();
            Cursor vc = db.rawQuery("SELECT * FROM versions WHERE medId=? ORDER BY startDay",
                    new String[]{String.valueOf(id)});
            while (vc.moveToNext()) {
                long vid = vc.getLong(vc.getColumnIndex("id"));
                JSONObject v = new JSONObject();
                v.put("vid", vid);
                v.put("startDay", s(vc, "startDay"));
                v.put("endDay", s(vc, "endDay"));
                v.put("mode", n(vc, "mode"));
                v.put("everyHours", n(vc, "everyHours"));
                v.put("weekdays", n(vc, "weekdays"));
                v.put("doseText", s(vc, "doseText"));
                JSONArray vt = new JSONArray();
                Cursor vtc = db.rawQuery(
                        "SELECT hour, minute FROM version_times WHERE versionId=? ORDER BY hour, minute",
                        new String[]{String.valueOf(vid)});
                while (vtc.moveToNext()) {
                    JSONObject t = new JSONObject();
                    t.put("h", vtc.getInt(0));
                    t.put("m", vtc.getInt(1));
                    vt.put(t);
                }
                vtc.close();
                v.put("times", vt);
                vs.put(v);
            }
            vc.close();
            o.put("versions", vs);
            meds.put(o);
        }
        mc.close();
        root.put("meds", meds);

        JSONArray doses = new JSONArray();
        Cursor dc = db.rawQuery("SELECT * FROM doses ORDER BY at", null);
        while (dc.moveToNext()) {
            int idx = ids.indexOf(Long.valueOf(dc.getLong(dc.getColumnIndex("medId"))));
            if (idx < 0) continue;
            JSONObject o = new JSONObject();
            o.put("m", idx);
            o.put("at", s(dc, "at"));
            o.put("st", n(dc, "status"));
            o.put("taken", s(dc, "takenAt"));
            o.put("stocked", d(dc, "stocked"));
            o.put("bulk", n(dc, "bulkMarked"));
            o.put("prev", n(dc, "prevStatus"));
            o.put("kind", n(dc, "kind"));
            o.put("units", d(dc, "units"));
            o.put("vid", dc.getLong(dc.getColumnIndex("versionId")));
            doses.put(o);
        }
        dc.close();
        root.put("doses", doses);

        JSONArray buys = new JSONArray();
        Cursor buyc = db.rawQuery("SELECT * FROM purchases ORDER BY at, id", null);
        while (buyc.moveToNext()) {
            // A purchase whose medicine was deleted is still money he spent, so it travels with
            // m = -1 instead of being dropped.
            int idx = ids.indexOf(Long.valueOf(buyc.getLong(buyc.getColumnIndex("medId"))));
            JSONObject o = new JSONObject();
            o.put("m", idx);
            o.put("at", s(buyc, "at"));
            o.put("name", s(buyc, "name"));
            o.put("boxes", d(buyc, "boxes"));
            o.put("units", d(buyc, "units"));
            o.put("amount", d(buyc, "amount"));
            int pi = pids.indexOf(Long.valueOf(n(buyc, "profileId")));
            o.put("profile", pi < 0 ? 0 : pi);
            buys.put(o);
        }
        buyc.close();
        root.put("purchases", buys);

        JSONArray docs = new JSONArray();
        Cursor rc = db.rawQuery("SELECT * FROM doctors ORDER BY id", null);
        while (rc.moveToNext()) {
            JSONObject o = new JSONObject();
            o.put("name", s(rc, "name"));
            o.put("specialty", s(rc, "specialty"));
            o.put("phone", s(rc, "phone"));
            o.put("lastVisit", s(rc, "lastVisit"));
            o.put("nextVisit", s(rc, "nextVisit"));
            o.put("notes", s(rc, "notes"));
            int pi = pids.indexOf(Long.valueOf(n(rc, "profileId")));
            o.put("profile", pi < 0 ? 0 : pi);
            docs.put(o);
        }
        rc.close();
        root.put("doctors", docs);

        JSONArray syms = new JSONArray();
        Cursor sc = db.rawQuery("SELECT at, text, severity, profileId FROM symptoms ORDER BY at", null);
        while (sc.moveToNext()) {
            JSONObject o = new JSONObject();
            o.put("at", s(sc, "at"));
            o.put("text", s(sc, "text"));
            o.put("severity", n(sc, "severity"));
            int pi = pids.indexOf(Long.valueOf(n(sc, "profileId")));
            o.put("profile", pi < 0 ? 0 : pi);
            syms.put(o);
        }
        sc.close();
        root.put("symptoms", syms);

        // The prescription images travel inside the file, so one file really is the whole app.
        JSONArray pics = new JSONArray();
        Cursor pc = db.rawQuery("SELECT at, path, label, profileId FROM photos ORDER BY at", null);
        while (pc.moveToNext()) {
            String path = s(pc, "path");
            JSONObject o = new JSONObject();
            o.put("at", s(buyc, "at"));
            o.put("label", s(pc, "label"));
            int ppi = pids.indexOf(Long.valueOf(n(pc, "profileId")));
            o.put("profile", ppi < 0 ? 0 : ppi);
            try {
                File f = new File(path);
                if (f.exists() && f.length() > 0 && f.length() < 12L * 1024 * 1024) {
                    byte[] b = new byte[(int) f.length()];
                    FileInputStream in = new FileInputStream(f);
                    try {
                        int off = 0;
                        while (off < b.length) {
                            int r = in.read(b, off, b.length - off);
                            if (r <= 0) break;
                            off += r;
                        }
                    } finally {
                        in.close();
                    }
                    o.put("data", Base64.encodeToString(b, Base64.NO_WRAP));
                }
            } catch (Throwable ignored) {
            }
            pics.put(o);
        }
        pc.close();
        root.put("photos", pics);

        return root.toString(1);
    }

    private static int clampIndex(int i, int len) {
        if (len <= 0) return 0;
        if (i < 0) return 0;
        return i >= len ? len - 1 : i;
    }

    // ---------- import ----------

    /** Replaces everything on this phone with the file's contents. Returns doses restored. */
    public static int importJson(Context c, String json) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray meds = root.optJSONArray("meds");
        if (meds == null) throw new Exception("not a dawaya backup");
        SQLiteDatabase db = Db.get(c).raw();
        int doseCount = 0;
        db.beginTransaction();
        try {
            db.delete("doses", null, null);
            db.delete("purchases", null, null);
            db.delete("times", null, null);
            db.delete("version_times", null, null);
            db.delete("versions", null, null);
            db.delete("meds", null, null);
            db.delete("profiles", null, null);
            db.delete("doctors", null, null);
            db.delete("symptoms", null, null);
            db.delete("photos", null, null);

            // Profiles first: every restored row needs a real id to belong to.
            JSONArray profs = root.optJSONArray("profiles");
            long[] pmap = new long[profs == null || profs.length() == 0 ? 1 : profs.length()];
            if (profs == null || profs.length() == 0) {
                ContentValues pv = new ContentValues();
                pv.put("name", "أنا");
                pv.put("createdAt", Sched.nowStamp());
                pmap[0] = db.insert("profiles", null, pv);
            } else {
                for (int i = 0; i < profs.length(); i++) {
                    JSONObject po = profs.getJSONObject(i);
                    ContentValues pv = new ContentValues();
                    String pn = po.optString("name", "");
                    pv.put("name", pn.length() == 0 ? "أنا" : pn);
                    pv.put("createdAt", po.optString("createdAt", Sched.nowStamp()));
                    pmap[i] = db.insert("profiles", null, pv);
                }
            }
            if (pmap.length == 0) pmap = new long[]{1};

            long[] map = new long[meds.length()];
            int[] medDoctor = new int[meds.length()];
            java.util.HashMap<Long, Long> vmap = new java.util.HashMap<Long, Long>();
            for (int i = 0; i < meds.length(); i++) {
                JSONObject o = meds.getJSONObject(i);
                ContentValues v = new ContentValues();
                v.put("name", o.optString("name", ""));
                v.put("dose", o.optString("dose", ""));
                v.put("mode", o.optInt("mode", 0));
                v.put("everyHours", o.optInt("everyHours", 8));
                v.put("weekdays", o.optInt("weekdays", 127));
                v.put("startDate", o.optString("startDate", ""));
                v.put("durationDays", o.optInt("durationDays", 0));
                v.put("endDate", o.optString("endDate", ""));
                v.put("inventoryLeft", o.optDouble("inventoryLeft", 0));
                v.put("unitsPerDose", o.optDouble("unitsPerDose", 1));
                v.put("doseUnclear", o.optInt("doseUnclear", 0));
                v.put("threshold", o.optInt("threshold", 7));
                v.put("doctorId", 0);
                medDoctor[i] = o.optInt("doctor", -1);
                v.put("notes", o.optString("notes", ""));
                v.put("active", o.optInt("active", 1));
                v.put("trackFrom", o.optString("trackFrom", ""));
                v.put("pausedUntil", o.optString("pausedUntil", ""));
                v.put("packStrips", o.optInt("packStrips", 0));
                v.put("packTabs", o.optInt("packTabs", 0));
                v.put("kind", o.optInt("kind", 0));
                v.put("useFor", o.optString("useFor", ""));
                v.put("unit", o.optString("unit", ""));
                v.put("asNeeded", o.optInt("asNeeded", 0));
                v.put("maxPerDay", o.optInt("maxPerDay", 0));
                v.put("favourite", o.optInt("favourite", 0));
                v.put("missedWindowMin", o.optInt("missedWindowMin", 120));
                v.put("food", o.optInt("food", 0));
                v.put("minGapMin", o.optInt("minGapMin", 0));
                v.put("expiry", o.optString("expiry", ""));
                v.put("openedAt", o.optString("openedAt", ""));
                v.put("everyDays", o.optInt("everyDays", 1));
                if (Db.hasColumn(db, "meds", "stopWhenEmpty")) v.put("stopWhenEmpty", o.optInt("stopWhenEmpty", 0));
                if (Db.hasColumn(db, "meds", "stockTracked")) v.put("stockTracked", o.optInt("stockTracked", 0));
                if (Db.hasColumn(db, "meds", "priceBox")) v.put("priceBox", o.optDouble("priceBox", 0));
                v.put("taperPlan", o.optString("taperPlan", ""));
                v.put("profileId", pmap[clampIndex(o.optInt("profile", 0), pmap.length)]);
                long id = db.insert("meds", null, v);
                map[i] = id;

                JSONArray ts = o.optJSONArray("times");
                if (ts != null) {
                    for (int k = 0; k < ts.length(); k++) {
                        JSONObject t = ts.getJSONObject(k);
                        ContentValues tv = new ContentValues();
                        tv.put("medId", id);
                        tv.put("hour", t.optInt("h", 8));
                        tv.put("minute", t.optInt("m", 0));
                        db.insert("times", null, tv);
                    }
                }

                JSONArray vs = o.optJSONArray("versions");
                if (vs != null) {
                    for (int k = 0; k < vs.length(); k++) {
                        JSONObject vo = vs.getJSONObject(k);
                        ContentValues vv = new ContentValues();
                        vv.put("medId", id);
                        vv.put("startDay", vo.optString("startDay", ""));
                        vv.put("endDay", vo.optString("endDay", ""));
                        vv.put("mode", vo.optInt("mode", 0));
                        vv.put("everyHours", vo.optInt("everyHours", 8));
                        vv.put("weekdays", vo.optInt("weekdays", 127));
                        vv.put("doseText", vo.optString("doseText", ""));
                        long vid = db.insert("versions", null, vv);
                        vmap.put(Long.valueOf(vo.optLong("vid", 0)), Long.valueOf(vid));
                        JSONArray vt = vo.optJSONArray("times");
                        if (vt != null) {
                            for (int j = 0; j < vt.length(); j++) {
                                JSONObject t = vt.getJSONObject(j);
                                ContentValues tv = new ContentValues();
                                tv.put("versionId", vid);
                                tv.put("hour", t.optInt("h", 8));
                                tv.put("minute", t.optInt("m", 0));
                                db.insert("version_times", null, tv);
                            }
                        }
                    }
                }
            }

            JSONArray doses = root.optJSONArray("doses");
            if (doses != null) {
                for (int i = 0; i < doses.length(); i++) {
                    JSONObject o = doses.getJSONObject(i);
                    int mi = o.optInt("m", -1);
                    if (mi < 0 || mi >= map.length) continue;
                    ContentValues v = new ContentValues();
                    v.put("medId", map[mi]);
                    v.put("at", o.optString("at", ""));
                    v.put("status", o.optInt("st", 0));
                    v.put("takenAt", o.optString("taken", ""));
                    v.put("stocked", o.optDouble("stocked", 0));
                    v.put("bulkMarked", o.optInt("bulk", 0));
                    v.put("prevStatus", o.optInt("prev", 0));
                    v.put("kind", o.optInt("kind", 0));
                    v.put("units", o.optDouble("units", 0));
                    // Keep every dose tied to the schedule version it came from, so the history
                    // still shows where a dose change took effect.
                    Long nv = vmap.get(Long.valueOf(o.optLong("vid", 0)));
                    v.put("versionId", nv == null ? 0 : nv.longValue());
                    long r = db.insertWithOnConflict("doses", null, v, SQLiteDatabase.CONFLICT_IGNORE);
                    if (r > 0) doseCount++;
                }
            }

            JSONArray buys = root.optJSONArray("purchases");
            if (buys != null) {
                for (int i = 0; i < buys.length(); i++) {
                    JSONObject o = buys.getJSONObject(i);
                    ContentValues v = new ContentValues();
                    int mi = o.optInt("m", -1);
                    v.put("medId", mi >= 0 && mi < map.length ? map[mi] : 0);
                    v.put("at", o.optString("at", ""));
                    v.put("name", o.optString("name", ""));
                    v.put("boxes", o.optDouble("boxes", 0));
                    v.put("units", o.optDouble("units", 0));
                    v.put("amount", o.optDouble("amount", 0));
                    v.put("profileId", pmap[clampIndex(o.optInt("profile", 0), pmap.length)]);
                    db.insert("purchases", null, v);
                }
            }

            JSONArray docs = root.optJSONArray("doctors");
            long[] dmap = new long[docs == null ? 0 : docs.length()];
            if (docs != null) {
                for (int i = 0; i < docs.length(); i++) {
                    JSONObject o = docs.getJSONObject(i);
                    ContentValues v = new ContentValues();
                    v.put("name", o.optString("name", ""));
                    v.put("specialty", o.optString("specialty", ""));
                    v.put("phone", o.optString("phone", ""));
                    v.put("lastVisit", o.optString("lastVisit", ""));
                    v.put("nextVisit", o.optString("nextVisit", ""));
                    v.put("notes", o.optString("notes", ""));
                    v.put("profileId", pmap[clampIndex(o.optInt("profile", 0), pmap.length)]);
                    dmap[i] = db.insert("doctors", null, v);
                }
            }

            // Now that the doctors exist, give each medicine its own back.
            if (docs != null) {
                for (int i = 0; i < medDoctor.length; i++) {
                    int di = medDoctor[i];
                    if (di < 0 || di >= dmap.length || dmap[di] == 0) continue;
                    ContentValues dv = new ContentValues();
                    dv.put("doctorId", dmap[di]);
                    db.update("meds", dv, "id=?", new String[]{String.valueOf(map[i])});
                }
            }

            JSONArray syms = root.optJSONArray("symptoms");
            if (syms != null) {
                for (int i = 0; i < syms.length(); i++) {
                    JSONObject o = syms.getJSONObject(i);
                    ContentValues v = new ContentValues();
                    v.put("at", o.optString("at", ""));
                    v.put("text", o.optString("text", ""));
                    v.put("severity", o.optInt("severity", 0));
                    v.put("profileId", pmap[clampIndex(o.optInt("profile", 0), pmap.length)]);
                    db.insert("symptoms", null, v);
                }
            }

            JSONArray pics = root.optJSONArray("photos");
            if (pics != null) {
                File dir = new File(c.getFilesDir(), "photos");
                if (!dir.exists()) dir.mkdirs();
                for (int i = 0; i < pics.length(); i++) {
                    JSONObject o = pics.getJSONObject(i);
                    String data = o.optString("data", "");
                    String path = "";
                    if (data.length() > 0) {
                        try {
                            byte[] b = Base64.decode(data, Base64.NO_WRAP);
                            File f = new File(dir, "restored-" + System.currentTimeMillis() + "-" + i + ".jpg");
                            FileOutputStream out = new FileOutputStream(f);
                            try {
                                out.write(b);
                            } finally {
                                out.close();
                            }
                            path = f.getAbsolutePath();
                        } catch (Throwable ignored) {
                        }
                    }
                    ContentValues v = new ContentValues();
                    v.put("at", o.optString("at", ""));
                    v.put("path", path);
                    v.put("label", o.optString("label", ""));
                    v.put("profileId", pmap[clampIndex(o.optInt("profile", 0), pmap.length)]);
                    db.insert("photos", null, v);
                }
            }
            int cur = clampIndex(root.optInt("currentProfile", 0), pmap.length);
            Db.get(c).setCurrentProfile(pmap[cur]);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        markBackedUp(c, false);
        return doseCount;
    }

    // ---------- encryption ----------

    /** The file on disk: DWY1, then salt, then the nonce, then the encrypted JSON. */
    public static byte[] seal(String json, String password) throws Exception {
        byte[] salt = new byte[16];
        byte[] iv = new byte[12];
        java.security.SecureRandom rnd = new java.security.SecureRandom();
        rnd.nextBytes(salt);
        rnd.nextBytes(iv);
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.ENCRYPT_MODE, key(password, salt), new GCMParameterSpec(128, iv));
        byte[] body = ci.doFinal(json.getBytes("UTF-8"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(MAGIC.getBytes("UTF-8"));
        out.write(salt);
        out.write(iv);
        out.write(body);
        return out.toByteArray();
    }

    public static String open(byte[] blob, String password) throws Exception {
        if (blob == null || blob.length < 4 + 16 + 12 + 16) throw new Exception("الملف مش مقروء");
        String magic = new String(blob, 0, 4, "UTF-8");
        if (!MAGIC.equals(magic)) throw new Exception("ده مش ملف نسخة احتياطية من دوايا");
        byte[] salt = new byte[16];
        byte[] iv = new byte[12];
        System.arraycopy(blob, 4, salt, 0, 16);
        System.arraycopy(blob, 20, iv, 0, 12);
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.DECRYPT_MODE, key(password, salt), new GCMParameterSpec(128, iv));
        byte[] plain = ci.doFinal(blob, 32, blob.length - 32);
        return new String(plain, "UTF-8");
    }

    private static SecretKeySpec key(String password, byte[] salt) throws Exception {
        String alg = Build.VERSION.SDK_INT >= 26 ? "PBKDF2WithHmacSHA256" : "PBKDF2WithHmacSHA1";
        SecretKeyFactory f = SecretKeyFactory.getInstance(alg);
        byte[] raw = f.generateSecret(new PBEKeySpec(password.toCharArray(), salt, ITER, 256))
                .getEncoded();
        return new SecretKeySpec(raw, "AES");
    }

    // ---------- the monthly reminder ----------

    public static long lastBackupAt(Context c) {
        return c.getSharedPreferences(PREFS, 0).getLong(LAST, 0);
    }

    public static void markBackedUp(Context c, boolean now) {
        c.getSharedPreferences(PREFS, 0).edit()
                .putLong(LAST, now ? System.currentTimeMillis() : lastBackupAt(c)).apply();
    }

    public static void markExported(Context c) {
        c.getSharedPreferences(PREFS, 0).edit()
                .putLong(LAST, System.currentTimeMillis()).apply();
    }

    /** True when there is no backup at all, or the last one is more than 30 days old. */
    public static boolean due(Context c) {
        long last = lastBackupAt(c);
        if (last == 0) return true;
        return System.currentTimeMillis() - last > 30L * 24 * 3600 * 1000;
    }

    public static String dueText(Context c) {
        long last = lastBackupAt(c);
        if (last == 0) return "لسه ما عملتش نسخة احتياطية";
        return "آخر نسخة: " + Sched.pretty(Sched.stamp(last));
    }
}
