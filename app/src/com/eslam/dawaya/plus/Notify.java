package com.eslam.dawaya.plus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;

public final class Notify {

    public static final String CH_DOSE = "doses";
    public static final String CH_STOCK = "stock";
    public static final String CH_APPT = "appointments";
    public static final String CH_WEEK = "weekly";

    private Notify() {}

    public static void channels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel d = new NotificationChannel(CH_DOSE, "مواعيد الدوا",
                NotificationManager.IMPORTANCE_HIGH);
        d.setDescription("تنبيه وقت الجرعة");
        d.setShowBadge(true);
        nm.createNotificationChannel(d);
        NotificationChannel s = new NotificationChannel(CH_STOCK, "الرصيد",
                NotificationManager.IMPORTANCE_DEFAULT);
        nm.createNotificationChannel(s);
        NotificationChannel a = new NotificationChannel(CH_APPT, "المواعيد",
                NotificationManager.IMPORTANCE_DEFAULT);
        nm.createNotificationChannel(a);
        NotificationChannel w = new NotificationChannel(CH_WEEK, "ملخص الأسبوع",
                NotificationManager.IMPORTANCE_DEFAULT);
        nm.createNotificationChannel(w);
    }

    /** Action with a real icon so Android 13/14/15 render it next to the label. */
    private static Notification.Action action(Context c, int icon, String label, PendingIntent pi) {
        if (Build.VERSION.SDK_INT >= 23) {
            return new Notification.Action.Builder(Icon.createWithResource(c, icon), label, pi).build();
        }
        return new Notification.Action(icon, label, pi);
    }

    private static Notification.Builder base(Context c, String channel) {
        if (Build.VERSION.SDK_INT >= 26) {
            return new Notification.Builder(c, channel);
        }
        return new Notification.Builder(c);
    }

    public static void dose(Context c, Model.Dose d) {
        channels(c);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 100, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent taken = new Intent(c, Alarm.ActionReceiver.class);
        taken.setAction(Alarm.ACT_TAKEN);
        taken.putExtra("doseId", d.id);
        taken.putExtra("medId", d.medId);
        taken.putExtra("at", d.at);
        PendingIntent pTaken = PendingIntent.getBroadcast(c, (int) (1000 + d.id), taken,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent snooze = new Intent(c, Alarm.ActionReceiver.class);
        snooze.setAction(Alarm.ACT_SNOOZE);
        snooze.putExtra("doseId", d.id);
        snooze.putExtra("at", d.at);
        PendingIntent pSnooze = PendingIntent.getBroadcast(c, (int) (2000 + d.id), snooze,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent silence = new Intent(c, Alarm.ActionReceiver.class);
        silence.setAction(Alarm.ACT_SILENCE);
        silence.putExtra("doseId", d.id);
        silence.putExtra("at", d.at);
        PendingIntent pSilence = PendingIntent.getBroadcast(c, (int) (3000 + d.id), silence,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = d.medName.length() > 0 ? d.medName : "جرعة";
        // A reminder for someone else on the same phone says whose it is.
        if (d.profileId != 1 && d.profileName.length() > 0) title = d.profileName + " · " + title;
        String food = Sched.foodText(d.food);
        String text = (d.medDose.length() > 0 ? d.medDose + " · " : "") + Sched.pretty(d.at)
                + (food.length() > 0 ? " · " + food : "");
        Notification.Builder b = base(c, CH_DOSE)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setPriority(Notification.PRIORITY_HIGH)
                .setDefaults(Notification.DEFAULT_ALL)
                .addAction(action(c, R.drawable.ic_notif_check, "أخذت الجرعة", pTaken))
                .addAction(action(c, R.drawable.ic_notif_snooze, "تأجيل 15 د", pSnooze))
                .addAction(action(c, R.drawable.ic_notif_check, "إيقاف التنبيه", pSilence));
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify((int) (100 + d.id), b.build());
    }

    public static void cancelDose(Context c, long doseId) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel((int) (100 + doseId));
    }

    public static void stock(Context c, Model.Med m) {
        channels(c);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 300, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String days = Stock.daysText(Stock.daysLeft(c, m));
        Notification.Builder b = base(c, CH_STOCK)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle(m.name + " قرب يخلص")
                .setContentText("يكفي " + days + " · باقي " + Ui.qty(m.inventoryLeft)
                        + (m.unit.length() > 0 ? " " + m.unit : ""))
                .setContentIntent(pi)
                .setAutoCancel(true);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify((int) (500 + m.id), b.build());
    }

    /** Separate, once-only notice for a medicine that actually ran out. */
    public static void zeroStock(Context c, Model.Med m) {
        channels(c);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 301, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = base(c, CH_STOCK)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("خلص " + m.name)
                .setContentText("الرصيد خلص. ضيف علبة جديدة من الأدوية.")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify((int) (900 + m.id), b.build());
    }

    public static void weekly(Context c, int pct, int taken, int missed, String worst) {
        channels(c);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 302, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String body = "التزامك " + pct + "% · اتأخذت " + taken + " · فاتت " + missed
                + (worst.length() > 0 ? "\nأكتر دوا بتنساه: " + worst : "");
        Notification.Builder b = base(c, CH_WEEK)
                .setSmallIcon(android.R.drawable.ic_menu_agenda)
                .setContentTitle("ملخص الأسبوع")
                .setContentText("التزامك " + pct + "% خلال آخر 7 أيام")
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setAutoCancel(true);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(1200, b.build());
    }

    /** Once a month at most: the phone is the only copy, so say it before it costs him. */
    public static void backup(Context c) {
        channels(c);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 305, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = base(c, CH_WEEK)
                .setSmallIcon(android.R.drawable.ic_menu_save)
                .setContentTitle("نسخة احتياطية")
                .setContentText("البيانات على الموبايل بس · اعمل نسخة مشفّرة من الإعدادات")
                .setContentIntent(pi)
                .setAutoCancel(true);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(1300, b.build());
    }

    public static void appointment(Context c, Model.Doctor d) {
        channels(c);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 400, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = base(c, CH_APPT)
                .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
                .setContentTitle("موعد دكتور " + d.name)
                .setContentText(d.nextVisit + " · " + d.specialty)
                .setContentIntent(pi)
                .setAutoCancel(true);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify((int) (700 + d.id), b.build());
    }
}
