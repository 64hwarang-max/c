package __PKG__;

import androidx.concurrent.futures.ResolvableFuture;
import androidx.wear.protolayout.ActionBuilders;
import androidx.wear.protolayout.ColorBuilders;
import androidx.wear.protolayout.DimensionBuilders;
import androidx.wear.protolayout.LayoutElementBuilders;
import androidx.wear.protolayout.ModifiersBuilders;
import androidx.wear.protolayout.ResourceBuilders;
import androidx.wear.protolayout.TimelineBuilders;
import androidx.wear.tiles.RequestBuilders;
import androidx.wear.tiles.TileBuilders;
import androidx.wear.tiles.TileService;
import com.google.common.util.concurrent.ListenableFuture;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* 타일: 이번 주 점수 · 지금/다음 일정 · 챙길 것 (누르면 앱) */
public class WearTile extends TileService {
    static int hm(String s) {
        try { String[] p = s.split(":"); return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]); } catch (Exception e) { return -1; }
    }

    LayoutElementBuilders.LayoutElement text(String s, float sp, int color, boolean bold) {
        LayoutElementBuilders.FontStyle.Builder f = new LayoutElementBuilders.FontStyle.Builder()
                .setSize(DimensionBuilders.sp(sp))
                .setColor(ColorBuilders.argb(color));
        if (bold) f.setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD);
        return new LayoutElementBuilders.Text.Builder().setText(s).setFontStyle(f.build()).setMaxLines(2).build();
    }

    LayoutElementBuilders.LayoutElement gap(int dp) {
        return new LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(dp)).build();
    }

    @Override
    protected ListenableFuture<TileBuilders.Tile> onTileRequest(RequestBuilders.TileRequest req) {
        JSONObject c = WearStore.conf(this);
        boolean fresh = WearStore.today().equals(c.optString("date"));
        String sc = "–", now = "", crit = "";
        int scv = 0;
        JSONObject wk = c.optJSONObject("week");
        if (wk != null && wk.optInt("t", -1) >= 0) { scv = wk.optInt("t"); sc = scv + "점"; }
        if (fresh) {
            JSONArray plan = c.optJSONArray("plan");
            int nowM = hm(new SimpleDateFormat("HH:mm", Locale.KOREA).format(new Date()));
            if (plan != null) for (int i = 0; i < plan.length(); i++) {
                JSONObject p = plan.optJSONObject(i);
                if (p == null) continue;
                int s = hm(p.optString("s")), e = hm(p.optString("e"));
                if (s <= nowM && nowM < e && now.length() == 0) now = "지금 ~" + p.optString("e") + " " + p.optString("act");
                if (s > nowM) { now = (now.length() > 0 ? now + "\n" : "") + "다음 " + p.optString("s") + " " + p.optString("act"); break; }
            }
            JSONArray cr = c.optJSONArray("crit");
            int got = 0;
            if (cr != null) for (int i = 0; i < cr.length(); i++) {
                JSONArray r = cr.optJSONObject(i) == null ? null : cr.optJSONObject(i).optJSONArray("r");
                if (r != null) for (int k = 0; k < r.length(); k++) { JSONObject it = r.optJSONObject(k); if (it != null && it.optInt("rv") != 1 && it.optInt("l") >= 3) got++; }
            }
            JSONArray tk = c.optJSONArray("tasks");
            int left = tk == null ? 0 : tk.length();
            crit = "✅ " + got + "개 함" + (left > 0 ? " · 📋 할 일 " + left : "");
        }
        int col = scv <= 25 ? 0xFFB0B8C8 : scv <= 50 ? 0xFFEF5350 : scv <= 75 ? 0xFFFFCA28 : 0xFF66BB6A;
        LayoutElementBuilders.Column.Builder col1 = new LayoutElementBuilders.Column.Builder()
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .addContent(text("성장일지", 12, 0xFF9FB4EE, false))
                .addContent(text("📊 이번 주 " + sc, 18, col, true))
                .addContent(gap(6))
                .addContent(text(fresh ? (now.length() > 0 ? now : "남은 일정 없음") : "휴대폰 앱을 열어 주십시오", 13, 0xFFFFFFFF, false));
        if (crit.length() > 0) col1.addContent(gap(4)).addContent(text(crit, 12, 0xFFB0B8C8, false));
        ModifiersBuilders.Clickable click = new ModifiersBuilders.Clickable.Builder()
                .setId("open")
                .setOnClick(new ActionBuilders.LaunchAction.Builder()
                        .setAndroidActivity(new ActionBuilders.AndroidActivity.Builder()
                                .setPackageName(getPackageName())
                                .setClassName(WearMain.class.getName())
                                .build())
                        .build())
                .build();
        LayoutElementBuilders.Box root = new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.expand())
                .setModifiers(new ModifiersBuilders.Modifiers.Builder().setClickable(click).build())
                .addContent(col1.build())
                .build();
        TileBuilders.Tile tile = new TileBuilders.Tile.Builder()
                .setResourcesVersion("1")
                .setFreshnessIntervalMillis(10 * 60 * 1000)
                .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(root))
                .build();
        ResolvableFuture<TileBuilders.Tile> f = ResolvableFuture.create();
        f.set(tile);
        return f;
    }

    @Override
    protected ListenableFuture<ResourceBuilders.Resources> onTileResourcesRequest(RequestBuilders.ResourcesRequest req) {
        ResolvableFuture<ResourceBuilders.Resources> f = ResolvableFuture.create();
        f.set(new ResourceBuilders.Resources.Builder().setVersion("1").build());
        return f;
    }

    static void refresh(android.content.Context c) {
        try { TileService.getUpdater(c).requestUpdate(WearTile.class); } catch (Throwable e) { /* 무시 */ }
    }
}
