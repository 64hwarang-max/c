package __PKG__;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class WearRun extends Activity {
    final Handler h = new Handler(Looper.getMainLooper());
    TextView t1, t2, t3;
    LinearLayout btns;
    String lastMode = "";
    boolean pickSnd = false;
    TextView t4;
    final Runnable tick = new Runnable() {
        public void run() { draw(); h.postDelayed(this, 500); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF101522);
        LinearLayout l = WearUi.column(this);
        t1 = WearUi.tv(this, "", 12, 0xFFB0B8C8, false);
        t2 = WearUi.tv(this, "", 18, 0xFFFFFFFF, true);
        t3 = WearUi.tv(this, "", 34, 0xFFFFD166, true);
        t4 = WearUi.tv(this, "", 10, 0xFF7F8AA0, false);
        l.addView(t1); l.addView(t2); l.addView(t3); l.addView(t4);
        btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.VERTICAL);
        l.addView(btns);
        sv.addView(l);
        setContentView(sv);
    }

    @Override
    protected void onResume() { super.onResume(); lastMode = ""; h.post(tick); }

    @Override
    protected void onPause() { super.onPause(); h.removeCallbacks(tick); }

    void draw() {
        String ty = WearTimer.type;
        if (ty == null) { finish(); return; }
        boolean rate = "rate".equals(WearTimer.phase);
        if ("rt".equals(ty)) t1.setText("🔁 " + WearTimer.name + " · " + (WearTimer.idx + 1) + "/" + WearTimer.items.length());
        else t1.setText(rate ? "🎯 몰입 끝" : "🎯 몰입");
        t2.setText(WearTimer.curName());
        if (rate) {
            t3.setText("얼마나 집중했나요?");
            t3.setTextSize(15);
            t3.setTextColor(0xFFFFFFFF);
        } else {
            long r = WearTimer.remain();
            boolean over = r < 0;
            long s = Math.abs(r) / 1000L;
            t3.setText((over ? "+" : "") + (s / 60) + ":" + String.format("%02d", s % 60));
            t3.setTextSize(34);
            t3.setTextColor(over ? 0xFFFF6B6B : (WearTimer.paused ? 0xFF8899AA : 0xFFFFD166));
        }
        t4.setText("fc".equals(ty) && !rate && (WearSound.cur(this) > 0 || pickSnd) ? WearSound.status(this) : "");
        String mode = ty + "|" + WearTimer.phase + "|" + WearTimer.paused + "|" + WearTimer.idx + "|" + pickSnd + "|" + WearSound.cur(this);
        if (mode.equals(lastMode)) return;
        lastMode = mode;
        btns.removeAllViews();
        if (rate) {
            int[] vs = {100, 80, 60, 40, 20};
            for (int v : vs) {
                final int q = v;
                btns.addView(WearUi.btn(this, q + "%", 0xFF2E7D32, () -> WearTimer.rate(this, q)));
            }
        } else if ("rt".equals(ty)) {
            boolean last = WearTimer.idx >= WearTimer.items.length() - 1;
            btns.addView(WearUi.btn(this, last ? "✓ 끝" : "✓ 다음", 0xFF2E7D32, () -> WearTimer.next(this, false)));
            btns.addView(WearUi.btn(this, WearTimer.paused ? "▶ 계속" : "⏸ 멈춤", 0xFF37474F, () -> { WearTimer.pause(); lastMode = ""; }));
            btns.addView(WearUi.btn(this, "⏭ 건너뛰기", 0xFF37474F, () -> WearTimer.next(this, true)));
            btns.addView(WearUi.btn(this, "✕ 그만두기", 0xFF5D4037, () -> { WearTimer.stop(this); finish(); }));
        } else if (pickSnd) {
            for (int i = 0; i < WearSound.N.length; i++) {
                final int m = i;
                btns.addView(WearUi.btn(this, (WearSound.cur(this) == m ? "✓ " : "") + WearSound.N[m], WearSound.cur(this) == m ? 0xFF0E5A6B : 0xFF2A3348, () -> { WearSound.pick(this, m); lastMode = ""; }));
            }
            LinearLayout r = WearUi.row(this);
            r.addView(WearUi.sbtn(this, "🔉", 0xFF37474F, () -> WearSound.vol(this, false)));
            r.addView(WearUi.sbtn(this, "🔊", 0xFF37474F, () -> WearSound.vol(this, true)));
            btns.addView(r);
            btns.addView(WearUi.btn(this, "‹ 닫기", 0xFF37474F, () -> { pickSnd = false; lastMode = ""; }));
        } else {
            btns.addView(WearUi.btn(this, WearTimer.paused ? "▶ 계속" : "⏸ 멈춤", 0xFF37474F, () -> { WearTimer.pause(); lastMode = ""; }));
            btns.addView(WearUi.btn(this, "+5분", 0xFF37474F, WearTimer::plus5));
            btns.addView(WearUi.btn(this, WearSound.N[WearSound.cur(this)] + " ›", 0xFF0E5A6B, () -> { pickSnd = true; lastMode = ""; }));
            btns.addView(WearUi.btn(this, "■ 끝내기", 0xFFC62828, WearTimer::finishFc));
            btns.addView(WearUi.btn(this, "✕ 기록 없이 그만", 0xFF5D4037, () -> { WearTimer.stop(this); finish(); }));
        }
    }
}
