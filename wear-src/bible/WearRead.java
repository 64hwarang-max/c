package __PKG__;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

/* 성경 읽기: 장 단위(bb) · 어성경 Day(eo) */
public class WearRead extends Activity {
    ScrollView sv;
    LinearLayout l;
    String mode;
    int b, c;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF101522);
        l = WearUi.column(this);
        sv.addView(l);
        setContentView(sv);
        Intent i = getIntent();
        mode = i.getStringExtra("mode");
        b = i.getIntExtra("b", 0);
        c = i.getIntExtra("c", 1);
        draw();
    }

    int fs() { return WearStore.p(this).getInt("fsz", 15); }

    void sizeRow() {
        LinearLayout r = WearUi.row(this);
        r.addView(WearUi.sbtn(this, "가-", 0xFF37474F, () -> { WearStore.p(this).edit().putInt("fsz", Math.max(11, fs() - 1)).apply(); draw(); }));
        r.addView(WearUi.sbtn(this, "가+", 0xFF37474F, () -> { WearStore.p(this).edit().putInt("fsz", Math.min(24, fs() + 1)).apply(); draw(); }));
        l.addView(r);
    }

    void draw() {
        l.removeAllViews();
        boolean ok = WearBib.init(this);
        if ("eo".equals(mode)) drawEo(ok);
        else if (!ok) { l.addView(WearUi.tv(this, diag(), 12, 0xFFB0B8C8, false)); return; }
        else drawBb();
        sv.post(() -> { sv.scrollTo(0, 0); sv.requestFocus(); });
    }

    void drawBb() {
        if (b < 0) b = 0;
        if (b >= WearBib.cc.length) b = WearBib.cc.length - 1;
        int max = WearBib.cc[b];
        if (c < 1) c = 1;
        if (c > max) c = max;
        WearStore.p(this).edit().putString("bbLast", b + ":" + c).apply();
        l.addView(WearUi.tv(this, WearBib.name(b) + " " + c + (b == 18 ? "편" : "장"), 15, 0xFFFFD166, true));
        sizeRow();
        JSONArray a = WearBib.chap(this, b, c);
        l.addView(WearUi.body(this, a == null ? "본문을 읽지 못했습니다." : WearBib.range(this, b, c, 1, c, a.length(), false), fs()));
        JSONObject loc = WearStore.loc(this);
        boolean read = WearStore.locSub(loc, "bbr").optBoolean(b + "-" + c, false);
        l.addView(WearUi.btn(this, read ? "✓ 읽음 표시함" : "✓ 이 장 읽음", read ? 0xFF37474F : 0xFF2E7D32, () -> {
            JSONObject lo = WearStore.loc(this);
            try { WearStore.locSub(lo, "bbr").put(b + "-" + c, true); } catch (Exception e) { /* 무시 */ }
            WearStore.saveLoc(this, lo);
            try { JSONObject o = new JSONObject(); o.put("b", b); o.put("c", c); WearStore.log(this, "bbr", o); } catch (Exception e) { /* 무시 */ }
            WearTimer.vib(this, new long[]{0, 80});
            if (c < max) { c++; draw(); } else draw();
        }));
        LinearLayout r = WearUi.row(this);
        r.addView(WearUi.sbtn(this, "◀ 이전", 0xFF23397A, () -> { if (c > 1) c--; else if (b > 0) { b--; c = WearBib.cc[b]; } draw(); }));
        r.addView(WearUi.sbtn(this, "다음 ▶", 0xFF23397A, () -> { if (c < max) c++; else if (b < WearBib.cc.length - 1) { b++; c = 1; } draw(); }));
        l.addView(r);
        l.addView(WearUi.btn(this, "📚 다른 책·장", 0xFF37474F, () -> { startActivity(new Intent(this, WearBooks.class)); finish(); }));
    }

    String diag() {
        int n = 0;
        try { String[] a = getAssets().list("bib"); n = a == null ? 0 : a.length; } catch (Exception e) { /* 무시 */ }
        return "워치에 성경 본문이 없습니다 (bib " + n + "개). 새 워치 앱을 설치하거나 휴대폰 앱을 열어 오늘 본문을 받으십시오.";
    }

    void drawEo(boolean ok) {
        Intent i = getIntent();
        String ref = i.getStringExtra("ref");
        int day = i.getIntExtra("day", 0);
        final double s = i.getDoubleExtra("s", 0), e = i.getDoubleExtra("e", 0);
        l.addView(WearUi.tv(this, "📚 어성경 Day " + day, 15, 0xFFFFD166, true));
        l.addView(WearUi.tv(this, ref == null ? "" : ref, 11, 0xFFB0B8C8, false));
        sizeRow();
        String tx = i.getStringExtra("tx");
        boolean any = false;
        if (ok) try {
            JSONArray P = new JSONArray(i.getStringExtra("p"));
            for (int k = 0; k < P.length(); k++) {
                JSONArray q = P.optJSONArray(k);
                if (q == null) continue;
                int bb = q.optInt(0), c1 = q.optInt(1), v1 = q.optInt(2), c2 = q.optInt(3), v2 = q.optInt(4);
                String body = WearBib.range(this, bb, c1, v1, c2, v2, true);
                if (body.trim().length() == 0) continue;
                any = true;
                TextView h = WearUi.tv(this, WearBib.name(bb) + " " + (c1 == c2 ? c1 + ":" + v1 + "-" + v2 : c1 + ":" + v1 + " – " + c2 + ":" + v2), 13, 0xFF9FB4EE, true);
                l.addView(h);
                l.addView(WearUi.body(this, body, fs()));
            }
        } catch (Exception x) { /* 아래에서 휴대폰이 보낸 본문으로 */ }
        if (!any) {
            if (tx != null && tx.trim().length() > 0) l.addView(WearUi.body(this, tx, fs()));
            else l.addView(WearUi.tv(this, diag(), 12, 0xFFB0B8C8, false));
        }
        JSONObject loc = WearStore.loc(this);
        final String key = (long) s + "-" + (long) e;
        boolean done = WearStore.locSub(loc, "eo").optBoolean(key, false) || i.getBooleanExtra("done", false);
        l.addView(WearUi.btn(this, done ? "✓ 다 읽음 표시함" : "✓ Day " + day + " 다 읽음", done ? 0xFF37474F : 0xFF2E7D32, () -> {
            JSONObject lo = WearStore.loc(this);
            try { WearStore.locSub(lo, "eo").put(key, true); } catch (Exception x) { /* 무시 */ }
            WearStore.saveLoc(this, lo);
            try { JSONObject o = new JSONObject(); o.put("s", s); o.put("e", e); o.put("day", day); WearStore.log(this, "eo", o); } catch (Exception x) { /* 무시 */ }
            WearTimer.vib(this, new long[]{0, 120, 80, 120});
            finish();
        }));
    }
}
