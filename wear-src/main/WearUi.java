package __PKG__;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class WearUi {
    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static TextView tv(Context c, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 4);
        t.setLayoutParams(lp);
        return t;
    }

    static Button btn(Context c, String s, int color, Runnable on) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(0xFFFFFFFF);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, 22));
        b.setBackground(g);
        b.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 46));
        lp.topMargin = dp(c, 6);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> on.run());
        return b;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        int side = dp(c, 22);
        l.setPadding(side, dp(c, 30), side, dp(c, 44));
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 6);
        l.setLayoutParams(lp);
        return l;
    }

    static Button sbtn(Context c, String s, int color, Runnable on) {
        Button b = btn(c, s, color, on);
        b.setTextSize(13);
        b.setPadding(dp(c, 2), dp(c, 2), dp(c, 2), dp(c, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(c, 42), 1f);
        lp.leftMargin = dp(c, 2); lp.rightMargin = dp(c, 2);
        b.setLayoutParams(lp);
        return b;
    }

    static TextView body(Context c, String s, int sp) {
        TextView t = tv(c, s, sp, 0xFFE8ECF4, false);
        t.setGravity(Gravity.START);
        t.setLineSpacing(0, 1.25f);
        return t;
    }

    static Button one(Button b) {
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return b;
    }

    /* 점수 색: 25까지 검정 · 50까지 빨강 · 75까지 노랑 · 그 위 초록 */
    static int scCol(int pct) { return pct <= 25 ? 0xFF1B1B1B : pct <= 50 ? 0xFFC62828 : pct <= 75 ? 0xFFB8860B : 0xFF2E7D32; }

    static TextView head(Context c, String s) {
        TextView t = tv(c, s, 13, 0xFF9FB4EE, true);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) t.getLayoutParams();
        lp.topMargin = dp(c, 14);
        return t;
    }
}
