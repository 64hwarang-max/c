package __PKG__;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.json.JSONArray;

/* 워치 안에 들어 있는 개역개정 본문 (assets/bib) */
public class WearBib {
    static String[] names = new String[0];
    static int[] cc = new int[0];
    static int cacheB = -1;
    static JSONArray cache = null;

    static String read(Context c, String f) {
        try (InputStream in = c.getAssets().open(f)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) b.write(buf, 0, r);
            return b.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    static boolean init(Context c) {
        if (names.length > 0) return true;
        String n = read(c, "bib/names.txt").trim();
        String k = read(c, "bib/cc.txt").trim();
        if (n.length() == 0 || k.length() == 0) return false;
        names = n.split("\n");
        String[] s = k.split(",");
        cc = new int[s.length];
        for (int i = 0; i < s.length; i++) { try { cc[i] = Integer.parseInt(s[i].trim()); } catch (Exception e) { cc[i] = 1; } }
        return true;
    }

    static String name(int b) { return b >= 0 && b < names.length ? names[b] : ("" + (b + 1)); }

    static JSONArray chap(Context c, int b, int ch) {
        try {
            if (cacheB != b || cache == null) { cache = new JSONArray(read(c, "bib/" + b + ".json")); cacheB = b; }
            return cache.optJSONArray(ch - 1);
        } catch (Exception e) {
            return null;
        }
    }

    /* b 책 c1:v1 ~ c2:v2 본문 */
    static String range(Context c, int b, int c1, int v1, int c2, int v2, boolean heads) {
        StringBuilder sb = new StringBuilder();
        for (int ch = c1; ch <= c2; ch++) {
            JSONArray a = chap(c, b, ch);
            if (a == null) continue;
            int s = ch == c1 ? v1 : 1, e = ch == c2 ? Math.min(v2, a.length()) : a.length();
            if (heads && c1 != c2) sb.append("\n[").append(ch).append(b == 18 ? "편" : "장").append("]\n");
            for (int v = s; v <= e; v++) sb.append(v).append(" ").append(a.optString(v - 1)).append("\n");
        }
        return sb.toString();
    }
}
