package com.eslam.dawaya.plus;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationManager;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Prayer times, worked out on the device with no network and no server.
 *
 * The sun's declination and the equation of time are computed for the day and the place, and each
 * prayer is an hour angle from solar noon: an angle under the horizon for Fajr and Isha, the
 * shadow ratio for Asr, and the horizon itself for Maghrib. Nothing is downloaded, so the widget
 * keeps working with the phone offline.
 */
public final class Prayer {

    private Prayer() { }

    /** The five prayers, in order. Shurooq is not one of them and is not shown. */
    public static final String[] NAMES = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};

    /** Weekday names as he reads them: the week starts on Saturday. */
    public static final String[] WEEK = {"السبت", "الأحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة"};

    // ---------- calculation methods ----------

    public static final String[] METHOD_NAMES = {
            "الهيئة المصرية العامة للمساحة",
            "رابطة العالم الإسلامي",
            "أم القرى (مكة)",
            "أمريكا الشمالية (ISNA)",
            "جامعة كراتشي",
            "تركيا (ديانت)"};

    /** Fajr and Isha depression angles. Isha 0 means «90 دقيقة بعد المغرب». */
    private static final double[] FAJR_ANGLE = {19.5, 18.0, 18.5, 15.0, 18.0, 18.0};
    private static final double[] ISHA_ANGLE = {17.5, 17.0, 0.0, 15.0, 18.0, 17.0};

    public static final String[] ASR_NAMES = {"شافعي (الظل مثله)", "حنفي (الظل ضعفه)"};

    // ---------- cities ----------

    public static final String[] CITY_NAMES = {
            "القاهرة", "الجيزة", "الإسكندرية", "المنصورة", "طنطا", "الزقازيق", "بنها",
            "بورسعيد", "السويس", "الإسماعيلية", "الفيوم", "بني سويف", "المنيا", "أسيوط",
            "سوهاج", "قنا", "الأقصر", "أسوان", "الغردقة", "شرم الشيخ", "مرسى مطروح",
            "مكة المكرمة", "المدينة المنورة", "الرياض", "جدة", "دبي", "أبوظبي", "الدوحة",
            "الكويت", "المنامة", "مسقط", "عمّان", "بيروت", "دمشق", "بغداد", "الخرطوم",
            "تونس", "الجزائر", "الرباط", "طرابلس", "إستانبول", "لندن", "باريس", "برلين",
            "نيويورك", "تورونتو"};

    private static final double[][] CITY_LATLON = {
            {30.0444, 31.2357}, {30.0131, 31.2089}, {31.2001, 29.9187}, {31.0409, 31.3785},
            {30.7865, 31.0004}, {30.5877, 31.5020}, {30.4667, 31.1833},
            {31.2653, 32.3019}, {29.9668, 32.5498}, {30.6043, 32.2715}, {29.3084, 30.8428},
            {29.0661, 31.0994}, {28.1099, 30.7503}, {27.1809, 31.1837},
            {26.5591, 31.6957}, {26.1551, 32.7160}, {25.6872, 32.6396}, {24.0889, 32.8998},
            {27.2579, 33.8116}, {27.9158, 34.3300}, {31.3547, 27.2372},
            {21.3891, 39.8579}, {24.5247, 39.5692}, {24.7136, 46.6753}, {21.4858, 39.1925},
            {25.2048, 55.2708}, {24.4539, 54.3773}, {25.2854, 51.5310},
            {29.3759, 47.9774}, {26.2285, 50.5860}, {23.5880, 58.3829}, {31.9454, 35.9284},
            {33.8938, 35.5018}, {33.5138, 36.2765}, {33.3152, 44.3661}, {15.5007, 32.5599},
            {36.8065, 10.1815}, {36.7538, 3.0588}, {33.9716, -6.8498}, {32.8872, 13.1913},
            {41.0082, 28.9784}, {51.5074, -0.1278}, {48.8566, 2.3522}, {52.5200, 13.4050},
            {40.7128, -74.0060}, {43.6532, -79.3832}};

    private static final String[] CITY_ZONES = {
            "Africa/Cairo", "Africa/Cairo", "Africa/Cairo", "Africa/Cairo", "Africa/Cairo",
            "Africa/Cairo", "Africa/Cairo", "Africa/Cairo", "Africa/Cairo", "Africa/Cairo",
            "Africa/Cairo", "Africa/Cairo", "Africa/Cairo", "Africa/Cairo", "Africa/Cairo",
            "Africa/Cairo", "Africa/Cairo", "Africa/Cairo", "Africa/Cairo", "Africa/Cairo",
            "Africa/Cairo",
            "Asia/Riyadh", "Asia/Riyadh", "Asia/Riyadh", "Asia/Riyadh", "Asia/Dubai",
            "Asia/Dubai", "Asia/Qatar", "Asia/Kuwait", "Asia/Bahrain", "Asia/Muscat",
            "Asia/Amman", "Asia/Beirut", "Asia/Damascus", "Asia/Baghdad", "Africa/Khartoum",
            "Africa/Tunis", "Africa/Algiers", "Africa/Casablanca", "Africa/Tripoli",
            "Europe/Istanbul", "Europe/London", "Europe/Paris", "Europe/Berlin",
            "America/New_York", "America/Toronto"};

    // ---------- settings ----------

    public static int method(Context c) {
        return clamp(c.getSharedPreferences("dawaya", 0).getInt("prayer_method", 0), 0, METHOD_NAMES.length - 1);
    }

    public static void setMethod(Context c, int v) {
        c.getSharedPreferences("dawaya", 0).edit().putInt("prayer_method", v).apply();
    }

    public static int asr(Context c) {
        return clamp(c.getSharedPreferences("dawaya", 0).getInt("prayer_asr", 0), 0, 1);
    }

    public static void setAsr(Context c, int v) {
        c.getSharedPreferences("dawaya", 0).edit().putInt("prayer_asr", v).apply();
    }

    public static int city(Context c) {
        return clamp(c.getSharedPreferences("dawaya", 0).getInt("prayer_city", 0), 0, CITY_NAMES.length - 1);
    }

    public static void setCity(Context c, int v) {
        c.getSharedPreferences("dawaya", 0).edit().putInt("prayer_city", v).apply();
    }

    public static boolean useLocation(Context c) {
        return c.getSharedPreferences("dawaya", 0).getBoolean("prayer_use_location", false);
    }

    public static void setUseLocation(Context c, boolean v) {
        c.getSharedPreferences("dawaya", 0).edit().putBoolean("prayer_use_location", v).apply();
    }

    /** Where the times are computed for: his own position when he allowed it, the chosen city otherwise. */
    public static double[] place(Context c) {
        if (useLocation(c)) {
            try {
                LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
                if (lm != null) {
                    Location best = null;
                    for (String p : lm.getProviders(true)) {
                        Location l = lm.getLastKnownLocation(p);
                        if (l == null) continue;
                        if (best == null || l.getTime() > best.getTime()) best = l;
                    }
                    if (best != null) {
                        return new double[]{best.getLatitude(), best.getLongitude()};
                    }
                }
            } catch (Throwable ignored) {
                // No permission, or no fix yet: the chosen city answers instead of a wrong place.
            }
        }
        int i = city(c);
        return new double[]{CITY_LATLON[i][0], CITY_LATLON[i][1]};
    }

    public static String zoneId(Context c) {
        return CITY_ZONES[city(c)];
    }

    /** The place the times were really computed for, for the card's caption. */
    public static String placeName(Context c) {
        if (useLocation(c)) {
            double[] p = place(c);
            int i = city(c);
            if (Math.abs(p[0] - CITY_LATLON[i][0]) > 0.02 || Math.abs(p[1] - CITY_LATLON[i][1]) > 0.02) {
                return "موقعي";
            }
        }
        return CITY_NAMES[city(c)];
    }

    // ---------- the times themselves ----------

    /**
     * The five prayers for one day, as timestamps.
     *
     * @param day  yyyy-MM-dd in the place's own zone
     * @return five timestamps, Fajr first
     */
    public static long[] times(Context c, String day) {
        double[] p = place(c);
        return times(day, p[0], p[1], TimeZone.getTimeZone(zoneId(c)), method(c), asr(c));
    }

    public static long[] times(String day, double lat, double lon, TimeZone zone, int method, int asr) {
        int y = 2000, m = 1, d = 1;
        try {
            y = Integer.parseInt(day.substring(0, 4));
            m = Integer.parseInt(day.substring(5, 7));
            d = Integer.parseInt(day.substring(8, 10));
        } catch (Throwable ignored) {
        }
        Calendar noon = Calendar.getInstance(zone);
        noon.clear();
        noon.set(y, m - 1, d, 12, 0, 0);
        long noonMs = noon.getTimeInMillis();
        int tzMin = zone.getOffset(noonMs) / 60000;

        double jd = julian(y, m, d) - lon / 360.0;
        double t = (jd - 2451545.0) / 36525.0;

        double L0 = mod360(280.46646 + 36000.76983 * t + 0.0003032 * t * t);
        double M = mod360(357.52911 + 35999.05029 * t - 0.0001537 * t * t);
        double e = 0.016708634 - 0.000042037 * t - 0.0000001267 * t * t;
        double C = Math.sin(rad(M)) * (1.914602 - 0.004817 * t - 0.000014 * t * t)
                + Math.sin(rad(2 * M)) * (0.019993 - 0.000101 * t)
                + Math.sin(rad(3 * M)) * 0.000289;
        double trueLong = L0 + C;
        double omega = 125.04 - 1934.136 * t;
        double lambda = trueLong - 0.00569 - 0.00478 * Math.sin(rad(omega));
        double eps0 = 23 + 26 / 60.0 + 21.448 / 3600.0
                - (46.8150 * t + 0.00059 * t * t - 0.001813 * t * t * t) / 3600.0;
        double eps = eps0 + 0.00256 * Math.cos(rad(omega));
        double decl = Math.asin(Math.sin(rad(eps)) * Math.sin(rad(lambda))); // radians
        double yv = Math.tan(rad(eps / 2.0));
        yv = yv * yv;
        double eqTime = 4 * deg(yv * Math.sin(2 * rad(L0))
                - 2 * e * Math.sin(rad(M))
                + 4 * e * yv * Math.sin(rad(M)) * Math.cos(2 * rad(L0))
                - 0.5 * yv * yv * Math.sin(4 * rad(L0))
                - 1.25 * e * e * Math.sin(2 * rad(M)));

        // Solar noon in local minutes, then every prayer is a distance from it.
        double dhuhr = 720 - 4 * lon - eqTime + tzMin;
        double declDeg = deg(decl);
        double sunrise = dhuhr - 4 * hourAngle(lat, declDeg, 0.833);
        double maghrib = dhuhr + 4 * hourAngle(lat, declDeg, 0.833);

        int mi = clamp(method, 0, FAJR_ANGLE.length - 1);
        double fajr = dhuhr - 4 * hourAngle(lat, declDeg, FAJR_ANGLE[mi]);
        double isha = ISHA_ANGLE[mi] > 0
                ? dhuhr + 4 * hourAngle(lat, declDeg, ISHA_ANGLE[mi])
                : maghrib + 90;
        double asrMin = dhuhr + 4 * asrHourAngle(lat, declDeg, asr == 1 ? 2.0 : 1.0);

        Calendar mid = Calendar.getInstance(zone);
        mid.clear();
        mid.set(y, m - 1, d, 0, 0, 0);
        long midnight = mid.getTimeInMillis();
        return new long[]{
                midnight + Math.round(fajr) * 60000L,
                midnight + Math.round(dhuhr) * 60000L,
                midnight + Math.round(asrMin) * 60000L,
                midnight + Math.round(maghrib) * 60000L,
                midnight + Math.round(isha) * 60000L};
    }

    /** Six prayer slots including Sunrise (الشروق), for the two-column prayer widget. */
    public static final String[] NAMES6 = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};

    /** Calligraphic weekday names with tashkeel and graceful kashida sweep (Saturday..Friday). */
    public static final String[] WEEK_TASHKEEL = {
            "السَّــــــبْت",
            "الأَحَــــــد",
            "الإِثْنَــــــيْن",
            "الثُّلاثَــــــاء",
            "الأَرْبِــــــعَاء",
            "الخَمِــــــيس",
            "الجُمُــــــعَة"
    };

    private static final String[] HIJRI_MONTHS = {
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };

    private static final String[] GREG_MONTHS = {
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };

    public static long[] times6(Context c, String day) {
        double[] p = place(c);
        TimeZone zone = TimeZone.getTimeZone(zoneId(c));
        int y = 2000, m = 1, d = 1;
        try {
            y = Integer.parseInt(day.substring(0, 4));
            m = Integer.parseInt(day.substring(5, 7));
            d = Integer.parseInt(day.substring(8, 10));
        } catch (Throwable ignored) {
        }
        Calendar noon = Calendar.getInstance(zone);
        noon.clear();
        noon.set(y, m - 1, d, 12, 0, 0);
        int tzMin = zone.getOffset(noon.getTimeInMillis()) / 60000;
        double lat = p[0], lon = p[1];
        double jd = julian(y, m, d) - lon / 360.0;
        double t = (jd - 2451545.0) / 36525.0;
        double L0 = mod360(280.46646 + 36000.76983 * t + 0.0003032 * t * t);
        double M = mod360(357.52911 + 35999.05029 * t - 0.0001537 * t * t);
        double e = 0.016708634 - 0.000042037 * t - 0.0000001267 * t * t;
        double C = Math.sin(rad(M)) * (1.914602 - 0.004817 * t - 0.000014 * t * t)
                + Math.sin(rad(2 * M)) * (0.019993 - 0.000101 * t)
                + Math.sin(rad(3 * M)) * 0.000289;
        double trueLong = L0 + C;
        double omega = 125.04 - 1934.136 * t;
        double lambda = trueLong - 0.00569 - 0.00478 * Math.sin(rad(omega));
        double eps0 = 23 + 26 / 60.0 + 21.448 / 3600.0
                - (46.8150 * t + 0.00059 * t * t - 0.001813 * t * t * t) / 3600.0;
        double eps = eps0 + 0.00256 * Math.cos(rad(omega));
        double decl = Math.asin(Math.sin(rad(eps)) * Math.sin(rad(lambda)));
        double yv = Math.tan(rad(eps / 2.0));
        yv = yv * yv;
        double eqTime = 4 * deg(yv * Math.sin(2 * rad(L0))
                - 2 * e * Math.sin(rad(M))
                + 4 * e * yv * Math.sin(rad(M)) * Math.cos(2 * rad(L0))
                - 0.5 * yv * yv * Math.sin(4 * rad(L0))
                - 1.25 * e * e * Math.sin(2 * rad(M)));
        double dhuhr = 720 - 4 * lon - eqTime + tzMin;
        double declDeg = deg(decl);
        double sunrise = dhuhr - 4 * hourAngle(lat, declDeg, 0.833);
        double maghrib = dhuhr + 4 * hourAngle(lat, declDeg, 0.833);
        int mi = clamp(method(c), 0, FAJR_ANGLE.length - 1);
        double fajr = dhuhr - 4 * hourAngle(lat, declDeg, FAJR_ANGLE[mi]);
        double isha = ISHA_ANGLE[mi] > 0
                ? dhuhr + 4 * hourAngle(lat, declDeg, ISHA_ANGLE[mi])
                : maghrib + 90;
        double asrMin = dhuhr + 4 * asrHourAngle(lat, declDeg, asr(c) == 1 ? 2.0 : 1.0);
        Calendar mid = Calendar.getInstance(zone);
        mid.clear();
        mid.set(y, m - 1, d, 0, 0, 0);
        long midnight = mid.getTimeInMillis();
        return new long[]{
                midnight + Math.round(fajr) * 60000L,
                midnight + Math.round(sunrise) * 60000L,
                midnight + Math.round(dhuhr) * 60000L,
                midnight + Math.round(asrMin) * 60000L,
                midnight + Math.round(maghrib) * 60000L,
                midnight + Math.round(isha) * 60000L};
    }

    /** 12-hour time without AM/PM suffix, e.g., "5:30", "12:41". */
    public static String h12Short(long ms, TimeZone zone) {
        Calendar cal = Calendar.getInstance(zone);
        cal.setTimeInMillis(ms);
        int h = cal.get(Calendar.HOUR_OF_DAY) % 12;
        if (h == 0) h = 12;
        int min = cal.get(Calendar.MINUTE);
        return h + ":" + (min < 10 ? "0" : "") + min;
    }

    /** Offline Hijri date string aligned with Egypt/Umm al-Qura calendar, e.g., "16 رجب 1448". */
    public static String hijriDate(Calendar cal) {
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int month = cal.get(Calendar.MONTH) + 1;
        int year = cal.get(Calendar.YEAR);
        int m = month, y = year;
        if (m < 3) { y -= 1; m += 12; }
        int a = y / 100;
        int b = 2 - a + (a / 4);
        long jd = (long) Math.floor(365.25 * (y + 4716)) + (long) Math.floor(30.6001 * (m + 1)) + day + b - 1524 + 1;
        long l = jd - 1948440 + 10632;
        long n = (l - 1) / 10631;
        l = l - 10631 * n + 354;
        long j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238);
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29;
        int hm = (int) ((24 * l) / 709);
        int hd = (int) (l - (709 * hm) / 24);
        int hy = (int) (30 * n + j - 30);
        int mi = clamp(hm - 1, 0, 11);
        return hd + " " + HIJRI_MONTHS[mi] + " " + hy;
    }

    /** Arabic Gregorian date string, e.g., "22 ديسمبر 2026". */
    public static String gregorianDate(Calendar cal) {
        int d = cal.get(Calendar.DAY_OF_MONTH);
        int m = clamp(cal.get(Calendar.MONTH), 0, 11);
        int y = cal.get(Calendar.YEAR);
        return d + " " + GREG_MONTHS[m] + " " + y;
    }

    /** Index 0..4 of the prayer that comes next, and the timestamp it falls on. */
    public static Object[] next(Context c) {
        long now = System.currentTimeMillis();
        String day = todayIn(TimeZone.getTimeZone(zoneId(c)));
        long[] t = times(c, day);
        for (int i = 0; i < t.length; i++) {
            if (t[i] > now) return new Object[]{i, t[i]};
        }
        // After Isha the next one is tomorrow's Fajr.
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone(zoneId(c)));
        cal.add(Calendar.DAY_OF_MONTH, 1);
        String nextDay = String.format(java.util.Locale.US, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
        long[] tm = times(c, nextDay);
        return new Object[]{0, tm[0]};
    }

    public static String todayIn(TimeZone zone) {
        Calendar cal = Calendar.getInstance(zone);
        return String.format(java.util.Locale.US, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
    }

    /** «٣:١٥ م»: twelve hours with an Arabic half-day mark, the same shape the app uses. */
    public static String h12(long ms, TimeZone zone) {
        Calendar cal = Calendar.getInstance(zone);
        cal.setTimeInMillis(ms);
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int min = cal.get(Calendar.MINUTE);
        int h12 = h % 12;
        if (h12 == 0) h12 = 12;
        return h12 + ":" + (min < 10 ? "0" : "") + min + " " + (h < 12 ? "ص" : "م");
    }

    /** «باقي ٢:١٥» for the next prayer, or «دلوقتي» once it is here. */
    public static String left(long until) {
        long ms = until - System.currentTimeMillis();
        if (ms <= 0) return "دلوقتي";
        long min = (ms + 59999) / 60000;
        if (min < 60) return "باقي " + min + " دقيقة";
        return "باقي " + (min / 60) + ":" + (min % 60 < 10 ? "0" : "") + (min % 60) + " ساعة";
    }

    // ---------- the sun ----------

    private static double hourAngle(double lat, double declDeg, double angle) {
        double cos = (Math.sin(rad(-angle)) - Math.sin(rad(lat)) * Math.sin(rad(declDeg)))
                / (Math.cos(rad(lat)) * Math.cos(rad(declDeg)));
        if (cos > 1) return 0;      // the sun never gets that high here
        if (cos < -1) return 180;   // nor that low: the prayer has no hour angle that day
        return deg(Math.acos(cos));
    }

    /**
     * Asr is written as a shadow length, not as an angle: the shadow is the object's own length
     * (Shafi'i) or twice it (Hanafi), which gives the sun's height at that moment. The prayer is
     * the hour angle that reaches that height, so the height has to be turned back into an angle
     * from noon. Using the height itself as the angle put Asr more than an hour early.
     */
    private static double asrHourAngle(double lat, double declDeg, double factor) {
        double altitude = deg(Math.atan(1.0 / (factor + Math.tan(rad(Math.abs(lat - declDeg))))));
        double cos = (Math.sin(rad(altitude)) - Math.sin(rad(lat)) * Math.sin(rad(declDeg)))
                / (Math.cos(rad(lat)) * Math.cos(rad(declDeg)));
        if (cos > 1) return 0;
        if (cos < -1) return 180;
        return deg(Math.acos(cos));
    }

    private static double julian(int y, int m, int d) {
        if (m <= 2) {
            y -= 1;
            m += 12;
        }
        int a = y / 100;
        int b = 2 - a + a / 4;
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
    }

    private static double rad(double deg) {
        return deg * Math.PI / 180.0;
    }

    private static double deg(double rad) {
        return rad * 180.0 / Math.PI;
    }

    private static double mod360(double v) {
        double r = v % 360.0;
        return r < 0 ? r + 360.0 : r;
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
