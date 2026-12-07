package __PKG__;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/* 성경 책 · 장 고르기 */
public class WearBooks extends Activity {
    LinearLayout l;
    ScrollView sv;
    int book = -1;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF101522);
        l = WearUi.column(this);
        sv.addView(l);
        setContentView(sv);
        draw();
    }

    @Override
    public void onBackPressed() {
        if (book >= 0) { book = -1; draw(); } else super.onBackPressed();
    }

    void draw() {
        l.removeAllViews();
        if (!WearBib.init(this)) { l.addView(WearUi.tv(this, "워치에 성경 본문이 없습니다.", 12, 0xFFB0B8C8, false)); return; }
        if (book < 0) {
            l.addView(WearUi.tv(this, "📖 성경", 15, 0xFFFFFFFF, true));
            for (int i = 0; i < WearBib.names.length; i++) {
                if (i == 0) l.addView(WearUi.head(this, "구약"));
                if (i == 39) l.addView(WearUi.head(this, "신약"));
                final int b = i;
                l.addView(WearUi.btn(this, WearBib.name(b), i < 39 ? 0xFF23397A : 0xFF4A2A7A, () -> { book = b; draw(); }));
            }
        } else {
            l.addView(WearUi.tv(this, WearBib.name(book), 15, 0xFFFFD166, true));
            int n = WearBib.cc[book];
            LinearLayout r = null;
            for (int c = 1; c <= n; c++) {
                if ((c - 1) % 4 == 0) { r = WearUi.row(this); l.addView(r); }
                final int ch = c;
                r.addView(WearUi.sbtn(this, "" + c, 0xFF23397A, () -> {
                    Intent i = new Intent(this, WearRead.class);
                    i.putExtra("mode", "bb"); i.putExtra("b", book); i.putExtra("c", ch);
                    startActivity(i);
                }));
            }
            int rest = (4 - n % 4) % 4;
            for (int k = 0; k < rest && r != null; k++) { android.view.View v = new android.view.View(this); v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f)); r.addView(v); }
            l.addView(WearUi.btn(this, "‹ 책 목록", 0xFF37474F, () -> { book = -1; draw(); }));
        }
        sv.post(() -> { sv.scrollTo(0, 0); sv.requestFocus(); });
    }
}
