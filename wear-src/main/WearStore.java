package __PKG__;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import com.google.android.gms.wearable.DataItem;
import com.google.android.gms.wearable.DataItemBuffer;
import com.google.android.gms.wearable.DataMap;
import com.google.android.gms.wearable.DataMapItem;
import com.google.android.gms.wearable.PutDataMapRequest;
import com.google.android.gms.wearable.Wearable;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class WearStore {
    static long lastT = 0;

    static SharedPreferences p(Context c) { return c.getSharedPreferences("gjw", Context.MODE_PRIVATE); }

    static JSONObject conf(Context c) {
        try { return new JSONObject(p(c).getString("conf", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static void saveConf(Context c, String s) {
        p(c).edit().putLong("confSeen", System.currentTimeMillis()).putInt("confLen", s.length()).apply();
        if (s.equals(p(c).getString("conf", ""))) return;
        p(c).edit().putString("conf", s).putLong("confAt", System.currentTimeMillis()).apply();
        try {
            /* 휴대폰이 워치 기록을 모두 받아 넣었으면 폰 자료가 맞는 것(폰에서 다시 바꾼 것도 보임) */
            JSONObject l = loc(c), n = new JSONObject(s);
            if (n.optLong("ack", 0L) > 0 && n.optLong("ack", 0L) >= p(c).getLong("lastSent", 0L)) for (String k : new String[]{"pla", "pla2", "chk", "hab", "pri", "task", "pd", "mood", "tag", "rf", "fin", "fin0", "cd", "goal"}) l.remove(k);
            saveLoc(c, l);
        } catch (Exception e) { /* 무시 */ }
        WearTile.refresh(c);
        WearBridge.toBible(c, null);
    }

    static void send(Context c, JSONObject o) {
        try {
            long t = Math.max(System.currentTimeMillis(), lastT + 1);
            lastT = t;
            o.put("wid", "w" + t);
            if (!o.has("id")) o.put("id", "w" + t);
            PutDataMapRequest r = PutDataMapRequest.create("/gj/log/" + t);
            r.getDataMap().putString("json", o.toString());
            r.getDataMap().putLong("t", t);
            Wearable.getDataClient(c).putDataItem(r.asPutDataRequest().setUrgent());
            SharedPreferences sp = p(c);
            sp.edit().putInt("sent", sp.getInt("sent", 0) + 1).putLong("lastSent", t).apply();
        } catch (Exception e) {
            // 휴대폰과 연결되면 데이터 레이어가 나중에 보냅니다
        }
    }

    static void pull(Context c, Runnable done) {
        try {
            Wearable.getDataClient(c).getDataItems(Uri.parse("wear://*/gj/conf")).addOnCompleteListener(task -> {
                try {
                    if (task.isSuccessful()) {
                        DataItemBuffer b = task.getResult();
                        long best = -1;
                        DataMap bm = null;
                        for (DataItem it : b) {
                            DataMap m = DataMapItem.fromDataItem(it).getDataMap();
                            long t = m.getLong("t", 0L);
                            if (t > best) { best = t; bm = m; }
                        }
                        b.release();
                        final DataMap fm = bm;
                        if (fm != null) {
                            /* 첨부(압축) 자료는 화면 스레드에서 못 읽어서 따로 */
                            new Thread(() -> {
                                String js = readConf(c, fm);
                                if (js != null) saveConf(c, js);
                                if (done != null) done.run();
                            }).start();
                            return;
                        }
                    } else p(c).edit().putString("pullErr", task.getException() == null ? "?" : String.valueOf(task.getException().getMessage())).apply();
                } catch (Exception e) {
                    p(c).edit().putString("pullErr", String.valueOf(e.getMessage())).apply();
                }
                if (done != null) done.run();
            });
        } catch (Exception e) {
            if (done != null) done.run();
        }
    }

    /* 휴대폰이 보낸 자료 읽기: 글자 그대로 또는 압축 첨부 */
    static String readConf(Context c, DataMap m) {
        try {
            String js = m.getString("json");
            if (js != null) return js;
            com.google.android.gms.wearable.Asset a = m.getAsset("jz");
            if (a == null) return null;
            java.io.InputStream in = com.google.android.gms.tasks.Tasks.await(Wearable.getDataClient(c).getFdForAsset(a)).getInputStream();
            java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(in);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = gz.read(buf)) > 0) bo.write(buf, 0, n);
            gz.close();
            p(c).edit().remove("pullErr").apply();
            return new String(bo.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            p(c).edit().putString("pullErr", "압축 자료 읽기 실패: " + e.getMessage()).apply();
            return null;
        }
    }

    static String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(new Date()); }

    /* 워치에서 바꾼 오늘 상태(휴대폰이 다시 보내 주기 전까지 화면에 반영) */
    static JSONObject loc(Context c) {
        try { return new JSONObject(p(c).getString("loc_" + today(), "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static JSONObject locSub(JSONObject l, String k) {
        JSONObject o = l.optJSONObject(k);
        if (o == null) { o = new JSONObject(); try { l.put(k, o); } catch (Exception e) { /* 무시 */ } }
        return o;
    }

    static void saveLoc(Context c, JSONObject l) { p(c).edit().putString("loc_" + today(), l.toString()).apply(); }

    static void log(Context c, String k, JSONObject o) {
        try { o.put("k", k); o.put("d", today()); o.put("st", System.currentTimeMillis()); } catch (Exception e) { /* 무시 */ }
        send(c, o);
    }
}
