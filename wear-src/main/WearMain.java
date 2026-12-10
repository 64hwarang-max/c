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
    String wkPart = "", wkName = "", wkEid = "";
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
        if ("wke".equals(screen)) { restEnd = 0; go("wkn"); } else if ("wkn".equals(screen)) go("wk"); else if (!"home".equals(screen)) { go("home"); } else super.onBackPressed();
    }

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

    void drawHome(JSONObject c) {
        String today = WearStore.today();
        boolean fresh = today.equals(c.optString("date"));
        JSONObject loc = WearStore.loc(this);
        l.addView(WearUi.tv(this, c.optString("app", "성장일지") + (fresh && c.has("score") && !c.isNull("score") ? " · ☀️ " + c.optInt("score") : ""), 15, 0xFFFFFFFF, true));
        if (WearTimer.type != null) {
            l.addView(WearUi.btn(this, "▶ 진행 중 · " + WearTimer.curName(), 0xFFE07B00, () -> startActivity(new Intent(this, WearRun.class))));
        }
        if (!fresh) l.addView(WearUi.tv(this, "휴대폰 앱을 열면 오늘 자료가 들어옵니다." + (c.optString("date").length() > 0 ? " (받은 자료 " + c.optString("date").substring(5) + ")" : ""), 11, 0xFFB0B8C8, false));
        if (!fresh) l.addView(WearUi.btn(this, "🔄 오늘 자료 다시 받기", 0xFF37474F, () -> {
            send("req");
            Toast.makeText(this, "휴대폰에 요청했습니다", Toast.LENGTH_SHORT).show();
            WearStore.pull(this, () -> runOnUiThread(this::draw));
        }));
        if (c.optJSONArray("crit") != null) {
            int sc = c.isNull("score") ? 0 : c.optInt("score", 0);
            if (!fresh) sc = 0;
            l.addView(WearUi.btn(this, "✅ 오늘 챙길 것 · " + (!fresh || c.isNull("score") || !c.has("score") ? "–" : sc + "점"), WearUi.scCol(sc), () -> go("crit")));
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
                if (s <= nowM && nowM < e && cur == null) cur = p;
                if (s > nowM && nxt == null) nxt = p;
            }
            if (cur != null) {
                final JSONObject cp = cur;
                final String a = cur.optString("act", "계획");
                final int left = Math.max(5, hm(cur.optString("e")) - nowM);
                final String pid = "" + cur.optInt("i", -1);
                boolean done = st(loc, "pd", pid, cur.optBoolean("done", false));
                l.addView(WearUi.tv(this, "지금 · " + cur.optString("s") + "~" + cur.optString("e"), 11, 0xFFB0B8C8, false));
                LinearLayout r = WearUi.row(this);
                r.addView(WearUi.sbtn(this, "🎯 " + a, 0xFFC62828, () -> WearTimer.startFocus(this, a, left)));
                r.addView(WearUi.sbtn(this, done ? "✓ 했음" : "☐ 했음", done ? 0xFF37474F : 0xFF2E7D32, () -> {
                    if (st(WearStore.loc(this), "pd", pid, cp.optBoolean("done", false))) return;
                    setLoc("pd", pid, true); send("pdone", "i", cp.optInt("i", -1), "s", cp.optString("s"), "act", a); WearTimer.vib(this, new long[]{0, 60}); draw();
                }));
                l.addView(r);
            } else if (nxt != null) {
                l.addView(WearUi.tv(this, "다음 " + nxt.optString("s") + " · " + nxt.optString("act"), 11, 0xFFB0B8C8, false));
            }
        }
        {
            LinearLayout r = WearUi.row(this);
            r.addView(WearUi.sbtn(this, "📅 일정 전체", 0xFF23397A, () -> go("plan")));
            r.addView(WearUi.sbtn(this, "＋ 일정 🎤", 0xFF2A3348, () -> voice("pladd", "", "예) 오후 3시 회의 1시간")));
            l.addView(r);
        }
        /* ✅ 습관 */
        JSONArray hb = c.optJSONArray("habits");
        if (fresh && hb != null && hb.length() > 0) {
            int dn = 0;
            for (int i = 0; i < hb.length(); i++) { JSONObject h = hb.optJSONObject(i); if (h != null && st(loc, "hab", h.optString("id"), h.optBoolean("done"))) dn++; }
            l.addView(WearUi.head(this, "✅ 습관 " + dn + "/" + hb.length()));
            for (int i = 0; i < hb.length(); i++) {
                final JSONObject h = hb.optJSONObject(i);
                if (h == null) continue;
                final String id = h.optString("id");
                final boolean on = st(loc, "hab", id, h.optBoolean("done"));
                l.addView(WearUi.btn(this, (on ? "☑ " : "☐ ") + h.optString("n"), on ? 0xFF2E7D32 : 0xFF2A3348, () -> {
                    setLoc("hab", id, !on); send("hab", "hid", id, "done", !on); WearTimer.vib(this, new long[]{0, 40}); draw();
                }));
            }
        }
        /* ⭐ 오늘 할 일 */
        JSONArray pri = c.optJSONArray("pri"), tk = c.optJSONArray("tasks");
        if (fresh && ((pri != null && pri.length() > 0) || (tk != null && tk.length() > 0))) {
            l.addView(WearUi.head(this, "⭐ 오늘 할 일"));
            if (pri != null) for (int i = 0; i < pri.length(); i++) {
                final JSONObject p = pri.optJSONObject(i);
                if (p == null) continue;
                final String id = "" + p.optInt("i");
                final boolean on = st(loc, "pri", id, p.optBoolean("done"));
                l.addView(WearUi.btn(this, (on ? "☑ " : (p.optInt("i") + 1) + ". ") + p.optString("t"), on ? 0xFF2E7D32 : 0xFF5A4300, () -> {
                    setLoc("pri", id, !on); send("pri", "i", p.optInt("i"), "done", !on); WearTimer.vib(this, new long[]{0, 40}); draw();
                }));
            }
            if (tk != null) for (int i = 0; i < tk.length(); i++) {
                final JSONObject t = tk.optJSONObject(i);
                if (t == null) continue;
                final String id = t.optString("id");
                final boolean on = st(loc, "task", id, false);
                l.addView(WearUi.btn(this, (on ? "☑ " : "☐ ") + t.optString("t"), on ? 0xFF2E7D32 : 0xFF2A3348, () -> {
                    setLoc("task", id, !on); send("task", "id", id, "done", !on); WearTimer.vib(this, new long[]{0, 40}); draw();
                }));
            }
        }
        /* ✍️ 바로 적기 */
        {
            l.addView(WearUi.head(this, "✍️ 바로 적기"));
            LinearLayout r1 = WearUi.row(this);
            r1.addView(WearUi.sbtn(this, "🌙 돌아보기", 0xFF3B2A5A, () -> go("rf")));
            r1.addView(WearUi.sbtn(this, "🎯 주간 목표", 0xFF5A4300, () -> go("wg")));
            l.addView(r1);
            LinearLayout r2 = WearUi.row(this);
            r2.addView(WearUi.sbtn(this, "💰 쓴 돈 🎤", 0xFF0E5A6B, () -> voice("fin", "", "예) 점심 9000원")));
            r2.addView(WearUi.sbtn(this, "📝 메모 🎤", 0xFF37474F, () -> voice("memo", "", "메모할 내용")));
            l.addView(r2);
            l.addView(WearUi.btn(this, "💪 웨이트 기록", 0xFF6B3A1E, () -> go("wk")));
        }
        /* 💗 기분 */
        if (fresh) {
            l.addView(WearUi.head(this, "💗 지금 기분"));
            int lv = loc.optJSONObject("mood") != null ? loc.optJSONObject("mood").optInt("lv", c.optJSONObject("mood") == null ? 0 : c.optJSONObject("mood").optInt("lv")) : (c.optJSONObject("mood") == null ? 0 : c.optJSONObject("mood").optInt("lv"));
            String[] em = {"😞", "😕", "😐", "🙂", "😄"};
            LinearLayout r = WearUi.row(this);
            for (int k = 0; k < 5; k++) {
                final int v = k + 1;
                r.addView(WearUi.sbtn(this, em[k], lv == v ? 0xFF6A3FB5 : 0xFF2A3348, () -> {
                    setLoc("mood", "lv", v); send("mood", "lv", v); WearTimer.vib(this, new long[]{0, 40}); draw();
                }));
            }
            l.addView(r);
            l.addView(WearUi.btn(this, "감정 고르기 ›", 0xFF3B2A5A, () -> go("mood")));
        }
        /* ⏱️ 짜투리 */
        if (fresh && c.optJSONObject("gap") != null) {
            l.addView(WearUi.head(this, "⏱️ 짜투리 시간"));
            LinearLayout r = WearUi.row(this);
            int[] ms = {5, 10, 15, 30};
            for (int m : ms) { final int mm = m; r.addView(WearUi.sbtn(this, m + "분", 0xFF0E5A6B, () -> { gapM = mm; go("gap"); })); }
            l.addView(r);
        }
        /* 📖 성경 앱 */
        try {
            final Intent bi = getPackageManager().getLaunchIntentForPackage(getPackageName() + ".bible");
            if (bi != null) l.addView(WearUi.btn(this, "📖 성경 앱 열기", 0xFF4A2A7A, () -> startActivity(bi)));
        } catch (Exception e) { /* 무시 */ }
        /* 🔁 루틴 · 🎯 몰입 */
        l.addView(WearUi.head(this, "🔁 루틴"));
        JSONArray rs = c.optJSONArray("routines");
        if (rs == null || rs.length() == 0) {
            l.addView(WearUi.tv(this, "휴대폰 앱을 한 번 열면 루틴이 들어옵니다.", 11, 0xFFB0B8C8, false));
        } else {
            for (int i = 0; i < rs.length(); i++) {
                final JSONObject r = rs.optJSONObject(i);
                if (r == null) continue;
                JSONArray it = r.optJSONArray("items");
                int n = it == null ? 0 : it.length(), tot = 0;
                for (int k = 0; k < n; k++) tot += it.optJSONObject(k) == null ? 0 : it.optJSONObject(k).optInt("m", 0);
                l.addView(WearUi.btn(this, r.optString("name") + " · " + n + "개 " + tot + "분", 0xFF23397A, () -> WearTimer.startRoutine(this, r)));
            }
        }
        l.addView(WearUi.head(this, "🎯 몰입"));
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
        long at = WearStore.p(this).getLong("confAt", 0L);
        int sent = WearStore.p(this).getInt("sent", 0);
        long seen = WearStore.p(this).getLong("confSeen", 0L);
        String perr = WearStore.p(this).getString("pullErr", "");
        SimpleDateFormat hf = new SimpleDateFormat("M/d HH:mm", Locale.KOREA);
        l.addView(WearUi.tv(this, (at > 0 ? "휴대폰 자료 " + c.optString("date") + " · 바뀜 " + hf.format(new Date(at)) + (seen > 0 ? " · 확인 " + hf.format(new Date(seen)) : "") + " · " + (WearStore.p(this).getInt("confLen", 0) / 1024) + "KB" : "아직 휴대폰과 연결 전") + " · 보낸 기록 " + sent + "건" + (perr.length() > 0 ? "\n⚠️ " + perr : ""), 10, 0xFF7F8AA0, false));
        l.addView(WearUi.tv(this, "휴대폰 없이 해도 기록은 연결되면 넘어갑니다.", 10, 0xFF7F8AA0, false));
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
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> go("home")));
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
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> go("home")));
    }

    void drawMem(JSONObject c) {
        JSONObject m = c.optJSONObject("mem");
        l.addView(WearUi.tv(this, "🧠 오늘의 암송", 13, 0xFF9FB4EE, true));
        if (m != null) {
            l.addView(WearUi.tv(this, m.optString("r"), 15, 0xFFFFD166, true));
            l.addView(WearUi.body(this, m.optString("x"), WearStore.p(this).getInt("fsz", 15)));
            if (m.optString("t").length() > 0) l.addView(WearUi.tv(this, m.optString("t"), 11, 0xFFB0B8C8, false));
        }
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> go("home")));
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
        if ("pladd".equals(vKind)) return "＋ 일정 추가";
        if ("fin".equals(vKind)) return "💰 쓴 돈";
        if ("memo".equals(vKind)) return "📝 메모";
        return "🌙 " + rfName(vField);
    }

    static String rfName(String f) { return "grat".equals(f) ? "감사" : "great".equals(f) ? "잘한 것" : "고칠 점"; }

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
            else { send(vKind, "t", vText); if ("pladd".equals(vKind)) { addLocLine("pla", "t", vText); back = "plan"; } }
            WearTimer.vib(this, new long[]{0, 60});
            Toast.makeText(this, "휴대폰으로 보냈습니다", Toast.LENGTH_SHORT).show();
            go(back);
        }));
        r.addView(WearUi.sbtn(this, "🎤 다시", 0xFF37474F, () -> voice(vKind, vField, vLabel())));
        l.addView(r);
        l.addView(WearUi.btn(this, "취소", 0xFF2A3348, () -> go("home")));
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
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> go("home")));
    }

    /* ===== ✅ 오늘 챙길 것 ===== */
    int pScore(JSONObject loc, JSONObject p) {
        JSONObject d = loc.optJSONObject("dsc");
        return d != null && d.has(p.optString("k")) ? d.optInt(p.optString("k")) : stale ? 0 : p.optInt("sc", 0);
    }

    int iLv(JSONObject loc, String k, JSONObject it) {
        JSONObject o = loc.optJSONObject("crit");
        String key = k + "|" + it.optString("id");
        return o != null && o.has(key) ? o.optInt(key) : stale ? 0 : it.optInt("l", 0);
    }

    void drawCrit(JSONObject c) {
        int sc = stale || c.isNull("score") ? 0 : c.optInt("score", 0);
        l.addView(WearUi.tv(this, "✅ 오늘 챙길 것", 15, 0xFFFFFFFF, true));
        l.addView(WearUi.btn(this, "오늘 점수 " + (!stale && c.has("score") && !c.isNull("score") ? sc + "점" : "–"), WearUi.scCol(sc), () -> {}));
        JSONArray cr = c.optJSONArray("crit");
        JSONObject loc = WearStore.loc(this);
        if (cr != null) for (int i = 0; i < cr.length(); i++) {
            final JSONObject p = cr.optJSONObject(i);
            if (p == null) continue;
            JSONArray r = p.optJSONArray("r");
            int n = 0, got = 0;
            if (r != null) for (int k = 0; k < r.length(); k++) { JSONObject it = r.optJSONObject(k); if (it == null) continue; int lv = iLv(loc, p.optString("k"), it); if (lv >= 0) { n++; got += lv; } }
            int ps = pScore(loc, p);
            l.addView(WearUi.one(WearUi.btn(this, p.optString("n") + " · " + ps + (n > 0 ? "  (" + got + "/" + (n * 3) + ")" : ""), WearUi.scCol(ps * 10), () -> { crK = p.optString("k"); go("crk"); })));
        }
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> go("home")));
    }

    void drawCrk(JSONObject c) {
        JSONArray cr = c.optJSONArray("crit");
        JSONObject p = null;
        if (cr != null) for (int i = 0; i < cr.length(); i++) { JSONObject x = cr.optJSONObject(i); if (x != null && crK.equals(x.optString("k"))) p = x; }
        if (p == null) { go("crit"); return; }
        final String k = crK;
        JSONObject loc = WearStore.loc(this);
        final int ps = pScore(loc, p);
        l.addView(WearUi.tv(this, p.optString("n"), 15, 0xFFFFFFFF, true));
        LinearLayout r = WearUi.row(this);
        r.addView(WearUi.sbtn(this, "－", 0xFF37474F, () -> { int v = Math.max(0, ps - 1); setLoc("dsc", k, v); send("dsc", "a", k, "v", v); draw(); }));
        r.addView(WearUi.sbtn(this, ps + "/10", WearUi.scCol(ps * 10), () -> {}));
        r.addView(WearUi.sbtn(this, "＋", 0xFF37474F, () -> { int v = Math.min(10, ps + 1); setLoc("dsc", k, v); send("dsc", "a", k, "v", v); draw(); }));
        l.addView(r);
        JSONArray it = p.optJSONArray("r");
        if (it == null || it.length() == 0) l.addView(WearUi.tv(this, "세부 항목이 없습니다. 휴대폰에서 정하십시오.", 11, 0xFFB0B8C8, false));
        else for (int i = 0; i < it.length(); i++) {
            final JSONObject x = it.optJSONObject(i);
            if (x == null) continue;
            final int lv = iLv(loc, k, x);
            String tag = lv < 0 ? "없음" : "" + lv;
            int col = lv < 0 ? 0xFF263238 : lv >= 3 ? 0xFF2E7D32 : lv > 0 ? 0xFF8D6E00 : 0xFF2A3348;
            l.addView(WearUi.one(WearUi.btn(this, tag + " · " + x.optString("n"), col, () -> {
                int nv = lv < 0 ? 0 : lv >= 3 ? -1 : lv + 1;
                JSONObject lo = WearStore.loc(this);
                try { WearStore.locSub(lo, "crit").put(k + "|" + x.optString("id"), nv); WearStore.locSub(lo, "dsc").remove(k); } catch (Exception e) { /* 무시 */ }
                WearStore.saveLoc(this, lo);
                send("crit", "a", k, "id", x.optString("id"), "v", nv < 0 ? -1.0 : nv / 3.0);
                WearTimer.vib(this, new long[]{0, 30}); draw();
            })));
        }
        l.addView(WearUi.tv(this, "누를 때마다 0 → 1 → 2 → 3 → 없음", 10, 0xFF7F8AA0, false));
        l.addView(WearUi.btn(this, "‹ 챙길 것", 0xFF37474F, () -> go("crit")));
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
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> go("home")));
    }

    /* ===== 🌙 돌아보기 ===== */
    void drawRf(JSONObject c) {
        l.addView(WearUi.tv(this, "🌙 돌아보기", 15, 0xFFFFFFFF, true));
        JSONObject rf = stale ? null : c.optJSONObject("rf");
        JSONObject lr = WearStore.loc(this).optJSONObject("rf");
        String[][] F = {{"grat", "🙏 감사"}, {"great", "👍 잘한 것"}, {"better", "🔧 고칠 점"}};
        for (String[] f : F) {
            final String key = f[0];
            l.addView(WearUi.head(this, f[1]));
            ArrayList<String> seen = new ArrayList<>();
            JSONArray a = rf == null ? null : rf.optJSONArray(key);
            if (a != null) for (int i = 0; i < a.length(); i++) { String t = a.optString(i); if (t.length() > 0) { seen.add(t); l.addView(WearUi.tv(this, "· " + t, 11, 0xFFB0B8C8, false)); } }
            if (lr != null && lr.optString(key).length() > 0) for (String t : lr.optString(key).split("\n")) if (!seen.contains(t)) l.addView(WearUi.tv(this, "· " + t, 11, 0xFF7F8AA0, false));
            l.addView(WearUi.btn(this, "🎤 " + rfName(key) + " 말하기", 0xFF3B2A5A, () -> voice("rf", key, rfName(key))));
        }
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> go("home")));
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
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> { WearSound.preview = false; if (!WearSound.focusRunning()) WearSound.stop(); go("home"); }));
    }

    /* ===== 💪 웨이트 ===== */
    static String kg(double w) { return (w == Math.floor(w) ? String.valueOf((long) w) : String.valueOf(w)); }

    JSONObject wkConf(JSONObject c) { JSONObject o = c.optJSONObject("wk"); return o == null ? new JSONObject() : o; }

    void drawWk(JSONObject c) {
        l.addView(WearUi.tv(this, "💪 웨이트", 15, 0xFFFFFFFF, true));
        JSONObject wk = wkConf(c);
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
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> go("home")));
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
