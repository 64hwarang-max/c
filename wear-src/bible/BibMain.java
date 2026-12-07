package __PKG__;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* 성경 워치 앱 첫 화면: 어성경 · 이어 읽기 · 책·장 · 암송 */
public class BibMain extends Activity {
    static BibMain live;
    LinearLayout l;
    ScrollView sv;
    String screen = "home";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF101522);
        l = WearUi.column(this);
        sv.addView(l);
        setContentView(sv);
    }

    @Override
    protected void onResume() { super.onResume(); live = this; draw(); WearStore.flush(this); }

    @Override
    protected void onPause() { super.onPause(); live = null; }

    @Override
    public void onBackPressed() { if (!"home".equals(screen)) { screen = "home"; draw(); } else super.onBackPressed(); }

    void draw() {
        l.removeAllViews();
        JSONObject c = WearStore.conf(this);
        if ("mem".equals(screen)) { drawMem(c); return; }
        boolean fresh = WearStore.today().equals(c.optString("date"));
        JSONObject loc = WearStore.loc(this);
        l.addView(WearUi.tv(this, "📖 성경", 15, 0xFFFFFFFF, true));
        JSONObject eo = c.optJSONObject("eo");
        JSONArray days = eo == null ? null : eo.optJSONArray("days");
        if (days != null) for (int k = 0; k < days.length(); k++) {
            final JSONObject d = days.optJSONObject(k);
            if (d == null) continue;
            final String key = (long) d.optDouble("s") + "-" + (long) d.optDouble("e");
            boolean done = d.optBoolean("done") || WearStore.locSub(loc, "eo").optBoolean(key, false);
            if (done && k > 0) continue;
            l.addView(WearUi.btn(this, (done ? "✓ " : "📚 ") + "어성경 Day " + d.optInt("day") + " · " + d.optString("ref"), done ? 0xFF37474F : 0xFF4A2A7A, () -> {
                Intent i = new Intent(this, WearRead.class);
                i.putExtra("mode", "eo"); i.putExtra("day", d.optInt("day")); i.putExtra("ref", d.optString("ref"));
                i.putExtra("s", d.optDouble("s")); i.putExtra("e", d.optDouble("e")); i.putExtra("done", d.optBoolean("done")); i.putExtra("tx", d.optString("tx", ""));
                JSONArray p = d.optJSONArray("p");
                i.putExtra("p", p == null ? "[]" : p.toString());
                startActivity(i);
            }));
            if (!done) break;
        }
        if (days == null) l.addView(WearUi.tv(this, "성장일지 워치 앱이 있으면 오늘 어성경이 들어옵니다.", 11, 0xFFB0B8C8, false));
        String last = WearStore.p(this).getString("bbLast", c.optString("bbLast", "0:1"));
        int lb = 0, lc = 1;
        try { String[] q = last.split(":"); lb = Integer.parseInt(q[0]); lc = Integer.parseInt(q[1]); } catch (Exception e) { /* 무시 */ }
        final int fb = lb, fc = lc;
        WearBib.init(this);
        l.addView(WearUi.btn(this, "📖 이어 읽기 · " + WearBib.name(fb) + " " + fc + (fb == 18 ? "편" : "장"), 0xFF23397A, () -> {
            Intent i = new Intent(this, WearRead.class); i.putExtra("mode", "bb"); i.putExtra("b", fb); i.putExtra("c", fc); startActivity(i);
        }));
        l.addView(WearUi.btn(this, "📚 책·장 고르기", 0xFF2A3348, () -> startActivity(new Intent(this, WearBooks.class))));
        JSONObject mem = c.optJSONObject("mem");
        if (mem != null && mem.optString("r").length() > 0) l.addView(WearUi.btn(this, "🧠 오늘의 암송 · " + mem.optString("r"), 0xFF3B2A5A, () -> { screen = "mem"; draw(); }));
        long at = WearStore.p(this).getLong("confAt", 0L);
        int q = WearStore.queue(this).length();
        l.addView(WearUi.tv(this, (at > 0 ? "받은 자료 " + (fresh ? "오늘" : c.optString("date")) + " · " + new SimpleDateFormat("M/d HH:mm", Locale.KOREA).format(new Date(at)) : "아직 받은 자료 없음") + (q > 0 ? " · 보낼 기록 " + q + "건" : ""), 10, 0xFF7F8AA0, false));
    }

    void drawMem(JSONObject c) {
        JSONObject m = c.optJSONObject("mem");
        l.addView(WearUi.tv(this, "🧠 오늘의 암송", 13, 0xFF9FB4EE, true));
        if (m != null) {
            l.addView(WearUi.tv(this, m.optString("r"), 15, 0xFFFFD166, true));
            l.addView(WearUi.body(this, m.optString("x"), WearStore.p(this).getInt("fsz", 15)));
            if (m.optString("t").length() > 0) l.addView(WearUi.tv(this, m.optString("t"), 11, 0xFFB0B8C8, false));
        }
        l.addView(WearUi.btn(this, "‹ 처음으로", 0xFF37474F, () -> { screen = "home"; draw(); }));
    }
}
