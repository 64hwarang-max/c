package __PKG__;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* 성경 워치 앱 저장소 — 기록은 성장일지 워치 앱을 거쳐 휴대폰으로 */
public class WearStore {
    static SharedPreferences p(Context c) { return c.getSharedPreferences("gjb", Context.MODE_PRIVATE); }

    static String main(Context c) { String s = c.getPackageName(); return s.endsWith(".bible") ? s.substring(0, s.length() - 6) : s; }

    static JSONObject conf(Context c) {
        try { return new JSONObject(p(c).getString("conf", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static void saveConf(Context c, String s) {
        if (s == null || s.length() < 3 || s.equals(p(c).getString("conf", ""))) return;
        p(c).edit().putString("conf", s).putLong("confAt", System.currentTimeMillis()).apply();
    }

    static String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(new Date()); }

    static JSONObject loc(Context c) {
        try { return new JSONObject(p(c).getString("loc_" + today(), "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static JSONObject locSub(JSONObject l, String k) {
        JSONObject o = l.optJSONObject(k);
        if (o == null) { o = new JSONObject(); try { l.put(k, o); } catch (Exception e) { /* 무시 */ } }
        return o;
    }

    static void saveLoc(Context c, JSONObject l) { p(c).edit().putString("loc_" + today(), l.toString()).apply(); }

    static JSONArray queue(Context c) {
        try { return new JSONArray(p(c).getString("q", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    static void log(Context c, String k, JSONObject o) {
        try {
            long t = System.currentTimeMillis();
            o.put("k", k); o.put("d", today()); o.put("st", t); o.put("id", "b" + t);
            JSONArray q = queue(c);
            q.put(o);
            p(c).edit().putString("q", q.toString()).apply();
        } catch (Exception e) { /* 무시 */ }
        flush(c);
    }

    /* 밀린 기록을 성장일지 워치 앱에 넘기고, 오늘 자료를 달라고 요청 */
    static void flush(Context c) {
        try {
            Intent i = new Intent(main(c) + ".GJ_LOGS");
            i.setPackage(main(c));
            i.putExtra("json", p(c).getString("q", "[]"));
            c.sendBroadcast(i);
        } catch (Exception e) { /* 무시 */ }
    }

    static void ack(Context c, String ids) {
        if (ids == null || ids.length() == 0) return;
        try {
            JSONArray a = new JSONArray(ids), q = queue(c), n = new JSONArray();
            for (int i = 0; i < q.length(); i++) {
                JSONObject o = q.optJSONObject(i);
                if (o == null) continue;
                boolean done = false;
                for (int k = 0; k < a.length(); k++) if (o.optString("id").equals(a.optString(k))) done = true;
                if (!done) n.put(o);
            }
            p(c).edit().putString("q", n.toString()).apply();
        } catch (Exception e) { /* 무시 */ }
    }
}
