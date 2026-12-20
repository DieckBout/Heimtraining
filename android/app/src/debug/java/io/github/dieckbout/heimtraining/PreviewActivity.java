package io.github.dieckbout.heimtraining;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

import java.time.LocalDate;

/** Testansicht: das Widget in drei Größen. Extras: sample=true (Beispieldaten), click=plus|minus|ok */
public class PreviewActivity extends Activity {
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        ScrollView sv = new ScrollView(this);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF5B6B7C);
        sv.setDefaultFocusHighlightEnabled(false);
        box.setDefaultFocusHighlightEnabled(false);
        sv.addView(box);
        setContentView(sv);
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
    }

    private void handle(Intent i) {
        if (i.getBooleanExtra("sample", false)) WidgetData.fromApp(this, sample());
        String click = i.getStringExtra("click");
        if (click != null) {
            String a = "plus".equals(click) ? WidgetProvider.A_PLUS : "minus".equals(click) ? WidgetProvider.A_MINUS : WidgetProvider.A_OK;
            int n = Math.max(1, i.getIntExtra("times", 1));
            for (int k = 0; k < n; k++) sendBroadcast(new Intent(this, WidgetProvider.class).setAction(a));
        }
        boolean export = i.getBooleanExtra("export", false);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            show();
            if (export) box.postDelayed(this::export, 500);
        }, click != null ? 1200 : 100);
    }

    /** Erstes Widget als PNG speichern: Vorschaubild für die Widget-Auswahl */
    private void export() {
        View v = box.getChildAt(1);
        if (v == null || v.getWidth() == 0) return;
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File f = new File(getFilesDir(), "widget_preview.png");
        try (FileOutputStream out = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException ignored) {
        }
    }

    private void show() {
        box.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int[][] sizes = {{340, 300}, {340, 230}, {260, 340}};
        for (int[] z : sizes) {
            TextView t = new TextView(this);
            t.setText(z[0] + " × " + z[1] + " dp");
            t.setTextColor(0xFFFFFFFF);
            t.setPadding((int) (16 * d), (int) (10 * d), 0, (int) (4 * d));
            box.addView(t);
            RemoteViews rv = WidgetProvider.build(this, WidgetData.load(this), z[0], z[1]);
            View v = rv.apply(this, box);
            v.setDefaultFocusHighlightEnabled(false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (z[0] * d), (int) (z[1] * d));
            lp.setMargins((int) (16 * d), 0, 0, (int) (8 * d));
            box.addView(v, lp);
        }
    }

    static String sample() {
        try {
            LocalDate t = LocalDate.now();
            JSONObject o = new JSONObject();
            o.put("v", 1).put("today", t.toString());
            JSONArray plans = new JSONArray();
            plans.put(new JSONObject().put("n", "Hantelbank-Ganzkörper").put("d", new JSONArray().put(0).put(2).put(4)).put("c", t.minusDays(60).toString()));
            o.put("plans", plans);
            JSONArray done = new JSONArray();
            LocalDate mon = t.minusDays(t.getDayOfWeek().getValue() - 1);
            for (int k : new int[]{-14, -12, -10, -7, -5, -3}) done.put(mon.plusDays(k).toString());
            if (t.getDayOfWeek().getValue() > 1) done.put(mon.toString());
            o.put("done", done);
            o.put("heat", new JSONArray(new int[]{3, 2, 1, 1, 0, 4, 2, 1, 2, 1, 3, 2, 1, 0})).put("heatDay", t.toString());
            JSONArray w = new JSONArray();
            double[] kg = {83.20, 83.05, 83.10, 82.95, 82.90, 83.00, 82.80, 82.85, 82.70, 82.75, 82.60, 82.65, 82.55, 82.50, 82.45, 82.50, 82.40, 82.35};
            int day = 31;
            for (double v : kg) {
                w.put(new JSONObject().put("d", t.minusDays(day).toString()).put("kg", v).put("t", 1));
                day -= (day % 3 == 0) ? 2 : 1;
                if (day < 1) break;
            }
            o.put("w", w);
            return o.toString();
        } catch (Exception e) {
            return "{}";
        }
    }
}
