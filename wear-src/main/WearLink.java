package __PKG__;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.wearable.DataClient;
import com.google.android.gms.wearable.DataItem;
import com.google.android.gms.wearable.DataItemBuffer;
import com.google.android.gms.wearable.DataMapItem;
import com.google.android.gms.wearable.Node;
import com.google.android.gms.wearable.PutDataMapRequest;
import com.google.android.gms.wearable.Wearable;
import org.json.JSONArray;

@CapacitorPlugin(name = "WearLink")
public class WearLink extends Plugin {
    static WearLink live;

    @Override
    public void load() { live = this; }

    static void enqueue(Context c, String js) {
        SharedPreferences p = c.getSharedPreferences("wearq", Context.MODE_PRIVATE);
        try {
            JSONArray q = new JSONArray(p.getString("q", "[]"));
            q.put(js);
            JSONArray out = new JSONArray();
            for (int i = Math.max(0, q.length() - 200); i < q.length(); i++) out.put(q.get(i));
            p.edit().putString("q", out.toString()).apply();
        } catch (Exception e) {
            p.edit().putString("q", "[]").apply();
        }
    }

    static void ping() {
        WearLink w = live;
        if (w == null) return;
        try {
            JSObject o = new JSObject();
            o.put("at", System.currentTimeMillis());
            w.notifyListeners("wear", o);
        } catch (Exception e) {
            // 앱이 꺼져 있으면 다음에 열 때 가져갑니다
        }
    }

    @PluginMethod
    public void push(PluginCall call) {
        try {
            String js = call.getString("json", "{}");
            byte[] raw = js.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            PutDataMapRequest r = PutDataMapRequest.create("/gj/conf");
            /* 워치 자료 한 칸은 100KB까지라, 큰 자료는 압축해 첨부 파일로 보냄 */
            final boolean big = raw.length > 60000;
            int sz = raw.length;
            if (big) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                java.util.zip.GZIPOutputStream gz = new java.util.zip.GZIPOutputStream(bo);
                gz.write(raw); gz.close();
                byte[] z = bo.toByteArray();
                sz = z.length;
                r.getDataMap().putAsset("jz", com.google.android.gms.wearable.Asset.createFromBytes(z));
            } else r.getDataMap().putString("json", js);
            r.getDataMap().putLong("t", System.currentTimeMillis());
            final int bytes = raw.length, sent = sz;
            Wearable.getDataClient(getContext()).putDataItem(r.asPutDataRequest().setUrgent()).addOnCompleteListener(t -> {
                if (t.isSuccessful()) {
                    JSObject o = new JSObject();
                    o.put("bytes", bytes); o.put("sent", sent); o.put("zip", big);
                    call.resolve(o);
                } else call.reject("워치로 보내지 못했습니다: " + (t.getException() == null ? "알 수 없음" : t.getException().getMessage()));
            });
        } catch (Exception e) {
            call.reject("워치로 보내지 못했습니다: " + e.getMessage());
        }
    }

    @PluginMethod
    public void drain(PluginCall call) {
        SharedPreferences p = getContext().getSharedPreferences("wearq", Context.MODE_PRIVATE);
        String s = p.getString("q", "[]");
        p.edit().putString("q", "[]").apply();
        JSObject r = new JSObject();
        r.put("json", s);
        call.resolve(r);
    }

    @PluginMethod
    public void nodes(PluginCall call) {
        try {
            Wearable.getNodeClient(getContext()).getConnectedNodes().addOnCompleteListener(t -> {
                JSObject r = new JSObject();
                JSArray a = new JSArray();
                if (t.isSuccessful() && t.getResult() != null) for (Node n : t.getResult()) a.put(n.getDisplayName());
                r.put("nodes", a);
                call.resolve(r);
            });
        } catch (Exception e) {
            JSObject r = new JSObject();
            r.put("nodes", new JSArray());
            r.put("err", String.valueOf(e.getMessage()));
            call.resolve(r);
        }
    }

    @PluginMethod
    public void pull(PluginCall call) {
        try {
            Context c = getContext();
            Wearable.getDataClient(c).getDataItems(Uri.parse("wear://*/gj/log"), DataClient.FILTER_PREFIX).addOnCompleteListener(t -> {
                int n = 0;
                if (t.isSuccessful()) {
                    DataItemBuffer b = t.getResult();
                    for (DataItem it : b) {
                        String js = DataMapItem.fromDataItem(it).getDataMap().getString("json");
                        if (js != null) { enqueue(c, js); n++; }
                        try { Wearable.getDataClient(c).deleteDataItems(it.getUri()); } catch (Exception e) { /* 무시 */ }
                    }
                    b.release();
                }
                JSObject r = new JSObject();
                r.put("n", n);
                call.resolve(r);
            });
        } catch (Exception e) {
            JSObject r = new JSObject();
            r.put("n", 0);
            call.resolve(r);
        }
    }
}
