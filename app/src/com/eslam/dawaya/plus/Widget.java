package com.eslam.dawaya.plus;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;

import java.util.List;
import android.widget.RemoteViews;

/** Home screen widget: today's doses in a scrolling card that follows the system theme. */
public class Widget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(c, id));
        notifyData(c, mgr, ids);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        super.onReceive(c, intent);
        try {
            refresh(c);
        } catch (Throwable ignored) {
        }
    }

    public static void refresh(Context c) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(c);
            ComponentName cn = new ComponentName(c, Widget.class);
            int[] ids = mgr.getAppWidgetIds(cn);
            for (int id : ids) mgr.updateAppWidget(id, build(c, id));
            notifyData(c, mgr, ids);
            // The other five widgets read the same records, so a change made in one of them has
            // to reach all of them or the home screen shows two different versions of today.
            Widgets.refreshAll(c);
            // The prayer card keeps its own times; a change in the app can move the place or the
            // method it is computed with, so it is redrawn in the same pass.
            PrayerWidget.refresh(c);
        } catch (Throwable ignored) {
        }
    }

    private static void notifyData(Context c, AppWidgetManager mgr, int[] ids) {
        try {
            if (ids != null && ids.length > 0) {
                mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_list);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Resolve a widget colour so the values-night copy is used when the phone is dark. */
    static int col(Context c, int id) {
        try {
            if (Build.VERSION.SDK_INT >= 23) return c.getResources().getColor(id, c.getTheme());
            return c.getResources().getColor(id);
        } catch (Throwable t) {
            return 0xFF000000;
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager mgr, int id, Bundle options) {
        mgr.updateAppWidget(id, build(c, id));
        try {
            mgr.notifyAppWidgetViewDataChanged(id, R.id.widget_list);
        } catch (Throwable ignored) {
        }
    }

    /** 2x2 gets the compact card; anything wider gets the scrolling list. */
    private static RemoteViews build(Context c, int appWidgetId) {
        int width = 0;
        try {
            Bundle o = AppWidgetManager.getInstance(c).getAppWidgetOptions(appWidgetId);
            width = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        } catch (Throwable ignored) {
        }
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget);
        rv.setInt(R.id.widget_root, "setBackgroundResource", WidgetStyle.cardBg(c));
        rv.setTextViewText(R.id.widget_date, Sched.prettyDay(Sched.today()));
        // The 2x2 cell gets the same card as the wide one, with the type scaled down so the
        // header still fits on one line. The rows scroll either way.
        if (width > 0 && width < 190) {
            rv.setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_SP, 11.5f);
            rv.setTextViewTextSize(R.id.widget_date, TypedValue.COMPLEX_UNIT_SP, 9.5f);
        }

        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 900, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_header, pi);

        Intent svc = new Intent(c, WidgetService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        rv.setRemoteAdapter(R.id.widget_list, svc);
        rv.setEmptyView(R.id.widget_list, R.id.widget_empty);

        // Row taps arrive through this template plus each row's fill-in extras.
        Intent taken = new Intent(c, Alarm.ActionReceiver.class);
        taken.setAction(Alarm.ACT_TAKEN);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
        PendingIntent template = PendingIntent.getBroadcast(c, 4200, taken, flags);
        rv.setPendingIntentTemplate(R.id.widget_list, template);
        return rv;
    }

}
