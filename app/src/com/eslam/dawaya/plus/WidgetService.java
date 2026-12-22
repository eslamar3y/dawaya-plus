package com.eslam.dawaya.plus;

import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.List;

/** Supplies the widget's scrollable list with today's doses. */
public class WidgetService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    static class Factory implements RemoteViewsService.RemoteViewsFactory {

        private static final int STRIKE = Paint.STRIKE_THRU_TEXT_FLAG | Paint.ANTI_ALIAS_FLAG;
        private static final int ANTI_ALIAS = Paint.ANTI_ALIAS_FLAG;

        private final Context c;
        private List<Model.Dose> doses = new ArrayList<Model.Dose>();

        Factory(Context c) {
            this.c = c;
        }

        @Override
        public void onCreate() {
            onDataSetChanged();
        }

        @Override
        public void onDestroy() {
        }

        @Override
        public void onDataSetChanged() {
            try {
                doses = Db.get(c).dosesOn(Sched.today());
            } catch (Throwable t) {
                doses = new ArrayList<Model.Dose>();
            }
        }

        @Override
        public int getCount() {
            return doses.size();
        }

        @Override
        public RemoteViews getViewAt(int pos) {
            if (pos < 0 || pos >= doses.size()) return null;
            Model.Dose d = doses.get(pos);
            String pkg = c.getPackageName();
            RemoteViews rv = new RemoteViews(pkg, R.layout.widget_row);
            rv.setTextViewText(R.id.row_name, d.medName);
            rv.setTextViewText(R.id.row_time, Sched.pretty(d.at));

            int ink = Widget.col(c, R.color.w_ink);
            int muted = Widget.col(c, R.color.w_muted);
            int done = Widget.col(c, R.color.w_done);
            int teal = Widget.col(c, R.color.w_teal);
            int onTeal = Widget.col(c, R.color.w_on_teal);
            int bad = Widget.col(c, R.color.w_bad);

            // Rows are recycled, so every property is written on every pass. A property left
            // unset keeps the value the previous dose put on this view, which is how untouched
            // doses ended up struck through and ticked.
            boolean taken = d.status == 1;
            boolean missed = d.status == 2 || d.status == 3;
            boolean future = !taken && !missed && Sched.parse(d.at) > System.currentTimeMillis();

            rv.setInt(R.id.row_name, "setPaintFlags", taken ? STRIKE : ANTI_ALIAS);
            rv.setTextColor(R.id.row_name, taken ? done : (missed ? muted : ink));
            rv.setTextColor(R.id.row_time, taken || missed ? done : muted);

            if (taken || missed) {
                // Written on every pass, because a recycled row that kept the previous fill-in
                // would let a tap on a ticked row record some other dose. It carries the day and
                // nothing else: the receiver then finds no dose to record and stays silent, so a
                // settled row is a dead tap instead of a wrong one.
                Intent settled = new Intent();
                settled.putExtra("at", d.at);
                rv.setOnClickFillInIntent(R.id.row_root, settled);
            }
            if (taken) {
                rv.setTextViewText(R.id.row_check, "\u2713");
                rv.setTextColor(R.id.row_check, onTeal);
                rv.setInt(R.id.row_check, "setBackgroundResource", R.drawable.widget_check_on);
            } else if (missed) {
                rv.setTextViewText(R.id.row_check, "\u2715");
                rv.setTextColor(R.id.row_check, bad);
                rv.setInt(R.id.row_check, "setBackgroundResource", R.drawable.widget_check_off);
            } else {
                // Nothing confirmed yet: a hollow ring, no tick. A dose later today reads the
                // same as a due one, the time on the row is what separates them.
                rv.setTextViewText(R.id.row_check, "");
                rv.setTextColor(R.id.row_check, future ? muted : teal);
                rv.setInt(R.id.row_check, "setBackgroundResource", R.drawable.widget_check_off);
                // A tap on a pending dose confirms it, whatever its hour: the app itself lets a
                // dose be marked at any time of day, so the widget refusing a dose that had not
                // come due yet was an inconsistency he felt as "it does not work".
                Intent fill = new Intent();
                fill.putExtra("doseId", d.id);
                fill.putExtra("medId", d.medId);
                fill.putExtra("at", d.at);
                rv.setOnClickFillInIntent(R.id.row_root, fill);
            }
            return rv;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int pos) {
            return pos >= 0 && pos < doses.size() ? doses.get(pos).id : pos;
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }
    }
}
