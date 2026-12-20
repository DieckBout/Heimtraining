package io.github.dieckbout.heimtraining;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Daten fürs Widget. Die App schickt nach jeder Änderung eine Zusammenfassung (Pläne, Trainingstage,
 * Belastung, Gewicht). Im Widget eingetragenes Gewicht liegt als „pending“ daneben, bis die App es
 * übernommen hat. Alles bleibt auf dem Handy.
 */
final class WidgetData {
    private static final String PREFS = "widget";
    private static final Object LOCK = new Object();

    static final int NONE = 0, DONE = 1, PLAN = 2, MISS = 3;

    static final class Plan {
        String name = "";
        final boolean[] days = new boolean[7];
        LocalDate created;
    }

    static final class Weight {
        LocalDate d;
        double kg;
        long t;
    }

    boolean fromApp;
    LocalDate heatDay;
    final int[] heat = new int[14];
    final List<Plan> plans = new ArrayList<>();
    final Set<LocalDate> done = new HashSet<>();
    final TreeMap<LocalDate, Weight> weights = new TreeMap<>();

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static double round05(double v) {
        return Math.round(v * 20) / 20.0;
    }

    static String kg(double v) {
        return String.format(Locale.GERMANY, "%.2f", v);
    }

    private static JSONArray arr(String s) {
        try {
            return new JSONArray(s);
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /** Neue Daten aus der App. Einträge aus dem Widget, die die App schon kennt, fallen weg. */
    static void fromApp(Context c, String json) {
        Map<String, Long> app = new HashMap<>();
        try {
            JSONArray w = new JSONObject(json).optJSONArray("w");
            if (w != null) for (int i = 0; i < w.length(); i++) {
                JSONObject o = w.optJSONObject(i);
                if (o != null) app.put(o.optString("d"), o.optLong("t"));
            }
        } catch (JSONException e) {
            return;
        }
        synchronized (LOCK) {
            SharedPreferences p = prefs(c);
            JSONArray pend = arr(p.getString("pending", "[]")), keep = new JSONArray();
            for (int i = 0; i < pend.length(); i++) {
                JSONObject o = pend.optJSONObject(i);
                if (o == null) continue;
                Long t = app.get(o.optString("d"));
                if (t == null || t < o.optLong("t")) keep.put(o);
            }
            p.edit().putString("app", json).putString("pending", keep.toString()).remove("draftDay").apply();
        }
    }

    static String pending(Context c) {
        synchronized (LOCK) {
            return prefs(c).getString("pending", "[]");
        }
    }

    static void addPending(Context c, LocalDate d, double kg, long t) {
        synchronized (LOCK) {
            SharedPreferences p = prefs(c);
            JSONArray pend = arr(p.getString("pending", "[]")), out = new JSONArray();
            String ds = d.toString();
            for (int i = 0; i < pend.length(); i++) {
                JSONObject o = pend.optJSONObject(i);
                if (o != null && !ds.equals(o.optString("d"))) out.put(o);
            }
            try {
                out.put(new JSONObject().put("d", ds).put("kg", round05(kg)).put("t", t));
            } catch (JSONException ignored) {
            }
            p.edit().putString("pending", out.toString()).putString("draftDay", ds).putString("draftKg", Double.toString(round05(kg))).apply();
        }
    }

    /** Wert, der im Widget gerade steht: heute verstellt, sonst das letzte Gewicht. 0 = noch kein Gewicht. */
    static double draft(Context c, WidgetData w, LocalDate today) {
        SharedPreferences p = prefs(c);
        if (today.toString().equals(p.getString("draftDay", ""))) {
            try {
                return Double.parseDouble(p.getString("draftKg", "0"));
            } catch (NumberFormatException ignored) {
            }
        }
        Weight last = w.latest();
        return last == null ? 0 : last.kg;
    }

    static void setDraft(Context c, LocalDate today, double kg) {
        prefs(c).edit().putString("draftDay", today.toString()).putString("draftKg", Double.toString(round05(kg))).apply();
    }

    private static LocalDate date(String s) {
        try {
            return LocalDate.parse(s);
        } catch (Exception e) {
            return null;
        }
    }

    private void addWeight(JSONObject o, boolean override) {
        if (o == null) return;
        LocalDate d = date(o.optString("d"));
        double v = o.optDouble("kg", 0);
        if (d == null || !(v >= 20 && v <= 350)) return;
        Weight x = new Weight();
        x.d = d;
        x.kg = round05(v);
        x.t = o.optLong("t");
        Weight cur = weights.get(d);
        if (cur == null || (override && cur.t <= x.t)) weights.put(d, x);
    }

    static WidgetData load(Context c) {
        WidgetData w = new WidgetData();
        String app, pend;
        synchronized (LOCK) {
            SharedPreferences p = prefs(c);
            app = p.getString("app", null);
            pend = p.getString("pending", "[]");
        }
        if (app != null) {
            try {
                JSONObject o = new JSONObject(app);
                w.fromApp = true;
                w.heatDay = date(o.optString("heatDay"));
                JSONArray h = o.optJSONArray("heat");
                if (h != null) for (int i = 0; i < 14 && i < h.length(); i++) w.heat[i] = Math.max(0, Math.min(7, h.optInt(i)));
                JSONArray ps = o.optJSONArray("plans");
                if (ps != null) for (int i = 0; i < ps.length(); i++) {
                    JSONObject q = ps.optJSONObject(i);
                    if (q == null) continue;
                    Plan pl = new Plan();
                    pl.name = q.optString("n");
                    pl.created = date(q.optString("c"));
                    JSONArray d = q.optJSONArray("d");
                    if (d != null) for (int k = 0; k < d.length(); k++) {
                        int x = d.optInt(k, -1);
                        if (x >= 0 && x < 7) pl.days[x] = true;
                    }
                    w.plans.add(pl);
                }
                JSONArray dn = o.optJSONArray("done");
                if (dn != null) for (int i = 0; i < dn.length(); i++) {
                    LocalDate d = date(dn.optString(i));
                    if (d != null) w.done.add(d);
                }
                JSONArray ws = o.optJSONArray("w");
                if (ws != null) for (int i = 0; i < ws.length(); i++) w.addWeight(ws.optJSONObject(i), false);
            } catch (JSONException ignored) {
            }
        }
        JSONArray pa = arr(pend);
        for (int i = 0; i < pa.length(); i++) w.addWeight(pa.optJSONObject(i), true);
        return w;
    }

    Weight latest() {
        Map.Entry<LocalDate, Weight> e = weights.lastEntry();
        return e == null ? null : e.getValue();
    }

    /** Belastung heute: jede Stufe sinkt um 1 pro Tag seit dem Stand der App */
    int[] levels(LocalDate today) {
        long g = heatDay == null ? 0 : Math.max(0, ChronoUnit.DAYS.between(heatDay, today));
        int[] r = new int[14];
        for (int i = 0; i < 14; i++) r[i] = (int) Math.max(0, heat[i] - g);
        return r;
    }

    private boolean planned(LocalDate day) {
        int wd = day.getDayOfWeek().getValue() - 1;
        for (Plan p : plans) if (p.days[wd] && (p.created == null || !p.created.isAfter(day))) return true;
        return false;
    }

    String planName(LocalDate day) {
        int wd = day.getDayOfWeek().getValue() - 1;
        StringBuilder b = new StringBuilder();
        for (Plan p : plans)
            if (p.days[wd] && (p.created == null || !p.created.isAfter(day))) {
                if (b.length() > 0) b.append(", ");
                b.append(p.name);
            }
        return b.toString();
    }

    /** Trainiert, geplant, ausgelassen (geplant und vorbei) oder frei */
    int state(LocalDate day, LocalDate today) {
        if (done.contains(day)) return DONE;
        if (!planned(day)) return NONE;
        return day.isBefore(today) ? MISS : PLAN;
    }

    /** Nächster geplanter Tag ab heute, an dem noch nicht trainiert wurde; null, wenn keiner in zwei Wochen */
    LocalDate next(LocalDate today) {
        for (int i = 0; i < 14; i++) {
            LocalDate d = today.plusDays(i);
            if (state(d, today) == PLAN) return d;
        }
        return null;
    }
}
