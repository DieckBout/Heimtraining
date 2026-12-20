package io.github.dieckbout.heimtraining;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Widget „Training und Gewicht“. Es zeichnet sich neu, wenn die App Daten schickt, wenn im Widget
 * Gewicht eingetragen wird, kurz nach Mitternacht (beim ersten Einschalten des Bildschirms) und nach
 * dem Hochfahren des Handys.
 */
public class WidgetProvider extends AppWidgetProvider {
    static final String A_MINUS = "io.github.dieckbout.heimtraining.MINUS";
    static final String A_PLUS = "io.github.dieckbout.heimtraining.PLUS";
    static final String A_OK = "io.github.dieckbout.heimtraining.OK";
    static final String A_DAY = "io.github.dieckbout.heimtraining.DAY";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        WidgetData w = WidgetData.load(c);
        for (int id : ids) update(c, m, id, w);
        nextDay(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        update(c, m, id, WidgetData.load(c));
    }

    @Override
    public void onEnabled(Context c) {
        nextDay(c);
    }

    @Override
    public void onDisabled(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(dayIntent(c));
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (a != null) switch (a) {
            case A_MINUS:
                step(c, -1);
                return;
            case A_PLUS:
                step(c, 1);
                return;
            case A_OK:
                save(c);
                return;
            case A_DAY:
            case Intent.ACTION_BOOT_COMPLETED:
            case Intent.ACTION_MY_PACKAGE_REPLACED:
            case Intent.ACTION_TIME_CHANGED:
            case Intent.ACTION_TIMEZONE_CHANGED:
                updateAll(c);
                nextDay(c);
                return;
        }
        super.onReceive(c, i);
    }

    // ---------- Gewicht im Widget ----------

    private static void step(Context c, int dir) {
        WidgetData w = WidgetData.load(c);
        LocalDate today = LocalDate.now();
        double v = WidgetData.draft(c, w, today);
        if (v <= 0) return;
        WidgetData.setDraft(c, today, Math.max(20, Math.min(350, WidgetData.round05(v + dir * 0.05))));
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = ids(c);
        if (ids.length == 0) return;
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget);
        controls(c, rv, w, today);
        m.partiallyUpdateAppWidget(ids, rv);
    }

    private static void save(Context c) {
        WidgetData w = WidgetData.load(c);
        LocalDate today = LocalDate.now();
        double v = WidgetData.draft(c, w, today);
        if (v <= 0) return;
        WidgetData.addPending(c, today, v, System.currentTimeMillis());
        updateAll(c);
    }

    // ---------- Aufbau ----------

    static int[] ids(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, WidgetProvider.class));
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = ids(c);
        if (ids.length == 0) return;
        WidgetData w = WidgetData.load(c);
        for (int id : ids) update(c, m, id, w);
    }

    static void update(Context c, AppWidgetManager m, int id, WidgetData w) {
        Bundle o = m.getAppWidgetOptions(id);
        int wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0), hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (wDp <= 0) wDp = 320;
        if (hDp <= 0) hDp = 280;
        m.updateAppWidget(id, build(c, w, wDp, hDp));
    }

    /** Ganze Ansicht für eine Größe in dp (auch für die Vorschau im Test) */
    static RemoteViews build(Context c, WidgetData w, int wDp, int hDp) {
        LocalDate today = LocalDate.now();
        float d = c.getResources().getDisplayMetrics().density;
        // Bild: Größe minus Rand (2 × 12 dp) und Eingabezeile (52 dp + 8 dp Abstand)
        float cw = Math.max(120, wDp - 24), ch = Math.max(80, hDp - 24 - 60);
        float k = Math.min(d, 1400f / Math.max(cw, ch));
        Bitmap bm = WidgetRenderer.draw(c, w, today, Math.round(cw * k), Math.round(ch * k), k);
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget);
        rv.setImageViewBitmap(R.id.chart, bm);
        rv.setContentDescription(R.id.chart, WidgetRenderer.describe(w, today));
        rv.setOnClickPendingIntent(R.id.chart, open(c, null));
        controls(c, rv, w, today);
        return rv;
    }

    private static String when(LocalDate d, LocalDate today) {
        if (d.equals(today)) return "heute";
        if (d.equals(today.minusDays(1))) return "gestern";
        return "am " + d.format(DateTimeFormatter.ofPattern("d.M."));
    }

    /** Eingabezeile: −, Wert, +, Speichern */
    static void controls(Context c, RemoteViews rv, WidgetData w, LocalDate today) {
        double v = WidgetData.draft(c, w, today);
        boolean has = v > 0;
        WidgetData.Weight todayW = w.weights.get(today), last = w.latest();
        boolean saved = todayW != null && Math.abs(todayW.kg - v) < 0.001;
        String sub;
        if (!has) sub = "in der App eintragen";
        else if (saved) sub = "heute gespeichert";
        else if (last != null && Math.abs(last.kg - v) < 0.001) sub = "zuletzt " + when(last.d, today);
        else sub = "noch nicht gespeichert";
        rv.setTextViewText(R.id.val, has ? WidgetData.kg(v) + " kg" : "Gewicht");
        rv.setTextViewText(R.id.sub, sub);
        rv.setBoolean(R.id.minus, "setEnabled", has);
        rv.setBoolean(R.id.plus, "setEnabled", has);
        rv.setInt(R.id.minus, "setImageAlpha", has ? 255 : 90);
        rv.setInt(R.id.plus, "setImageAlpha", has ? 255 : 90);
        boolean canSave = has && !saved;
        rv.setBoolean(R.id.ok, "setEnabled", canSave);
        rv.setInt(R.id.ok, "setBackgroundResource", canSave ? R.drawable.btn_ok_bg : R.drawable.btn_bg);
        rv.setImageViewResource(R.id.ok, canSave ? R.drawable.ic_check : R.drawable.ic_check_soft);
        rv.setContentDescription(R.id.ok, canSave ? WidgetData.kg(v) + " Kilogramm für heute speichern" : has ? "Heute gespeichert" : "Speichern");
        rv.setContentDescription(R.id.valbox, has ? "Gewicht " + WidgetData.kg(v) + " Kilogramm, " + sub + ". Öffnet den Verlauf." : "Erstes Gewicht in der App eintragen");
        rv.setOnClickPendingIntent(R.id.minus, action(c, A_MINUS, 1));
        rv.setOnClickPendingIntent(R.id.plus, action(c, A_PLUS, 2));
        rv.setOnClickPendingIntent(R.id.ok, action(c, A_OK, 3));
        rv.setOnClickPendingIntent(R.id.valbox, open(c, has ? "gewicht" : "gewicht-neu"));
    }

    private static PendingIntent action(Context c, String a, int code) {
        Intent i = new Intent(c, WidgetProvider.class).setAction(a);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent open(Context c, String what) {
        Intent i = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (what != null) i.putExtra("open", what);
        int code = what == null ? 10 : what.equals("gewicht") ? 11 : 12;
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    // ---------- Neuer Tag ----------

    private static PendingIntent dayIntent(Context c) {
        Intent i = new Intent(c, WidgetProvider.class).setAction(A_DAY);
        return PendingIntent.getBroadcast(c, 20, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Wecker ohne Aufwecken: kommt kurz nach Mitternacht oder, wenn das Handy schläft, beim nächsten Einschalten */
    static void nextDay(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        long at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 30_000;
        am.set(AlarmManager.RTC, at, dayIntent(c));
    }
}
