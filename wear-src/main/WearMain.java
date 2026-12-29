package __PKG__;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import java.util.HashMap;
import android.widget.Button;
import android.widget.Toast;
import java.util.ArrayList;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class WearMain extends Activity {
    LinearLayout l;
    ScrollView sv;
    String screen = "home";
    int gapM = 10;
    String crK = "", vKind = "", vField = "", vText = "";
    View curV = null;
    String wkPart = "", wkName = "", wkEid = "", cdName = "";
    double cdKm = 3;
    int cdMin = 30;
    double wkW = 20;
    int wkR = 10;
    long restEnd = 0;
    TextView restTv = null;
    final HashMap<String, Double> wkBest = new HashMap<>();
    final Handler hd = new Handler(Looper.getMainLooper());
    final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (restEnd > 0 && "wke".equals(screen)) {
                long left = restEnd - System.currentTimeMillis();
                if (left <= 0) { restEnd = 0; WearTimer.vib(WearMain.this, new long[]{0, 400, 150, 400}); draw(); }
                else { if (restTv != null) restTv.setText("⏱ 쉬는 시간 " + (left / 60000) + ":" + String.format(Locale.KOREA, "%02d", (left / 1000) % 60)); hd.postDelayed(this, 500); }
            }
        }
    };
    boolean stale = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF101522);
        l = WearUi.column(this);
        sv.addView(l);
        setContentView(sv);
        if (Build.VERSION.SDK_INT >= 33) {
            try { requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1); } catch (Exception e) { /* 무시 */ }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        draw();
        WearStore.pull(this, () -> runOnUiThread(this::draw));
    }

    @Override
    public void onBackPressed() {
        if ("wke".equals(screen)) restEnd = 0;
        if ("home".equals(screen)) super.onBackPressed(); else go(up());
    }

    /* 한 단계 위 화면 */
    String up() {
        switch (screen) {
            case "wke": return "wkn";
            case "wkn": case "cd": return "wk";
            case "cde": return "cd";
            case "crk": case "hab": return "crit";
            case "plan2": return "plan";
            case "wg": return "week";
            case "mood": return "rf";
            case "gap": case "snd": return "rt";
            default: return "home";
        }
    }

    Button back() { return WearUi.btn(this, "‹ 뒤로", 0xFF37474F, () -> go(up())); }

    static String won(int n) { return String.format(Locale.KOREA, "%,d", n); }

    void go(String s) { if (!"snd".equals(s) && WearSound.preview) { WearSound.preview = false; if (!WearSound.focusRunning()) WearSound.stop(); } screen = s; draw(); sv.post(() -> { sv.scrollTo(0, curV == null ? 0 : Math.max(0, curV.getTop() - WearUi.dp(this, 40))); sv.requestFocus(); }); }

    static int hm(String s) {
        try { String[] p = s.split(":"); return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]); } catch (Exception e) { return -1; }
    }

    /* 워치에서 바꾼 값 반영 */
    boolean st(JSONObject loc, String k, String id, boolean def) {
        JSONObject o = loc.optJSONObject(k);
        return o != null && o.has(id) ? o.optBoolean(id, def) : def;
    }

    void setLoc(String k, String id, Object v) {
        JSONObject lo = WearStore.loc(this);
        try { WearStore.locSub(lo, k).put(id, v); } catch (Exception e) { /* 무시 */ }
        WearStore.saveLoc(this, lo);
    }

    void send(String k, Object... kv) {
        try { JSONObject o = new JSONObject(); for (int i = 0; i + 1 < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); WearStore.log(this, k, o); } catch (Exception e) { /* 무시 */ }
    }

    void draw() {
        l.removeAllViews();
        curV = null;
        JSONObject c = WearStore.conf(this);
        stale = !WearStore.today().equals(c.optString("date"));
        if ("plan".equals(screen)) { drawPlan(c); return; }
        if ("plan2".equals(screen)) { drawPlan2(c); return; }
        if ("week".equals(screen)) { drawWeek(c); return; }
        if ("todo".equals(screen)) { drawTodo(c); return; }
        if ("fin".equals(screen)) { drawFin(c); return; }
        if ("cd".equals(screen)) { drawCd(c); return; }
        if ("cde".equals(screen)) { drawCde(c); return; }
        if ("rt".equals(screen)) { drawRt(c); return; }
        if ("hab".equals(screen)) { drawHab(c); return; }
        if ("crit".equals(screen)) { drawCrit(c); return; }
        if ("crk".equals(screen)) { drawCrk(c); return; }
        if ("wg".equals(screen)) { drawWg(c); return; }
        if ("rf".equals(screen)) { drawRf(c); return; }
        if ("vok".equals(screen)) { drawVok(); return; }
        if ("snd".equals(screen)) { drawSnd(); return; }
        if ("wk".equals(screen)) { drawWk(c); return; }
        if ("wkn".equals(screen)) { drawWkn(c); return; }
        if ("wke".equals(screen)) { drawWke(c); return; }
        if ("gap".equals(screen)) { drawGap(c); return; }
        if ("mood".equals(screen)) { drawMood(c); return; }
        if ("mem".equals(screen)) { drawMem(c); return; }
        drawHome(c);
    }

    /* 그날 할 일: 가장 중요한 일 + 기한이 된 할 일 */
    int todoLeft(JSONObject c, JSONObject loc) {
        int n = 0;
        JSONArray pri = c.optJSONArray("pri"), tk = c.optJSONArray("tasks");
        if (pri != null) for (int i = 0; i < pri.length(); i++) { JSONObject p = pri.optJSONObject(i); if (p != null && !st(loc, "pri", "" + p.optInt("i"), p.optBoolean("done"))) n++; }
        if (tk != null) for (int i = 0; i < tk.length(); i++) { JSONObject t = tk.optJSONObject(i); if (t != null && !st(loc, "task", t.optString("id"), false)) n++; }
        return n;
    }

    void drawHome(JSONObject c) {
        boolean fresh = !stale;
        JSONObject loc = WearStore.loc(this);
        l.addView(WearUi.tv(this, c.optString("app", "성장일지"), 15, 0xFFFFFFFF, true));
        if (WearTimer.type != null) {
            l.addView(WearUi.btn(this, "▶ 진행 중 · " + WearTimer.curName(), 0xFFE07B00, () -> startActivity(new Intent(this, WearRun.class))));
        }
        if (!fresh) {
            l.addView(WearUi.tv(this, "휴대폰 앱을 열면 오늘 자료가 들어옵니다." + (c.optString("date").length() > 0 ? " (받은 자료 " + c.optString("date").substring(5) + ")" : ""), 11, 0xFFB0B8C8, false));
            l.addView(WearUi.btn(this, "🔄 오늘 자료 다시 받기", 0xFF37474F, () -> {
                send("req");
                Toast.makeText(this, "휴대폰에 요청했습니다", Toast.LENGTH_SHORT).show();
                WearStore.pull(this, () -> runOnUiThread(this::draw));
            }));
        }
        /* 📊 이번 주 */
        JSONObject wk = c.optJSONObject("week");
        if (wk != null) {
            int t = wk.optInt("t", -1), pv = wk.optInt("p", -1);
            l.addView(WearUi.one(WearUi.btn(this, "📊 " + (t < 0 ? "이번 주 –" : pv < 0 ? "이번 주 " + t + "점" : t + "점 · 지난주 " + pv), WearUi.scCol(Math.max(0, t)), () -> go("week"))));
        }
        /* 📅 지금 · 다음 */
        JSONArray plan = c.optJSONArray("plan");
        if (fresh && plan != null) {
            int nowM = hm(new SimpleDateFormat("HH:mm", Locale.KOREA).format(new Date()));
            JSONObject cur = null, nxt = null;
            for (int i = 0; i < plan.length(); i++) {
                JSONObject p = plan.optJSONObject(i);
                if (p == null) continue;
                int s = hm(p.optString("s")), e = hm(p.optString("e"));
                if (s < 0 || e < 0) continue;
                if (e <= s) e += 1440;
                if (s <= nowM && nowM < e && cur == null) cur = p;
                if (s > nowM && nxt == null) nxt = p;
            }
            if (cur != null) {
                final JSONObject cp = cur;
                final String a = cur.optString("act", "계획");
                int e0 = hm(cur.optString("e"));
                if (e0 <= hm(cur.optString("s"))) e0 += 1440;
                final int left = Math.max(5, e0 - nowM);
                final String pid = "" + cur.optInt("i", -1);
                boolean done = st(loc, "pd", pid, cur.optBoolean("done", false));
                l.addView(WearUi.tv(this, "지금 · " + cur.optString("s") + "~" + cur.optString("e"), 11, 0xFFB0B8C8, false));
                LinearLayout r = WearUi.row(this);
                r.addView(WearUi.one(WearUi.sbtn(this, "🎯 " + a, 0xFFC62828, () -> WearTimer.startFocus(this, a, left))));
                r.addView(WearUi.sbtn(this, done ? "✓ 했음" : "○ 했음", done ? 0xFF37474F : 0xFF2E7D32, () -> {
                    if (st(WearStore.loc(this), "pd", pid, cp.optBoolean("done", false))) return;
                    setLoc("pd", pid, true); send("pdone", "i", cp.optInt("i", -1), "s", cp.optString("s"), "act", a); WearTimer.vib(this, new long[]{0, 60}); draw();
                }));
                l.addView(r);
            }
            if (nxt != null) l.addView(WearUi.tv(this, "다음 " + nxt.optString("s") + " · " + nxt.optString("act"), 11, 0xFFB0B8C8, false));
        }
        int td = fresh ? todoLeft(c, loc) : 0;
        two("✅ 챙길 것", 0xFF2E6B4F, () -> go("crit"), "📋 할 일" + (td > 0 ? " " + td : ""), 0xFF5A4300, () -> go("todo"));
        two("📅 일정", 0xFF23397A, () -> go("plan"), "＋ 일정 🎤", 0xFF2A3348, () -> voice("pladd", "", "예) 오후 3시 회의 1시간"));
        two("💰 가계부", 0xFF0E5A6B, () -> go("fin"), "🌙 기록", 0xFF3B2A5A, () -> go("rf"));
        two("💪 운동", 0xFF6B3A1E, () -> go("wk"), "🎯 몰입", 0xFF8E2430, () -> go("rt"));
        /* 📖 성경 앱 */
        try {
            final Intent bi = getPackageManager().getLaunchIntentForPackage(getPackageName() + ".bible");
            if (bi != null) l.addView(WearUi.btn(this, "📖 성경 앱 열기", 0xFF4A2A7A, () -> startActivity(bi)));
        } catch (Exception e) { /* 무시 */ }
        long at = WearStore.p(this).getLong("confAt", 0L);
        String perr = WearStore.p(this).getString("pullErr", "");
        SimpleDateFormat hf = new SimpleDateFormat("M/d HH:mm", Locale.KOREA);
        l.addView(WearUi.tv(this, (at > 0 ? "폰 자료 " + hf.format(new Date(at)) : "아직 휴대폰과 연결 전") + " · 보낸 기록 " + WearStore.p(this).getInt("sent", 0) + (perr.length() > 0 ? "\n⚠️ " + perr : ""), 10, 0xFF7F8AA0, false));
    }

    void two(String a, int ca, Runnable ra, String b, int cb, Runnable rb) {
        LinearLayout r = WearUi.row(this);
        r.addView(WearUi.one(WearUi.sbtn(this, a, ca, ra)));
        r.addView(WearUi.one(WearUi.sbtn(this, b, cb, rb)));
        l.addView(r);
    }

    /* ===== 📊 이번 주 ===== */
    void drawWeek(JSONObject c) {
        JSONObject wk = c.optJSONObject("week");
        int t = wk == null ? -1 : wk.optInt("t", -1), pv = wk == null ? -1 : wk.optInt("p", -1);
        l.addView(WearUi.tv(this, "📊 이번 주", 15, 0xFFFFFFFF, true));
        l.addView(WearUi.tv(this, t < 0 ? "–" : t + "점", 26, t > 75 ? 0xFF66BB6A : t > 50 ? 0xFFFFCA28 : 0xFFE8ECF4, true));
        l.addView(WearUi.tv(this, (wk == null ? "" : wk.optString("d") + "요일까지") + (pv < 0 ? "" : " · 지난주 " + pv + "점"), 11, 0xFFB0B8C8, false));
        JSONArray wp = c.optJSONArray("wp");
        if (wp != null) for (int i = 0; i < wp.length(); i++) {
            JSONArray p = wp.optJSONArray(i);
            if (p == null) continue;
            int v = p.optInt(1, -1);
            LinearLayout r = WearUi.row(this);
            TextView a = WearUi.tv(this, p.optString(0), 12, 0xFFE8ECF4, false), b = WearUi.tv(this, v < 0 ? "–" : "" + v, 12, v > 75 ? 0xFF66BB6A : v > 50 ? 0xFFFFCA28 : 0xFFB0B8C8, true);
            a.setGravity(android.view.Gravity.START); b.setGravity(android.view.Gravity.END);
            a.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            b.setLayoutParams(new LinearLayout.LayoutParams(WearUi.dp(this, 40), LinearLayout.LayoutParams.WRAP_CONTENT));
            r.addView(a); r.addView(b); l.addView(r);
        }
        l.addView(WearUi.btn(this, "🎯 이번 주 목표 ›", 0xFF5A4300, () -> go("wg")));
        l.addView(back());
    }

    /* ===== 📋 할 일 ===== */
    void drawTodo(JSONObject c) {
        l.addView(WearUi.tv(this, "📋 할 일", 15, 0xFFFFFFFF, true));
        JSONArray pri = stale ? null : c.optJSONArray("pri"), tk = stale ? null : c.optJSONArray("tasks");
        JSONObject loc = WearStore.loc(this);
        int n = 0;
        if (pri != null) for (int i = 0; i < pri.length(); i++) {
            final JSONObject p = pri.optJSONObject(i);
            if (p == null) continue;
            n++;
            final String id = "" + p.optInt("i");
            final boolean on = st(loc, "pri", id, p.optBoolean("done"));
            l.addView(WearUi.btn(this, (on ? "✓ " : "⭐ ") + p.optString("t"), on ? 0xFF2E7D32 : 0xFF5A4300, () -> {
                setLoc("pri", id, !on); send("pri", "i", p.optInt("i"), "done", !on); WearTimer.vib(this, new long[]{0, 40}); draw();
            }));
        }
        if (tk != null) for (int i = 0; i < tk.length(); i++) {
            final JSONObject t = tk.optJSONObject(i);
            if (t == null) continue;
            n++;
            final String id = t.optString("id"), d = t.optString("d");
            final boolean on = st(loc, "task", id, false);
            l.addView(WearUi.btn(this, (on ? "✓ " : "○ ") + t.optString("t") + (d.length() > 0 && !on ? " · " + d : ""), on ? 0xFF2E7D32 : 0xFF2A3348, () -> {
                setLoc("task", id, !on); send("task", "id", id, "done", !on); WearTimer.vib(this, new long[]{0, 40}); draw();
            }));
        }
        if (n == 0) l.addView(WearUi.tv(this, stale ? "휴대폰 앱을 열면 들어옵니다." : "오늘 할 일이 없습니다.", 11, 0xFFB0B8C8, false));
        l.addView(back());
    }

    /* ===== 💰 가계부 ===== */
    void drawFin(JSONObject c) {
        l.addView(WearUi.tv(this, "💰 오늘 가계부", 15, 0xFFFFFFFF, true));
        JSONObject f = stale ? null : c.optJSONObject("fin");
        JSONObject lf = WearStore.loc(this).optJSONObject("fin");
        String add = lf == null ? "" : lf.optString("t");
        final boolean z = add.length() == 0 && st(WearStore.loc(this), "fin0", "z", f != null && f.optInt("z") == 1);
        if (f != null) {
            l.addView(WearUi.tv(this, z ? "안 씀" : won(f.optInt("s")) + "원", 22, 0xFFFFFFFF, true));
            if (f.optInt("b") > 0) l.addView(WearUi.tv(this, "하루 " + won(f.optInt("b")) + "원", 11, 0xFFB0B8C8, false));
            JSONArray L = f.optJSONArray("L");
            if (L != null) for (int i = 0; i < L.length(); i++) {
                JSONArray x = L.optJSONArray(i);
                if (x != null) l.addView(WearUi.tv(this, x.optString(0) + "  " + (x.optInt(1) < 0 ? "+" : "") + won(Math.abs(x.optInt(1))), 12, 0xFFE8ECF4, false));
            }
        }
        if (add.length() > 0) for (String t : add.split("\n")) l.addView(WearUi.tv(this, "⏳ " + t, 11, 0xFF7F8AA0, false));
        l.addView(WearUi.btn(this, "🎤 쓴 돈 말하기", 0xFF0E5A6B, () -> voice("fin", "", "예) 점심 9000원")));
        if (add.length() == 0 && (f == null || f.optJSONArray("L") == null || f.optJSONArray("L").length() == 0))
            l.addView(WearUi.btn(this, z ? "✓ 오늘은 안 씀" : "○ 오늘은 안 씀", z ? 0xFF2E7D32 : 0xFF2A3348, () -> { setLoc("fin0", "z", !z); send("fin0", "on", !z); WearTimer.vib(this, new long[]{0, 40}); draw(); }));
        l.addView(back());
    }

    /* ===== 🏃 유산소 ===== */
    void drawCd(JSONObject c) {
        l.addView(WearUi.tv(this, "🏃 유산소", 15, 0xFFFFFFFF, true));
        JSONObject cd = c.optJSONObject("cd");
        JSONArray L = cd == null ? null : cd.optJSONArray("L");
        final JSONObject last = cd == null ? null : cd.optJSONObject("last");
        if (L == null || L.length() == 0) l.addView(WearUi.tv(this, "휴대폰 앱을 열면 들어옵니다.", 11, 0xFFB0B8C8, false));
        else for (int i = 0; i < L.length(); i++) {
            final String n = L.optString(i);
            final JSONArray la = last == null ? null : last.optJSONArray(n);
            l.addView(WearUi.one(WearUi.btn(this, n + (la == null ? "" : "  " + cdText(la.optDouble(0), la.optInt(1))), la == null ? 0xFF2A3348 : 0xFF6B3A1E, () -> {
                cdName = n; cdKm = la == null ? 0 : la.optDouble(0, 0); cdMin = la == null || la.optInt(1) <= 0 ? 30 : la.optInt(1); go("cde");
            })));
        }
        l.addView(back());
    }

    static String cdText(double km, int min) { return ((km > 0 ? kg(km) + "km" : "") + (min > 0 ? " " + min + "분" : "")).trim(); }

    void drawCde(JSONObject c) {
        l.addView(WearUi.tv(this, "🏃 " + cdName, 15, 0xFFFFFFFF, true));
        LinearLayout r = WearUi.row(this);
        r.addView(WearUi.sbtn(this, "－", 0xFF37474F, () -> { cdKm = Math.max(0, Math.round((cdKm - 0.1) * 10) / 10.0); draw(); }));
        r.addView(WearUi.sbtn(this, kg(cdKm) + "km", 0xFF6B3A1E, () -> {}));
        r.addView(WearUi.sbtn(this, "＋", 0xFF37474F, () -> { cdKm = Math.round((cdKm + 0.1) * 10) / 10.0; draw(); }));
        l.addView(r);
        two("−1km", 0xFF2A3348, () -> { cdKm = Math.max(0, Math.round((cdKm - 1) * 10) / 10.0); draw(); }, "+1km", 0xFF2A3348, () -> { cdKm = Math.round((cdKm + 1) * 10) / 10.0; draw(); });
        LinearLayout r2 = WearUi.row(this);
        r2.addView(WearUi.sbtn(this, "－", 0xFF37474F, () -> { cdMin = Math.max(0, cdMin - 1); draw(); }));
        r2.addView(WearUi.sbtn(this, cdMin + "분", 0xFF6B3A1E, () -> {}));
        r2.addView(WearUi.sbtn(this, "＋", 0xFF37474F, () -> { cdMin++; draw(); }));
        l.addView(r2);
        two("−10분", 0xFF2A3348, () -> { cdMin = Math.max(0, cdMin - 10); draw(); }, "+10분", 0xFF2A3348, () -> { cdMin += 10; draw(); });
        if (cdKm > 0 && cdMin > 0) { int sec = (int) Math.round(cdMin * 60 / cdKm); l.addView(WearUi.tv(this, "페이스 " + (sec / 60) + "'" + String.format(Locale.KOREA, "%02d", sec % 60) + "\"/km", 12, 0xFFFFD166, false)); }
        l.addView(WearUi.btn(this, "✓ 기록 넣기", 0xFF2E7D32, () -> {
            if (cdKm <= 0 && cdMin <= 0) return;
            send("wkc", "name", cdName, "km", cdKm, "min", cdMin); addLocLine("cd", "t", cdName + " " + cdText(cdKm, cdMin)); WearTimer.vib(this, new long[]{0, 60}); go("wk");
        }));
        l.addView(back());
    }

    /* ===== ✅ 습관 ===== */
    void drawHab(JSONObject c) {
        l.addView(WearUi.tv(this, "🔁 습관", 15, 0xFFFFFFFF, true));
        JSONArray hb = stale ? null : c.optJSONArray("habits");
        JSONObject loc = WearStore.loc(this);
        if (hb == null || hb.length() == 0) l.addView(WearUi.tv(this, "오늘 습관이 없습니다.", 11, 0xFFB0B8C8, false));
        else for (int i = 0; i < hb.length(); i++) {
            final JSONObject h = hb.optJSONObject(i);
            if (h == null) continue;
            final String id = h.optString("id");
            final boolean on = st(loc, "hab", id, h.optBoolean("done"));
            l.addView(WearUi.btn(this, (on ? "✓ " : "○ ") + h.optString("n"), on ? 0xFF2E7D32 : 0xFF2A3348, () -> {
                setLoc("hab", id, !on); send("hab", "hid", id, "done", !on); WearTimer.vib(this, new long[]{0, 40}); draw();
            }));
        }
        l.addView(back());
    }

    /* ===== 🎯 몰입 · 루틴 ===== */
    void drawRt(JSONObject c) {
        l.addView(WearUi.tv(this, "🎯 몰입", 15, 0xFFFFFFFF, true));
        JSONArray fs = c.optJSONArray("focus");
        int[] def = {15, 25, 45, 60};
        int cnt = fs == null || fs.length() == 0 ? def.length : fs.length();
        LinearLayout fr = WearUi.row(this);
        for (int i = 0; i < cnt; i++) {
            final int m = fs == null || fs.length() == 0 ? def[i] : fs.optInt(i, 25);
            if (i > 0 && i % 3 == 0) { l.addView(fr); fr = WearUi.row(this); }
            fr.addView(WearUi.sbtn(this, m + "분", 0xFF8E2430, () -> WearTimer.startFocus(this, "집중", m)));
        }
        l.addView(fr);
        l.addView(WearUi.btn(this, WearSound.N[WearSound.cur(this)] + " ›", 0xFF0E5A6B, () -> go("snd")));
        l.addView(WearUi.head(this, "🔁 루틴"));
        JSONArray rs = c.optJSONArray("routines");
        if (rs == null || rs.length() == 0) l.addView(WearUi.tv(this, "휴대폰 앱을 한 번 열면 루틴이 들어옵니다.", 11, 0xFFB0B8C8, false));
        else for (int i = 0; i < rs.length(); i++) {
            final JSONObject r = rs.optJSONObject(i);
            if (r == null) continue;
            JSONArray it = r.optJSONArray("items");
            int n = it == null ? 0 : it.length(), tot = 0;
            for (int k = 0; k < n; k++) tot += it.optJSONObject(k) == null ? 0 : it.optJSONObject(k).optInt("m", 0);
            l.addView(WearUi.one(WearUi.btn(this, r.optString("name") + " · " + n + "개 " + tot + "분", 0xFF23397A, () -> WearTimer.startRoutine(this, r))));
        }
        if (!stale && c.optJSONObject("gap") != null) {
            l.addView(WearUi.head(this, "⏱️ 짜투리 시간"));
            LinearLayout r = WearUi.row(this);
            int[] ms = {5, 10, 15, 30};
            for (int m : ms) { final int mm = m; r.addView(WearUi.sbtn(this, m + "분", 0xFF0E5A6B, () -> { gapM = mm; go("gap"); })); }
            l.addView(r);
        }
        l.addView(back());
    }

    void drawGap(JSONObject c) {
        l.addView(WearUi.tv(this, "⏱️ 짜투리 " + gapM + "분", 15, 0xFFFFFFFF, true));
        JSONObject g = c.optJSONObject("gap");
        JSONArray L = g == null ? null : g.optJSONArray("" + gapM);
        JSONObject loc = WearStore.loc(this);
        if (L == null || L.length() == 0) l.addView(WearUi.tv(this, "이 시간에 맞는 제안이 없습니다.", 11, 0xFFB0B8C8, false));
        else for (int i = 0; i < L.length(); i++) {
            final JSONObject x = L.optJSONObject(i);
            if (x == null) continue;
            final String key = x.optString("k");
            final boolean done = st(loc, "gap", key, false);
            final int m = Math.max(1, x.optInt("m", gapM) > 0 ? x.optInt("m", gapM) : 1);
            l.addView(WearUi.tv(this, x.optString("e") + " " + x.optString("t") + (x.optInt("m") > 0 ? " · " + x.optInt("m") + "분" : ""), 12, done ? 0xFF7F8AA0 : 0xFFE8ECF4, false));
            LinearLayout r = WearUi.row(this);
            if (x.optInt("m") > 0) r.addView(WearUi.sbtn(this, "▶ 시작", 0xFF0E5A6B, () -> { send("gap", "key", key, "t", x.optString("t"), "m", x.optInt("m"), "a", x.optString("a"), "e", x.optString("e")); setLoc("gap", key, true); WearTimer.startFocus(this, x.optString("t"), m); }));
            r.addView(WearUi.sbtn(this, done ? "✓ 했음" : "✓ 했어요", done ? 0xFF37474F : 0xFF2E7D32, () -> {
                if (done) return;
                setLoc("gap", key, true); send("gap", "key", key, "t", x.optString("t"), "m", x.optInt("m"), "a", x.optString("a"), "e", x.optString("e")); WearTimer.vib(this, new long[]{0, 60}); draw();
            }));
            l.addView(r);
        }
        l.addView(back());
    }

    void drawMood(JSONObject c) {
        l.addView(WearUi.tv(this, "💗 오늘의 감정", 15, 0xFFFFFFFF, true));
        JSONArray E = c.optJSONArray("emos");
        JSONObject loc = WearStore.loc(this);
        JSONObject cm = c.optJSONObject("mood");
        JSONArray base = cm == null ? new JSONArray() : cm.optJSONArray("tags");
        if (E == null) E = new JSONArray();
        for (int i = 0; i < E.length(); i++) {
            final String t = E.optString(i);
            boolean def = false;
            if (base != null) for (int k = 0; k < base.length(); k++) if (t.equals(base.optString(k))) def = true;
            final boolean on = st(loc, "tag", t, def);
            l.addView(WearUi.btn(this, (on ? "☑ " : "☐ ") + t, on ? 0xFF6A3FB5 : 0xFF2A3348, () -> {
                setLoc("tag", t, !on); send("tag", "t", t, "on", !on); WearTimer.vib(this, new long[]{0, 30}); draw();
            }));
        }
        l.addView(back());
    }

    void drawMem(JSONObject c) {
        JSONObject m = c.optJSONObject("mem");
        l.addView(WearUi.tv(this, "🧠 오늘의 암송", 13, 0xFF9FB4EE, true));
        if (m != null) {
            l.addView(WearUi.tv(this, m.optString("r"), 15, 0xFFFFD166, true));
            l.addView(WearUi.body(this, m.optString("x"), WearStore.p(this).getInt("fsz", 15)));
            if (m.optString("t").length() > 0) l.addView(WearUi.tv(this, m.optString("t"), 11, 0xFFB0B8C8, false));
        }
        l.addView(back());
    }

    /* ===== 🎤 말로 넣기 ===== */
    void voice(String kind, String field, String prompt) {
        vKind = kind; vField = field;
        try {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR");
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, prompt);
            startActivityForResult(i, 77);
        } catch (Exception e) {
            Toast.makeText(this, "이 워치에서 음성 입력을 쓸 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int rq, int rs, Intent d) {
        super.onActivityResult(rq, rs, d);
        if (rq != 77 || rs != RESULT_OK || d == null) return;
        ArrayList<String> r = d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (r == null || r.isEmpty()) return;
        vText = r.get(0);
        screen = "vok";
    }

    String vLabel() {
        if ("pladd".equals(vKind)) return "nx".equals(vField) ? "＋ 내일 일정" : "＋ 일정 추가";
        if ("fin".equals(vKind)) return "💰 쓴 돈";
        if ("memo".equals(vKind)) return "📝 메모";
        return "🌙 " + rfName(vField);
    }

    static String rfName(String f) { return "grat".equals(f) ? "감사" : "learned".equals(f) ? "배운 것" : "실수"; }

    void addLocLine(String k, String sub, String t) {
        JSONObject lo = WearStore.loc(this);
        JSONObject o = WearStore.locSub(lo, k);
        try { o.put(sub, (o.optString(sub, "") + "\n" + t).trim()); } catch (Exception e) { /* 무시 */ }
        WearStore.saveLoc(this, lo);
    }

    void drawVok() {
        l.addView(WearUi.tv(this, vLabel(), 13, 0xFF9FB4EE, true));
        l.addView(WearUi.tv(this, vText, 15, 0xFFFFFFFF, true));
        LinearLayout r = WearUi.row(this);
        r.addView(WearUi.sbtn(this, "✓ 넣기", 0xFF2E7D32, () -> {
            String back = "home";
            if ("rf".equals(vKind)) { send("rf", "f", vField, "t", vText); addLocLine("rf", vField, vText); back = "rf"; }
            else if ("pladd".equals(vKind) && "nx".equals(vField)) { send("pladd", "t", vText, "nx", 1); addLocLine("pla2", "t", vText); back = "plan2"; }
            else { send(vKind, "t", vText); if ("pladd".equals(vKind)) { addLocLine("pla", "t", vText); back = "plan"; } else if ("fin".equals(vKind)) { addLocLine("fin", "t", vText); back = "fin"; } else if ("memo".equals(vKind)) back = "rf"; }
            WearTimer.vib(this, new long[]{0, 60});
            Toast.makeText(this, "휴대폰으로 보냈습니다", Toast.LENGTH_SHORT).show();
            go(back);
        }));
        r.addView(WearUi.sbtn(this, "🎤 다시", 0xFF37474F, () -> voice(vKind, vField, vLabel())));
        l.addView(r);
        l.addView(WearUi.btn(this, "취소", 0xFF2A3348, () -> go("rf".equals(vKind) || "memo".equals(vKind) ? "rf" : "fin".equals(vKind) ? "fin" : "nx".equals(vField) ? "plan2" : "pladd".equals(vKind) ? "plan" : "home")));
    }

    /* ===== 📅 오늘 일정 전체 ===== */
    void drawPlan(JSONObject c) {
        l.addView(WearUi.tv(this, "📅 오늘 일정", 15, 0xFFFFFFFF, true));
        JSONArray plan = stale ? null : c.optJSONArray("plan");
        JSONObject loc = WearStore.loc(this);
        int nowM = hm(new SimpleDateFormat("HH:mm", Locale.KOREA).format(new Date()));
        if (plan == null || plan.length() == 0) l.addView(WearUi.tv(this, stale ? "휴대폰 앱을 열면 오늘 일정이 들어옵니다." : "오늘 일정이 없습니다.", 11, 0xFFB0B8C8, false));
        else for (int i = 0; i < plan.length(); i++) {
            final JSONObject p = plan.optJSONObject(i);
            if (p == null) continue;
            final String a = p.optString("act", "계획");
            final String pid = "" + p.optInt("i", -1);
            final boolean done = st(loc, "pd", pid, p.optBoolean("done", false));
            int s = hm(p.optString("s")), e = hm(p.optString("e"));
            if (e >= 0 && e <= s) e += 1440;
            boolean cur = s >= 0 && s <= nowM && nowM < e;
            boolean past = e >= 0 && e <= nowM;
            int col = done ? 0xFF2E5E35 : cur ? 0xFFE07B00 : past ? 0xFF37474F : 0xFF2A3348;
            Button b = WearUi.one(WearUi.btn(this, (done ? "✓ " : cur ? "▶ " : "") + p.optString("s") + " " + a, col, () -> {
                if (done) return;
                setLoc("pd", pid, true); send("pdone", "i", p.optInt("i", -1), "s", p.optString("s"), "act", a); WearTimer.vib(this, new long[]{0, 60}); draw();
            }));
            l.addView(b);
            if (cur || (curV == null && !past)) curV = b;
        }
        JSONObject pla = loc.optJSONObject("pla");
        if (pla != null && pla.optString("t").length() > 0) for (String t : pla.optString("t").split("\n")) l.addView(WearUi.tv(this, "⏳ " + t, 11, 0xFF7F8AA0, false));
        l.addView(WearUi.btn(this, "＋ 일정 추가 🎤", 0xFF23397A, () -> voice("pladd", "", "예) 오후 3시 회의 1시간")));
        l.addView(WearUi.btn(this, "내일 일정 ›", 0xFF2A3348, () -> go("plan2")));
        l.addView(back());
    }

    void drawPlan2(JSONObject c) {
        l.addView(WearUi.tv(this, "📅 내일 일정", 15, 0xFFFFFFFF, true));
        JSONArray plan = stale ? null : c.optJSONArray("plan2");
        if (plan == null || plan.length() == 0) l.addView(WearUi.tv(this, "내일 일정이 없습니다.", 11, 0xFFB0B8C8, false));
        else for (int i = 0; i < plan.length(); i++) {
            JSONObject p = plan.optJSONObject(i);
            if (p == null) continue;
            TextView t = WearUi.tv(this, p.optString("s") + "  " + p.optString("act"), 13, 0xFFE8ECF4, false);
            t.setGravity(android.view.Gravity.START);
            l.addView(t);
        }
        JSONObject pla = WearStore.loc(this).optJSONObject("pla2");
        if (pla != null && pla.optString("t").length() > 0) for (String t : pla.optString("t").split("\n")) l.addView(WearUi.tv(this, "⏳ " + t, 11, 0xFF7F8AA0, false));
        l.addView(WearUi.btn(this, "＋ 내일 일정 🎤", 0xFF23397A, () -> voice("pladd", "nx", "예) 9시 회의 1시간")));
        l.addView(back());
    }

    /* ===== ✅ 오늘 챙길 것: 했는지만 체크 ===== */
    boolean cOn(JSONObject loc, String k, JSONObject it) { return st(loc, "chk", k + "|" + it.optString("id"), !stale && it.optInt("l", 0) >= 3); }

    void drawCrit(JSONObject c) {
        l.addView(WearUi.tv(this, "✅ 오늘 챙길 것", 15, 0xFFFFFFFF, true));
        JSONArray cr = c.optJSONArray("crit");
        JSONObject loc = WearStore.loc(this);
        if (cr == null || cr.length() == 0) l.addView(WearUi.tv(this, "휴대폰 앱을 열면 들어옵니다.", 11, 0xFFB0B8C8, false));
        /* 오늘의 중점 기둥이 먼저 */
        else for (int f = 1; f >= 0; f--) for (int i = 0; i < cr.length(); i++) {
            final JSONObject p = cr.optJSONObject(i);
            if (p == null || (!stale && p.optInt("f") == 1 ? 1 : 0) != f) continue;
            JSONArray r = p.optJSONArray("r");
            int n = 0, got = 0;
            if (r != null) for (int k = 0; k < r.length(); k++) { JSONObject it = r.optJSONObject(k); if (it == null || it.optInt("l") < 0 || it.optInt("rv") == 1) continue; n++; if (cOn(loc, p.optString("k"), it)) got++; }
            StringBuilder dots = new StringBuilder();
            for (int k = 0; k < Math.min(got, 6); k++) dots.append("✓");
            boolean all = n > 0 && got == n;
            l.addView(WearUi.one(WearUi.btn(this, (f == 1 ? "📌 " : p.optString("e") + " ") + p.optString("n") + (got > 0 ? "  " + dots : ""), all ? 0xFF2E7D32 : got > 0 ? 0xFF2E5E4A : 0xFF2A3348, () -> { crK = p.optString("k"); go("crk"); })));
        }
        l.addView(WearUi.btn(this, "🔁 습관 ›", 0xFF23397A, () -> go("hab")));
        l.addView(back());
    }

    void drawCrk(JSONObject c) {
        JSONArray cr = c.optJSONArray("crit");
        JSONObject p = null;
        if (cr != null) for (int i = 0; i < cr.length(); i++) { JSONObject x = cr.optJSONObject(i); if (x != null && crK.equals(x.optString("k"))) p = x; }
        if (p == null) { screen = "crit"; drawCrit(c); return; }
        final String k = crK;
        JSONObject loc = WearStore.loc(this);
        l.addView(WearUi.tv(this, p.optString("e") + " " + p.optString("n"), 15, 0xFFFFFFFF, true));
        JSONArray it = p.optJSONArray("r");
        if (it != null) for (int i = 0; i < it.length(); i++) {
            final JSONObject x = it.optJSONObject(i);
            if (x == null) continue;
            final boolean on = cOn(loc, k, x), rv = x.optInt("rv") == 1, off = !stale && x.optInt("l") < 0 && !on;
            String more = x.optString("x");
            int col = on ? (rv ? 0xFFC62828 : 0xFF2E7D32) : off ? 0xFF1B2230 : 0xFF2A3348;
            l.addView(WearUi.btn(this, (on ? (rv ? "⚠ " : "✓ ") : "○ ") + x.optString("n") + (off ? " · 없음" : more.length() > 0 && !on ? " · " + more : ""), col, () -> {
                setLoc("chk", k + "|" + x.optString("id"), !on);
                send("chk", "a", k, "id", x.optString("id"), "on", !on);
                WearTimer.vib(this, new long[]{0, 40}); draw();
            }));
        }
        l.addView(back());
    }

    /* ===== 🎯 이번 주 목표 ===== */
    void drawWg(JSONObject c) {
        l.addView(WearUi.tv(this, "🎯 이번 주 목표", 15, 0xFFFFFFFF, true));
        JSONArray wg = c.optJSONArray("wg");
        JSONObject loc = WearStore.loc(this);
        JSONObject lg = loc.optJSONObject("goal");
        if (wg == null || wg.length() == 0) l.addView(WearUi.tv(this, "이번 주 목표가 없습니다.", 11, 0xFFB0B8C8, false));
        else for (int i = 0; i < wg.length(); i++) {
            final JSONObject g = wg.optJSONObject(i);
            if (g == null) continue;
            final String id = g.optString("id"), a = g.optString("a");
            final int taps = lg == null ? 0 : lg.optInt(id, 0);
            final boolean done = g.optBoolean("done") || ("done".equals(a) && taps > 0);
            String lab = done ? "달성" : g.optString("lab") + (taps > 0 ? " +" + taps : "");
            String sym = done ? "✓ " : "tap".equals(a) ? "＋ " : "done".equals(a) ? "☐ " : "";
            l.addView(WearUi.tv(this, g.optString("t"), 12, done ? 0xFF7F8AA0 : 0xFFE8ECF4, false));
            l.addView(WearUi.one(WearUi.btn(this, sym + lab, done ? 0xFF2E5E35 : a.length() > 0 ? 0xFF5A4300 : 0xFF2A3348, () -> {
                if (done || a.length() == 0) { if (a.length() == 0) Toast.makeText(this, "휴대폰에서 확인하는 목표입니다", Toast.LENGTH_SHORT).show(); return; }
                setLoc("goal", id, taps + 1); send("goal", "gid", id); WearTimer.vib(this, new long[]{0, 60}); draw();
            })));
        }
        l.addView(back());
    }

    /* ===== 🌙 돌아보기 ===== */
    void drawRf(JSONObject c) {
        l.addView(WearUi.tv(this, "🌙 오늘 기록", 15, 0xFFFFFFFF, true));
        JSONObject rf = stale ? null : c.optJSONObject("rf");
        JSONObject lr = WearStore.loc(this).optJSONObject("rf");
        String[][] F = {{"grat", "🙏 감사"}, {"learned", "💡 배운 것"}, {"better", "🔧 실수"}};
        for (String[] f : F) {
            final String key = f[0];
            l.addView(WearUi.head(this, f[1]));
            ArrayList<String> seen = new ArrayList<>();
            JSONArray a = rf == null ? null : rf.optJSONArray(key);
            if (a != null) for (int i = 0; i < a.length(); i++) { String t = a.optString(i); if (t.length() > 0) { seen.add(t); l.addView(WearUi.tv(this, "· " + t, 11, 0xFFB0B8C8, false)); } }
            if (lr != null && lr.optString(key).length() > 0) for (String t : lr.optString(key).split("\n")) if (!seen.contains(t)) l.addView(WearUi.tv(this, "· " + t, 11, 0xFF7F8AA0, false));
            l.addView(WearUi.btn(this, "🎤 " + rfName(key) + " 말하기", 0xFF3B2A5A, () -> voice("rf", key, rfName(key))));
        }
        /* 💗 기분 */
        l.addView(WearUi.head(this, "💗 기분"));
        JSONObject cm = stale ? null : c.optJSONObject("mood"), lm = WearStore.loc(this).optJSONObject("mood");
        int lv = lm != null && lm.has("lv") ? lm.optInt("lv") : cm == null ? 0 : cm.optInt("lv");
        String[] em = {"😞", "😕", "😐", "🙂", "😄"};
        LinearLayout r = WearUi.row(this);
        for (int k = 0; k < 5; k++) {
            final int v = k + 1;
            r.addView(WearUi.sbtn(this, em[k], lv == v ? 0xFF6A3FB5 : 0xFF2A3348, () -> { setLoc("mood", "lv", v); send("mood", "lv", v); WearTimer.vib(this, new long[]{0, 40}); draw(); }));
        }
        l.addView(r);
        two("감정 ›", 0xFF3B2A5A, () -> go("mood"), "📝 메모 🎤", 0xFF37474F, () -> voice("memo", "", "메모할 내용"));
        l.addView(back());
    }

    /* ===== 🎧 집중 소리 고르기 ===== */
    void drawSnd() {
        l.addView(WearUi.tv(this, "🎧 집중 소리", 15, 0xFFFFFFFF, true));
        l.addView(WearUi.tv(this, WearSound.status(this), 10, 0xFF7F8AA0, false));
        int cur = WearSound.cur(this);
        for (int i = 0; i < WearSound.N.length; i++) {
            final int m = i;
            l.addView(WearUi.btn(this, (cur == m ? "✓ " : "") + WearSound.N[m], cur == m ? 0xFF0E5A6B : 0xFF2A3348, () -> { WearSound.pick(this, m); draw(); }));
        }
        LinearLayout r = WearUi.row(this);
        r.addView(WearUi.sbtn(this, "🔉", 0xFF37474F, () -> { WearSound.vol(this, false); draw(); }));
        r.addView(WearUi.sbtn(this, WearSound.preview ? "■" : "▶", 0xFF2E7D32, () -> { WearSound.togglePreview(this); draw(); sv.postDelayed(() -> { if ("snd".equals(screen)) draw(); }, 800); }));
        r.addView(WearUi.sbtn(this, "🔊", 0xFF37474F, () -> { WearSound.vol(this, true); draw(); }));
        l.addView(r);
        l.addView(WearUi.tv(this, "엠씨 소리는 이어폰으로 들으면 좌우 박자까지 함께 들립니다.", 10, 0xFF7F8AA0, false));
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> { WearSound.preview = false; if (!WearSound.focusRunning()) WearSound.stop(); go(up()); }));
    }

    /* ===== 💪 웨이트 ===== */
    static String kg(double w) { return (w == Math.floor(w) ? String.valueOf((long) w) : String.valueOf(w)); }

    JSONObject wkConf(JSONObject c) { JSONObject o = c.optJSONObject("wk"); return o == null ? new JSONObject() : o; }

    void drawWk(JSONObject c) {
        l.addView(WearUi.tv(this, "💪 운동", 15, 0xFFFFFFFF, true));
        JSONObject wk = wkConf(c);
        JSONArray ct = stale || c.optJSONObject("cd") == null ? null : c.optJSONObject("cd").optJSONArray("td");
        if (ct != null) for (int i = 0; i < ct.length(); i++) {
            JSONArray x = ct.optJSONArray(i);
            if (x != null) l.addView(WearUi.tv(this, "✓ " + x.optString(0) + "  " + cdText(x.optDouble(1, 0), x.optInt(2)), 11, 0xFFB0B8C8, false));
        }
        JSONObject lc = WearStore.loc(this).optJSONObject("cd");
        if (lc != null && lc.optString("t").length() > 0) for (String t : lc.optString("t").split("\n")) l.addView(WearUi.tv(this, "⏳ " + t, 11, 0xFF7F8AA0, false));
        JSONArray td = stale ? null : wk.optJSONArray("today");
        if (td != null) for (int i = 0; i < td.length(); i++) {
            JSONArray x = td.optJSONArray(i);
            if (x != null) l.addView(WearUi.tv(this, "✓ " + x.optString(0) + "  " + x.optString(1), 11, 0xFFB0B8C8, false));
        }
        JSONObject lw = WearStore.loc(this).optJSONObject("wk");
        long confAt = WearStore.p(this).getLong("confAt", 0L);
        if (lw != null) {
            JSONArray ks = lw.names();
            if (ks != null) for (int i = 0; i < ks.length(); i++) {
                JSONObject e = lw.optJSONObject(ks.optString(i));
                if (e != null && e.optLong("at") > confAt && e.optString("s").length() > 0) l.addView(WearUi.tv(this, "⏳ " + e.optString("n") + "  " + e.optString("s"), 11, 0xFF7F8AA0, false));
            }
        }
        l.addView(WearUi.btn(this, "🏃 유산소 ›", 0xFF0E5A6B, () -> go("cd")));
        l.addView(WearUi.head(this, "🏋️ 웨이트"));
        JSONArray parts = wk.optJSONArray("parts");
        if (parts == null || parts.length() == 0) { l.addView(WearUi.tv(this, "휴대폰 앱을 열면 운동 목록이 들어옵니다.", 11, 0xFFB0B8C8, false)); }
        else {
            LinearLayout r = null;
            for (int i = 0; i < parts.length(); i++) {
                JSONArray p = parts.optJSONArray(i);
                if (p == null) continue;
                final String name = p.optString(0);
                if (r == null) r = WearUi.row(this);
                r.addView(WearUi.sbtn(this, name, 0xFF6B3A1E, () -> { wkPart = name; go("wkn"); }));
                if (r.getChildCount() == 2) { l.addView(r); r = null; }
            }
            if (r != null) l.addView(r);
        }
        l.addView(back());
    }

    void drawWkn(JSONObject c) {
        JSONObject wk = wkConf(c);
        l.addView(WearUi.tv(this, "💪 " + wkPart, 15, 0xFFFFFFFF, true));
        JSONArray parts = wk.optJSONArray("parts");
        JSONObject last = wk.optJSONObject("last");
        if (parts != null) for (int i = 0; i < parts.length(); i++) {
            JSONArray p = parts.optJSONArray(i);
            if (p == null || !wkPart.equals(p.optString(0))) continue;
            JSONArray ns = p.optJSONArray(1);
            if (ns != null) for (int k = 0; k < ns.length(); k++) {
                final String n = ns.optString(k);
                JSONArray la = last == null ? null : last.optJSONArray(n);
                String hint = la == null ? "" : "  " + kg(la.optDouble(0)) + "×" + la.optInt(1);
                l.addView(WearUi.one(WearUi.btn(this, n + hint, la == null ? 0xFF2A3348 : 0xFF6B3A1E, () -> {
                    wkName = n;
                    JSONArray lb = last == null ? null : last.optJSONArray(n);
                    if (lb != null) { wkW = lb.optDouble(0, 20); wkR = lb.optInt(1, 10); } else { wkW = 20; wkR = 10; }
                    wkEid = "e" + System.currentTimeMillis();
                    restEnd = 0;
                    go("wke");
                })));
            }
        }
        l.addView(WearUi.btn(this, "‹ 부위", 0xFF37474F, () -> go("wk")));
    }

    void drawWke(JSONObject c) {
        restTv = null;
        JSONObject wk = wkConf(c);
        l.addView(WearUi.tv(this, wkName, 15, 0xFFFFFFFF, true));
        JSONObject last = wk.optJSONObject("last");
        JSONArray la = last == null ? null : last.optJSONArray(wkName);
        if (la != null) l.addView(WearUi.tv(this, "지난번 " + kg(la.optDouble(0)) + "kg×" + la.optInt(1) + " · " + la.optInt(2) + "세트 (" + la.optString(3).substring(Math.max(0, la.optString(3).length() - 5)) + ")", 11, 0xFFB0B8C8, false));
        JSONObject e = WearStore.locSub(WearStore.loc(this), "wk").optJSONObject(wkEid);
        final int done = e == null ? 0 : e.optInt("c", 0);
        if (done > 0) l.addView(WearUi.tv(this, "✓ " + e.optString("s"), 12, 0xFF8BC34A, false));
        LinearLayout r1 = WearUi.row(this);
        r1.addView(WearUi.sbtn(this, "－", 0xFF37474F, () -> { wkW = Math.max(0, wkW - 2.5); draw(); }));
        r1.addView(WearUi.sbtn(this, kg(wkW) + "kg", 0xFF6B3A1E, () -> {}));
        r1.addView(WearUi.sbtn(this, "＋", 0xFF37474F, () -> { wkW += 2.5; draw(); }));
        l.addView(r1);
        LinearLayout r0 = WearUi.row(this);
        r0.addView(WearUi.sbtn(this, "−10", 0xFF2A3348, () -> { wkW = Math.max(0, wkW - 10); draw(); }));
        r0.addView(WearUi.sbtn(this, "+10", 0xFF2A3348, () -> { wkW += 10; draw(); }));
        l.addView(r0);
        LinearLayout r2 = WearUi.row(this);
        r2.addView(WearUi.sbtn(this, "－", 0xFF37474F, () -> { wkR = Math.max(1, wkR - 1); draw(); }));
        r2.addView(WearUi.sbtn(this, wkR + "회", 0xFF6B3A1E, () -> {}));
        r2.addView(WearUi.sbtn(this, "＋", 0xFF37474F, () -> { wkR++; draw(); }));
        l.addView(r2);
        if (restEnd > System.currentTimeMillis()) {
            restTv = WearUi.tv(this, "⏱ 쉬는 시간", 14, 0xFFFFD166, true);
            l.addView(restTv);
            l.addView(WearUi.btn(this, "쉬는 시간 건너뛰기", 0xFF37474F, () -> { restEnd = 0; draw(); }));
            hd.removeCallbacks(tick); hd.post(tick);
        }
        l.addView(WearUi.btn(this, "✓ " + (done + 1) + "세트 기록", 0xFF2E7D32, () -> {
            send("wkset", "eid", wkEid, "part", wkPart, "name", wkName, "w", wkW, "r", wkR);
            JSONObject lo = WearStore.loc(this);
            JSONObject x = WearStore.locSub(WearStore.locSub(lo, "wk"), wkEid);
            try {
                x.put("n", wkName); x.put("at", System.currentTimeMillis()); x.put("c", x.optInt("c", 0) + 1);
                x.put("s", (x.optString("s", "").length() > 0 ? x.optString("s") + " · " : "") + kg(wkW) + "×" + wkR);
            } catch (Exception ex) { /* 무시 */ }
            WearStore.saveLoc(this, lo);
            double v = wkW * (1 + wkR / 30.0);
            Double b = wkBest.get(wkName);
            if (b == null) { JSONObject best = wk.optJSONObject("best"); JSONArray bb = best == null ? null : best.optJSONArray(wkName); b = bb == null ? 0 : bb.optDouble(0) * (1 + bb.optInt(1) / 30.0); }
            if (b > 0 && v > b + 0.01) Toast.makeText(this, "🏆 신기록!", Toast.LENGTH_SHORT).show();
            if (v > b) wkBest.put(wkName, v);
            int rest = WearStore.p(this).getInt("rest", 90);
            restEnd = System.currentTimeMillis() + rest * 1000L;
            WearTimer.vib(this, new long[]{0, 60});
            draw();
        }));
        final int rest = WearStore.p(this).getInt("rest", 90);
        LinearLayout r3 = WearUi.row(this);
        r3.addView(WearUi.sbtn(this, "쉬기 " + rest + "초", 0xFF2A3348, () -> {
            int[] R = {60, 90, 120, 180};
            int n = 90;
            for (int i = 0; i < R.length; i++) if (R[i] == rest) n = R[(i + 1) % R.length];
            WearStore.p(this).edit().putInt("rest", n).apply();
            draw();
        }));
        if (done > 0) r3.addView(WearUi.sbtn(this, "↩ 취소", 0xFF37474F, () -> {
            send("wkdel", "eid", wkEid);
            JSONObject lo = WearStore.loc(this);
            JSONObject x = WearStore.locSub(WearStore.locSub(lo, "wk"), wkEid);
            try {
                String ss = x.optString("s", "");
                int k = ss.lastIndexOf(" · ");
                x.put("s", k < 0 ? "" : ss.substring(0, k));
                x.put("c", Math.max(0, x.optInt("c", 0) - 1));
            } catch (Exception ex) { /* 무시 */ }
            WearStore.saveLoc(this, lo);
            restEnd = 0;
            draw();
        }));
        l.addView(r3);
        l.addView(WearUi.btn(this, "다른 종목 ›", 0xFF2A3348, () -> { restEnd = 0; go("wkn"); }));
        l.addView(WearUi.btn(this, "‹ 운동 끝", 0xFF37474F, () -> { restEnd = 0; go("wk"); }));
    }
}
