package com.eslam.dawaya.plus;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * The expense file «فلوسي» reads: the medicines he takes, what is left, and every box he paid for.
 * Built only from what the app already knows, written where he chooses, and never sent anywhere.
 */
public final class Export {

    private Export() { }

    public static String json(Context c) throws Exception {
        Db db = Db.get(c);
        JSONObject root = new JSONObject();
        root.put("format", "floosy-medicines");
        root.put("version", 1);
        root.put("exported_at", stampNow());

        JSONArray medicines = new JSONArray();
        for (Model.Med m : db.meds(0)) {
            if (m.active != 1) continue;
            List<Model.Time> ts = db.times(m.id);
            boolean stopped = db.isStopped(m);
            // He chose to end this course with the box that is still in his hand: it is not
            // running on afterwards, so nothing renews it even though the box is not empty yet.
            boolean ending = !stopped && m.stopWhenEmpty == 1 && m.stockTracked == 1;
            JSONObject o = new JSONObject();
            o.put("name", m.name);
            // Three states: active (running), ending (this box is the last one), stopped (paused,
            // out of boxes, or past its end date). The last two never carry a next purchase.
            o.put("status", stopped ? "stopped" : (ending ? "ending" : "active"));
            o.put("stock", num(m.inventoryLeft));
            o.put("price_per_box", m.priceBox > 0 ? num(m.priceBox) : JSONObject.NULL);
            int perBox = m.packStrips * m.packTabs;
            o.put("box_units", perBox > 0 ? num(perBox) : JSONObject.NULL);
            // The real daily average, not the count of reminders: an every-other-day course is
            // 0.5, an every-third-day one is 0.33. The wallet app and the app's own "enough for
            // N days" both divide the balance by this, so a 13-tablet every-other-day box lasts
            // 26 days in both places.
            o.put("doses_per_day", num(round2(Stock.dosesPerDay(m, ts))));
            JSONArray times = new JSONArray();
            for (Model.Time t : ts) times.put(two(t.hour) + ":" + two(t.minute));
            o.put("dose_times", times);
            String runOut = (stopped || ending) ? "" : Stock.runOutDay(c, m);
            o.put("next_purchase", runOut.length() >= 10 ? runOut : JSONObject.NULL);
            String lastBuy = db.lastPurchaseDay(m.id);
            o.put("last_purchase", lastBuy.length() >= 10 ? lastBuy : JSONObject.NULL);
            medicines.put(o);
        }
        root.put("medicines", medicines);

        JSONArray purchases = new JSONArray();
        for (Model.Purchase p : db.purchases()) {
            JSONObject o = new JSONObject();
            o.put("date", p.at);
            o.put("name", p.name);
            o.put("boxes", num(p.boxes));
            // A box he bought without recording a price stays empty rather than reading as free.
            o.put("amount", p.amount > 0 ? num(p.amount) : JSONObject.NULL);
            purchases.put(o);
        }
        root.put("purchases", purchases);
        return root.toString(2);
    }

    /** The suggested file name, with the day it was written. */
    public static String fileName() {
        return "dawaya-medicines-" + Sched.today() + ".json";
    }

    /** Two decimals: 0.5 stays 0.5, a third of a dose becomes 0.33. */
    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /** 6, not 6.0; 12.5 stays 12.5. */
    private static Object num(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.001) return Integer.valueOf((int) Math.rint(v));
        return Double.valueOf(v);
    }

    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    private static String stampNow() {
        Calendar c = Calendar.getInstance();
        String base = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(c.getTime());
        int mins = (c.get(Calendar.ZONE_OFFSET) + c.get(Calendar.DST_OFFSET)) / 60000;
        String sign = mins < 0 ? "-" : "+";
        mins = Math.abs(mins);
        return base + sign + two(mins / 60) + ":" + two(mins % 60);
    }
}
