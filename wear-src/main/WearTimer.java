package __PKG__;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import org.json.JSONArray;
import org.json.JSONObject;

public class WearTimer extends Service {
    static String type = null; // "rt" 루틴 · "fc" 몰입
    static String phase = "";  // run · rate
    static String name = "", rid = "", act = "";
    static JSONArray items = new JSONArray();
    static int idx = 0, fcMin = 25;
    static long itemStart, pausedAt, pauseAcc, sessStart, fcEnd;
    static boolean paused = false, rang = false;
    static long[] actual = new long[0];
    static boolean[] skipped = new boolean[0];
    static WearTimer live;

    final Handler h = new Handler(Looper.getMainLooper());
    PowerManager.WakeLock wl;
    final Runnable tick = new Runnable() {
        public void run() { step(); h.postDelayed(this, 1000); }
    };

    static long now() { return System.currentTimeMillis(); }
    static long elapsed() { return Math.max(0L, (paused ? pausedAt : now()) - itemStart - pauseAcc); }
    static long planMs() {
        if ("fc".equals(type)) return fcMin * 60000L;
        JSONObject it = items.optJSONObject(idx);
        return (it == null ? 1 : Math.max(1, it.optInt("m", 1))) * 60000L;
    }
    static long remain() { return planMs() - elapsed(); }
    static String curName() {
        if ("fc".equals(type)) return act;
        JSONObject it = items.optJSONObject(idx);
        return it == null ? "" : it.optString("n", "");
    }

    static void startRoutine(Context c, JSONObject r) {
        JSONArray a = r.optJSONArray("items");
        if (a == null || a.length() == 0) return;
        type = "rt"; phase = "run"; rid = r.optString("id"); name = r.optString("name", "루틴"); items = a; idx = 0;
        actual = new long[a.length()]; skipped = new boolean[a.length()];
        sessStart = now(); itemStart = now(); paused = false; pauseAcc = 0; rang = false;
        go(c);
    }

    static void startFocus(Context c, String a, int min) {
        type = "fc"; phase = "run"; act = (a == null || a.length() == 0) ? "집중" : a; name = act; fcMin = Math.max(1, min);
        sessStart = now(); itemStart = now(); paused = false; pauseAcc = 0; rang = false;
        go(c);
        WearSound.start(c);
    }

    static void go(Context c) {
        Intent i = new Intent(c, WearTimer.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        Intent r = new Intent(c, WearRun.class);
        r.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(r);
    }

    static void pause() {
        if (type == null || "rate".equals(phase)) return;
        if (paused) { pauseAcc += now() - pausedAt; paused = false; if ("fc".equals(type) && live != null) WearSound.start(live); } else { paused = true; pausedAt = now(); WearSound.stop(); }
        if (live != null) live.notif();
    }

    static void plus5() {
        if (!"fc".equals(type) || "rate".equals(phase)) return;
        fcMin += 5; rang = false;
        if (live != null) live.notif();
    }

    static void next(Context c, boolean skip) {
        if (!"rt".equals(type)) return;
        actual[idx] = elapsed() / 1000L; skipped[idx] = skip;
        idx++; itemStart = now(); paused = false; pauseAcc = 0; rang = false;
        if (idx >= items.length()) finishRt(c);
        else { vib(c, new long[]{0, 120}); if (live != null) live.notif(); }
    }

    static void finishFc() {
        if (!"fc".equals(type) || "rate".equals(phase)) return;
        fcEnd = paused ? pausedAt : now();
        if (paused) { paused = false; }
        phase = "rate";
        WearSound.end();
        if (live != null) live.notif();
    }

    static void rate(Context c, int q) {
        if (!"fc".equals(type)) return;
        try {
            JSONObject o = new JSONObject();
            o.put("k", "fc"); o.put("act", act); o.put("st", sessStart); o.put("en", fcEnd);
            long ms = fcEnd - sessStart - pauseAcc;
            o.put("min", Math.max(1L, Math.round(ms / 60000.0)));
            o.put("q", q);
            WearStore.send(c, o);
        } catch (Exception e) {
            // 무시
        }
        stop(c);
    }

    static void finishRt(Context c) {
        try {
            JSONObject o = new JSONObject();
            o.put("k", "rt"); o.put("rid", rid); o.put("name", name); o.put("st", sessStart); o.put("en", now());
            JSONArray a = new JSONArray();
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                JSONObject x = new JSONObject();
                x.put("n", it == null ? "" : it.optString("n"));
                x.put("p", (it == null ? 1 : it.optInt("m", 1)) * 60);
                x.put("a", actual[i]);
                x.put("s", skipped[i]);
                a.put(x);
            }
            o.put("items", a);
            WearStore.send(c, o);
        } catch (Exception e) {
            // 무시
        }
        vib(c, new long[]{0, 300, 150, 300, 150, 300});
        stop(c);
    }

    static void stop(Context c) {
        WearSound.end();
        type = null; phase = "";
        c.stopService(new Intent(c, WearTimer.class));
    }

    static void vib(Context c, long[] pat) {
        try {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(pat, -1)); else v.vibrate(pat, -1);
        } catch (Exception e) {
            // 무시
        }
    }

    void step() {
        if (type == null) { stopSelf(); return; }
        if (paused || "rate".equals(phase)) return;
        if (!rang && remain() <= 0) {
            rang = true;
            vib(this, new long[]{0, 400, 200, 400, 200, 400});
            if ("fc".equals(type)) {
                finishFc();
                Intent r = new Intent(this, WearRun.class);
                r.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(r); } catch (Exception e) { /* 무시 */ }
            } else {
                notif();
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        live = this;
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gj:timer");
            wl.acquire(4L * 60 * 60 * 1000);
        } catch (Exception e) {
            // 무시
        }
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        startForeground(7701, build());
        h.removeCallbacks(tick);
        h.post(tick);
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        h.removeCallbacks(tick);
        live = null;
        try { if (wl != null && wl.isHeld()) wl.release(); } catch (Exception e) { /* 무시 */ }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    void notif() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(7701, build());
        } catch (Exception e) {
            // 무시
        }
    }

    Notification build() {
        String ch = "gj_timer";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(ch) == null) {
            NotificationChannel c = new NotificationChannel(ch, "실행 타이머", NotificationManager.IMPORTANCE_LOW);
            c.setSound(null, null);
            nm.createNotificationChannel(c);
        }
        Intent r = new Intent(this, WearRun.class);
        PendingIntent pi = PendingIntent.getActivity(this, 1, r, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, ch) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_w)
                .setContentTitle(("rt".equals(type) ? "🔁 " : "🎯 ") + curName())
                .setContentText("rate".equals(phase) ? "집중도를 눌러 기록하십시오" : (paused ? "멈춤" : "진행 중"))
                .setOngoing(true)
                .setContentIntent(pi);
        if (type != null && !paused && !"rate".equals(phase)) {
            b.setWhen(now() + remain()).setShowWhen(true).setUsesChronometer(true);
            if (Build.VERSION.SDK_INT >= 24) b.setChronometerCountDown(true);
        }
        return b.build();
    }
}
