package io.github.dieckbout.heimtraining;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Zeichnet den oberen Teil des Widgets: Belastung (Figur), vier Wochen Training und die Gewichtskurve. */
final class WidgetRenderer {
    static final int GROUND = 0xFF16181A, INK = 0xFFF1F2EE, SOFT = 0xFFB9BDB5, BOX = 0xFF2E3337, ACC = 0xFF9BE15D,
            TRACK = 0xFF454B50, LINE = 0xFF7A8088, RIM = 0xFF646A71, NEUTRAL = 0xFF9DA2AB;
    /** Belastungsstufen 0 bis 7: helles Grau, Hellgrün, Dunkelgrün, Gelb, Orange, Hellrot, Dunkelrot, Schwarz */
    static final int[] Z = {0xFFCDD1D6, 0xFFA8E07A, 0xFF2E8B36, 0xFFF5D63D, 0xFFF59331, 0xFFF2625A, 0xFFA8141E, 0xFF111214};
    static final String[] KEYS = {"schulter", "brust", "bizeps", "trizeps", "unterarm", "bauch", "flanke", "nacken", "lat", "ruecken", "po", "quad", "ham", "wade"};
    static final String[] NAMES = {"Schultern", "Brust", "Bizeps", "Trizeps", "Unterarme", "Bauch", "Seitlicher Bauch", "Oberer Rücken", "Latissimus", "Unterer Rücken", "Po", "Oberschenkel vorne", "Oberschenkel hinten", "Waden"};
    static final String[] WD = {"M", "D", "M", "D", "F", "S", "S"};
    static final String[] WDL = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};

    private static final class Shape {
        int level = -1; // -1: kein Muskel
        boolean line;
        char type;
        float[] a;
        Path path;
    }

    private static List<Shape> FRONT, BACK;

    private final float u, fs;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL), bold = Typeface.create("sans-serif", Typeface.BOLD),
            numBold = Typeface.create("sans-serif-condensed", Typeface.BOLD);

    private WidgetRenderer(float density, float fontScale) {
        u = density;
        fs = Math.max(1f, Math.min(fontScale, 1.3f));
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    // ---------- Figur aus assets/figure.json (dieselben Formen wie in der App) ----------

    private static synchronized void loadFigure(Context c) {
        if (FRONT != null) return;
        try (InputStream in = c.getAssets().open("figure.json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            JSONObject o = new JSONObject(new String(b.toByteArray(), StandardCharsets.UTF_8));
            FRONT = shapes(o.getJSONArray("front"));
            BACK = shapes(o.getJSONArray("back"));
        } catch (Exception e) {
            FRONT = new ArrayList<>();
            BACK = new ArrayList<>();
        }
    }

    private static List<Shape> shapes(JSONArray arr) throws Exception {
        List<Shape> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONArray s = arr.getJSONArray(i);
            Shape sh = new Shape();
            String key = s.getString(0), t = s.getString(2);
            for (int k = 0; k < KEYS.length; k++) if (KEYS[k].equals(key)) sh.level = k;
            if ("e".equals(t) || "r".equals(t)) {
                sh.type = t.charAt(0);
                sh.a = new float[5];
                for (int k = 0; k < 5 && 3 + k < s.length(); k++) sh.a[k] = (float) s.optDouble(3 + k, 0);
            } else {
                sh.type = 'p';
                sh.line = "ln".equals(t);
                sh.path = parsePath(s.getString(3));
            }
            out.add(sh);
        }
        return out;
    }

    private static final Pattern TOK = Pattern.compile("[MmLlHhVvQqCcZz]|-?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE]-?\\d+)?");

    /** Einfacher SVG-Pfad-Leser für M, L, H, V, Q, C und Z (groß und klein) */
    static Path parsePath(String d) {
        List<String> t = new ArrayList<>();
        Matcher m = TOK.matcher(d);
        while (m.find()) t.add(m.group());
        Path p = new Path();
        float x = 0, y = 0, sx = 0, sy = 0;
        char cmd = 'M';
        int i = 0;
        while (i < t.size()) {
            String s = t.get(i);
            if (Character.isLetter(s.charAt(0))) {
                cmd = s.charAt(0);
                i++;
                if (cmd == 'Z' || cmd == 'z') {
                    p.close();
                    x = sx;
                    y = sy;
                    continue;
                }
            }
            boolean rel = Character.isLowerCase(cmd);
            float ox = rel ? x : 0, oy = rel ? y : 0;
            try {
                switch (Character.toUpperCase(cmd)) {
                    case 'M':
                        x = ox + Float.parseFloat(t.get(i++));
                        y = oy + Float.parseFloat(t.get(i++));
                        p.moveTo(x, y);
                        sx = x;
                        sy = y;
                        cmd = rel ? 'l' : 'L';
                        break;
                    case 'L':
                        x = ox + Float.parseFloat(t.get(i++));
                        y = oy + Float.parseFloat(t.get(i++));
                        p.lineTo(x, y);
                        break;
                    case 'H':
                        x = ox + Float.parseFloat(t.get(i++));
                        p.lineTo(x, y);
                        break;
                    case 'V':
                        y = oy + Float.parseFloat(t.get(i++));
                        p.lineTo(x, y);
                        break;
                    case 'Q': {
                        float x1 = ox + Float.parseFloat(t.get(i++)), y1 = oy + Float.parseFloat(t.get(i++));
                        x = ox + Float.parseFloat(t.get(i++));
                        y = oy + Float.parseFloat(t.get(i++));
                        p.quadTo(x1, y1, x, y);
                        break;
                    }
                    case 'C': {
                        float x1 = ox + Float.parseFloat(t.get(i++)), y1 = oy + Float.parseFloat(t.get(i++));
                        float x2 = ox + Float.parseFloat(t.get(i++)), y2 = oy + Float.parseFloat(t.get(i++));
                        x = ox + Float.parseFloat(t.get(i++));
                        y = oy + Float.parseFloat(t.get(i++));
                        p.cubicTo(x1, y1, x2, y2, x, y);
                        break;
                    }
                    default:
                        i++;
                }
            } catch (RuntimeException e) {
                break;
            }
        }
        return p;
    }

    // ---------- Zeichnen ----------

    private float sp(float v) {
        return v * u * fs;
    }

    private void font(Typeface tf, float sizeSp, int color) {
        text.setTypeface(tf);
        text.setTextSize(sp(sizeSp));
        text.setColor(color);
    }

    /** Text links, mit „…“ gekürzt, wenn er nicht passt */
    private float say(Canvas c, String s, float x, float baseline, float maxW, Paint.Align al) {
        text.setTextAlign(al);
        if (text.measureText(s) > maxW) {
            int n = text.breakText(s, true, Math.max(0, maxW - text.measureText("…")), null);
            s = s.substring(0, Math.max(0, n)).trim() + "…";
        }
        c.drawText(s, x, baseline, text);
        return text.measureText(s);
    }

    /** density: Pixel pro dp im Bild (meist die des Bildschirms) */
    static Bitmap draw(Context ctx, WidgetData w, LocalDate today, int wPx, int hPx, float density) {
        loadFigure(ctx);
        float fontScale = ctx.getResources().getConfiguration().fontScale;
        Bitmap bm = Bitmap.createBitmap(Math.max(1, wPx), Math.max(1, hPx), Bitmap.Config.ARGB_8888);
        new WidgetRenderer(density, fontScale).paint(new Canvas(bm), w, today, wPx, hPx);
        return bm;
    }

    private void paint(Canvas c, WidgetData w, LocalDate today, float W, float H) {
        float gap = 12 * u;
        if (H >= 0.55f * W) {
            float th = (H - gap) * 0.57f;
            training(c, w, today, new RectF(0, 0, W, th));
            weight(c, w, today, new RectF(0, th + gap, W, H));
        } else {
            float tw = (W - gap) * 0.6f;
            training(c, w, today, new RectF(0, 0, tw, H));
            weight(c, w, today, new RectF(tw + gap, 0, W, H));
        }
    }

    private void training(Canvas c, WidgetData w, LocalDate today, RectF r) {
        int[] lv = w.levels(today);
        int top = 0;
        for (int i = 1; i < 14; i++) if (lv[i] > lv[top]) top = i;
        float hh = sp(18);
        boolean narrow = r.width() < 250 * u;
        // Kopfzeile: stärkste Belastung links, nächstes Training rechts (schmal: kürzer)
        String right;
        if (!w.fromApp) right = "";
        else {
            LocalDate n = w.next(today);
            if (n == null) right = w.state(today, today) == WidgetData.DONE ? (narrow ? "Erledigt" : "Heute erledigt") : "Nichts geplant";
            else {
                String name = narrow ? "" : w.planName(n);
                right = (narrow ? "Nächstes: " : "") + (n.equals(today) ? "Heute" : WDL[n.getDayOfWeek().getValue() - 1]) + (name.isEmpty() ? "" : ": " + name);
            }
        }
        font(regular, 12, SOFT);
        float rw = right.isEmpty() ? 0 : Math.min(text.measureText(right), r.width() * 0.5f);
        String left = !w.fromApp ? "Öffne Heimtraining" : lv[top] > 0 ? NAMES[top] + (narrow ? " " : " · Stufe ") + lv[top] : "Alles erholt";
        font(bold, 13, INK);
        say(c, left, r.left, r.top + sp(13), r.width() - rw - 10 * u, Paint.Align.LEFT);
        font(regular, 12, SOFT);
        if (!right.isEmpty()) say(c, right, r.right, r.top + sp(13), rw, Paint.Align.RIGHT);

        RectF body = new RectF(r.left, r.top + hh + 6 * u, r.right, r.bottom);
        float figW = Math.min(body.height() * 246f / 220f, body.width() * 0.46f);
        // Raster rechtsbündig, die Figur mittig im Platz links davon
        float gridLeft = grid(c, w, today, new RectF(body.left + figW + 10 * u, body.top, body.right, body.bottom));
        float free = gridLeft - 10 * u - body.left, fx = body.left + Math.max(0, (free - figW) / 2);
        figure(c, lv, new RectF(fx, body.top, fx + figW, body.bottom));
    }

    private void figure(Canvas c, int[] lv, RectF r) {
        float s = Math.min(r.width() / 246f, r.height() / 220f);
        float dx = r.left + (r.width() - 246 * s) / 2, dy = r.top + (r.height() - 220 * s) / 2;
        c.save();
        c.translate(dx, dy);
        c.scale(s, s);
        stroke.setStrokeWidth(1.2f);
        for (Shape sh : FRONT) shape(c, sh, lv);
        c.translate(126, 0);
        for (Shape sh : BACK) shape(c, sh, lv);
        c.restore();
    }

    private void shape(Canvas c, Shape sh, int[] lv) {
        boolean muscle = sh.level >= 0;
        if (sh.line) {
            stroke.setColor(0x29000000);
            c.drawPath(sh.path, stroke);
            return;
        }
        fill.setColor(muscle ? Z[Math.max(0, Math.min(7, lv[sh.level]))] : NEUTRAL);
        stroke.setColor(RIM);
        if (sh.type == 'e') {
            float[] a = sh.a;
            RectF o = new RectF(a[0] - a[2], a[1] - a[3], a[0] + a[2], a[1] + a[3]);
            c.save();
            if (a[4] != 0) c.rotate(a[4], a[0], a[1]);
            c.drawOval(o, fill);
            if (muscle) c.drawOval(o, stroke);
            c.restore();
        } else if (sh.type == 'r') {
            float[] a = sh.a;
            RectF o = new RectF(a[0], a[1], a[0] + a[2], a[1] + a[3]);
            c.drawRoundRect(o, a[4], a[4], fill);
            if (muscle) c.drawRoundRect(o, a[4], a[4], stroke);
        } else {
            c.drawPath(sh.path, fill);
            if (muscle) c.drawPath(sh.path, stroke);
        }
    }

    /** Vier Wochen: vorletzte, letzte, diese, nächste. Gefüllt trainiert, Ring geplant, grauer Ring ausgelassen. */
    /** Gibt die linke Kante des gezeichneten Rasters zurück */
    private float grid(Canvas c, WidgetData w, LocalDate today, RectF r) {
        LocalDate mon = today.minusDays(today.getDayOfWeek().getValue() - 1), first = mon.minusDays(14);
        float headH = sp(16), g = 3 * u;
        font(regular, 11, SOFT);
        float labW = text.measureText("KW 52") + 6 * u;
        float cell = Math.min((r.width() - labW) / 7f, (r.height() - headH - 3 * g) / 4f);
        if (cell < 16 * u) {
            labW = 0;
            cell = Math.min(r.width() / 7f, (r.height() - headH - 3 * g) / 4f);
        }
        cell = Math.max(6 * u, Math.min(cell, 34 * u));
        float gw = labW + 7 * cell, gh = headH + 4 * cell + 3 * g;
        float x0 = r.right - gw, y0 = r.top + Math.max(0, (r.height() - gh) / 2);
        text.setTextAlign(Paint.Align.CENTER);
        for (int k = 0; k < 7; k++) c.drawText(WD[k], x0 + labW + k * cell + cell / 2, y0 + sp(11), text);
        for (int row = 0; row < 4; row++) {
            float y = y0 + headH + row * (cell + g);
            LocalDate wk = first.plusDays(7L * row);
            if (labW > 0) {
                boolean now = row == 2;
                font(now ? bold : regular, 11, now ? INK : SOFT);
                text.setTextAlign(Paint.Align.LEFT);
                c.drawText("KW " + wk.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), x0, y + cell / 2 + sp(4), text);
            }
            for (int k = 0; k < 7; k++) {
                LocalDate d = wk.plusDays(k);
                float cx = x0 + labW + k * cell + cell / 2, cy = y + cell / 2;
                if (d.equals(today)) {
                    fill.setColor(BOX);
                    float in = cell * 0.06f;
                    c.drawRoundRect(new RectF(cx - cell / 2 + in, y + in, cx + cell / 2 - in, y + cell - in), cell * 0.25f, cell * 0.25f, fill);
                }
                int st = w.state(d, today);
                float mk = cell * 0.29f;
                if (st == WidgetData.DONE) {
                    fill.setColor(ACC);
                    c.drawCircle(cx, cy, mk, fill);
                } else if (st == WidgetData.PLAN || st == WidgetData.MISS) {
                    stroke.setColor(st == WidgetData.PLAN ? ACC : LINE);
                    stroke.setStrokeWidth(Math.max(1.5f * u, cell * 0.08f));
                    c.drawCircle(cx, cy, mk - stroke.getStrokeWidth() / 2, stroke);
                } else {
                    fill.setColor(TRACK);
                    c.drawCircle(cx, cy, Math.max(1.5f * u, cell * 0.08f), fill);
                }
            }
        }
        return x0;
    }

    /** Gewicht der letzten 30 Tage */
    private void weight(Canvas c, WidgetData w, LocalDate today, RectF r) {
        LocalDate from = today.minusDays(29);
        List<WidgetData.Weight> pts = new ArrayList<>();
        for (Map.Entry<LocalDate, WidgetData.Weight> e : w.weights.subMap(from, true, today, true).entrySet()) pts.add(e.getValue());
        font(bold, 13, INK);
        say(c, r.width() < 230 * u ? "Gewicht" : "Gewicht · 30 Tage", r.left, r.top + sp(13), r.width() * 0.6f, Paint.Align.LEFT);
        if (pts.size() > 1) {
            double dd = pts.get(pts.size() - 1).kg - pts.get(0).kg;
            String delta = (dd > 0.004 ? "+" : dd < -0.004 ? "−" : "±") + WidgetData.kg(Math.abs(dd)) + " kg";
            font(regular, 12, SOFT);
            say(c, delta, r.right, r.top + sp(13), r.width() * 0.4f, Paint.Align.RIGHT);
        }
        RectF p = new RectF(r.left, r.top + sp(18) + 6 * u, r.right, r.bottom);
        if (pts.isEmpty()) {
            fill.setColor(BOX);
            c.drawRoundRect(p, 12 * u, 12 * u, fill);
            font(regular, 13, SOFT);
            text.setTextAlign(Paint.Align.CENTER);
            String s = w.weights.isEmpty() ? "Noch kein Gewicht eingetragen" : "Keine Einträge in den letzten 30 Tagen";
            say(c, s, p.centerX(), p.centerY() + sp(4), p.width() - 16 * u, Paint.Align.CENTER);
            return;
        }
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (WidgetData.Weight x : pts) {
            lo = Math.min(lo, x.kg);
            hi = Math.max(hi, x.kg);
        }
        double span = Math.max(hi - lo, 0.6), mid = (lo + hi) / 2;
        lo = mid - span * 0.68;
        hi = mid + span * 0.68;
        double[] steps = {0.1, 0.2, 0.25, 0.5, 1, 2, 2.5, 5, 10, 20};
        double st = 20;
        for (double s : steps) if ((hi - lo) / s <= 3.2) { st = s; break; }
        font(regular, 10, SOFT);
        float labW = text.measureText("100,0") + 6 * u, axisH = sp(13);
        RectF a = new RectF(p.left + labW, p.top, p.right, p.bottom - axisH);
        stroke.setStrokeWidth(1 * u);
        stroke.setColor(TRACK);
        text.setTextAlign(Paint.Align.RIGHT);
        int dec = st >= 1 ? 0 : Math.abs(st * 10 - Math.round(st * 10)) < 1e-6 ? 1 : 2;
        for (double v = Math.ceil(lo / st - 1e-9) * st; v <= hi + 1e-9; v += st) {
            float y = (float) (a.top + (hi - v) / (hi - lo) * a.height());
            c.drawLine(a.left, y, a.right, y, stroke);
            c.drawText(String.format(Locale.GERMANY, "%." + dec + "f", v), a.left - 5 * u, y + sp(3.5f), text);
        }
        text.setTextAlign(Paint.Align.LEFT);
        c.drawText(from.getDayOfMonth() + "." + from.getMonthValue() + ".", a.left, p.bottom - sp(1), text);
        text.setTextAlign(Paint.Align.RIGHT);
        c.drawText("heute", a.right, p.bottom - sp(1), text);
        Path line = new Path();
        float lx = 0, ly = 0;
        for (int i = 0; i < pts.size(); i++) {
            WidgetData.Weight x = pts.get(i);
            long day = java.time.temporal.ChronoUnit.DAYS.between(from, x.d);
            lx = a.left + 4 * u + (a.width() - 8 * u) * day / 29f;
            ly = (float) (a.top + (hi - x.kg) / (hi - lo) * a.height());
            if (i == 0) line.moveTo(lx, ly);
            else line.lineTo(lx, ly);
        }
        stroke.setColor(ACC);
        stroke.setStrokeWidth(2.2f * u);
        if (pts.size() > 1) c.drawPath(line, stroke);
        fill.setColor(ACC);
        float dot = pts.size() > 20 ? 2.2f * u : 2.8f * u;
        for (int i = 0; i < pts.size() - 1; i++) {
            WidgetData.Weight x = pts.get(i);
            long day = java.time.temporal.ChronoUnit.DAYS.between(from, x.d);
            c.drawCircle(a.left + 4 * u + (a.width() - 8 * u) * day / 29f, (float) (a.top + (hi - x.kg) / (hi - lo) * a.height()), dot, fill);
        }
        fill.setColor(GROUND);
        c.drawCircle(lx, ly, 4.5f * u, fill);
        stroke.setStrokeWidth(2.4f * u);
        c.drawCircle(lx, ly, 4.5f * u, stroke);
    }

    /** Für TalkBack: was das Bild zeigt */
    static String describe(WidgetData w, LocalDate today) {
        StringBuilder b = new StringBuilder();
        if (!w.fromApp) b.append("Noch keine Daten aus Heimtraining. ");
        else {
            int[] lv = w.levels(today);
            List<String> on = new ArrayList<>();
            for (int s = 7; s >= 1; s--) for (int i = 0; i < 14; i++) if (lv[i] == s) on.add(NAMES[i] + " Stufe " + s);
            b.append("Muskelbelastung: ").append(on.isEmpty() ? "alle Muskelgruppen erholt" : String.join(", ", on)).append(". ");
            LocalDate mon = today.minusDays(today.getDayOfWeek().getValue() - 1);
            b.append("Diese Woche: ");
            String[] word = {"frei", "trainiert", "geplant", "ausgelassen"};
            for (int k = 0; k < 7; k++) {
                LocalDate d = mon.plusDays(k);
                b.append(WDL[k]).append(' ').append(word[w.state(d, today)]).append(k < 6 ? ", " : ". ");
            }
            LocalDate n = w.next(today);
            if (n != null) b.append("Nächstes Training: ").append(n.equals(today) ? "heute" : WDL[n.getDayOfWeek().getValue() - 1]).append(". ");
        }
        WidgetData.Weight last = w.latest();
        if (last != null) b.append("Gewicht zuletzt ").append(WidgetData.kg(last.kg)).append(" Kilogramm.");
        return b.toString();
    }
}
