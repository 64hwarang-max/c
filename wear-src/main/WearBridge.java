package __PKG__;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import org.json.JSONArray;
import org.json.JSONObject;

/* 성경 워치 앱 ↔ 성장일지 워치 앱: 성경 앱 기록을 휴대폰으로 넘기고 오늘 자료를 건넴 */
public class WearBridge extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        JSONArray ids = new JSONArray();
        try {
            JSONArray a = new JSONArray(i.getStringExtra("json") == null ? "[]" : i.getStringExtra("json"));
            for (int k = 0; k < a.length(); k++) {
                JSONObject o = a.optJSONObject(k);
                if (o == null) continue;
                String k2 = o.optString("k");
                if (!"eo".equals(k2) && !"bbr".equals(k2)) continue;
                WearStore.send(c, o);
                ids.put(o.optString("id"));
            }
        } catch (Exception e) { /* 무시 */ }
        toBible(c, ids.toString());
    }

    static void toBible(Context c, String ack) {
        try {
            Intent o = new Intent(c.getPackageName() + ".GJ_CONF");
            o.setPackage(c.getPackageName() + ".bible");
            o.putExtra("conf", WearStore.p(c).getString("conf", "{}"));
            if (ack != null) o.putExtra("ack", ack);
            c.sendBroadcast(o);
        } catch (Exception e) { /* 무시 */ }
    }
}
