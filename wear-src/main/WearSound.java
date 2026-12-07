package __PKG__;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import java.util.Random;

/* 몰입 중 집중 소리 · 엠씨스퀘어식 뇌파 유도음 (워치에서 직접 만들어 재생) */
public class WearSound {
    static final String[] N = {"🔇 소리 없음", "🌊 갈색 소음", "🌧️ 빗소리", "🌫️ 백색 소음", "🎧 바이노럴",
            "🧠 엠씨 알파 · 집중", "🧠 엠씨 SMR · 공부", "🧠 엠씨 세타 · 휴식"};
    /* 엠씨 모드: 목표 뇌파(Hz) — 처음 5분 동안 목표보다 4Hz 높은 곳에서 천천히 내려감 */
    static final double[] MC = {0, 0, 0, 0, 0, 10, 14, 6};
    static volatile boolean on = false;
    static volatile int mode = 0, gen = 0;
    static volatile String err = "";
    static volatile boolean preview = false;

    static int cur(Context c) { return WearStore.p(c).getInt("snd", 0); }

    static boolean focusRunning() { return "fc".equals(WearTimer.type) && "run".equals(WearTimer.phase) && !WearTimer.paused; }

    /* 소리 고르기: 몰입 중이거나 미리 듣는 중이면 바로 바꿔 재생 */
    static void pick(Context c, int m) {
        WearStore.p(c).edit().putInt("snd", m).apply();
        boolean play = focusRunning() || preview;
        stop();
        if (m <= 0) preview = false;
        else if (play) start(c);
    }

    static void togglePreview(Context c) {
        if (preview) { preview = false; if (!focusRunning()) stop(); return; }
        if (cur(c) <= 0) WearStore.p(c).edit().putInt("snd", 5).apply();
        preview = true;
        stop();
        start(c);
    }

    static void vol(Context c, boolean up) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
        } catch (Exception e) { err = "음량 조절 실패"; }
    }

    /* 지금 소리가 나가는 곳 · 음량 */
    static String status(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            boolean bt = false, sp = false;
            for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                int t = d.getType();
                if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == 26 /* BLE 헤드셋 */) bt = true;
                if (t == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) sp = true;
            }
            int v = am.getStreamVolume(AudioManager.STREAM_MUSIC), mx = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            String out = bt ? "🎧 블루투스" : sp ? "🔈 워치 스피커" : "⚠️ 소리 낼 곳 없음 · 이어폰 연결";
            return (on ? "▶ 재생 중 · " : "") + out + " · 음량 " + v + "/" + mx + (v == 0 ? " (0이라 안 들림)" : "") + (err.length() > 0 ? "\n⚠️ " + err : "");
        } catch (Exception e) { return err; }
    }

    static synchronized void start(Context c) {
        int m = cur(c);
        if (m <= 0 || on) return;
        on = true;
        err = "";
        mode = m;
        final int my = ++gen;
        new Thread(() -> {
            AudioTrack t = null;
            try {
                int sr = 44100;
                int bs = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
                t = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                        .setBufferSizeInBytes(Math.max(bs * 2, 8192))
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build();
                if (t.getState() != AudioTrack.STATE_INITIALIZED) { err = "오디오를 열지 못했습니다"; on = false; return; }
                t.setVolume(1.0f);
                t.play();
                short[] buf = new short[2048];
                Random r = new Random();
                double[] br = new double[2], b0 = new double[2], b1 = new double[2], b2 = new double[2], drop = new double[2];
                double ph1 = 0, ph2 = 0, phb = 0, fade = 0;
                long n = 0;
                while (on && gen == my) {
                    double tgt = MC[mode];
                    for (int i = 0; i < buf.length; i += 2) {
                        fade = Math.min(1, fade + 1.0 / sr);
                        double fb = 0, env = 1, carL = 0, carR = 0;
                        if (tgt > 0) {
                            double sec = n / (double) sr;
                            fb = sec >= 300 ? tgt : tgt + 4 * (1 - sec / 300);
                            phb += 2 * Math.PI * fb / sr;
                            if (phb > 2 * Math.PI) phb -= 2 * Math.PI;
                            double s = 0.5 + 0.5 * Math.sin(phb);
                            env = s * s;
                            ph1 += 2 * Math.PI * 200 / sr;
                            ph2 += 2 * Math.PI * (200 + fb) / sr;
                            carL = Math.sin(ph1); carR = Math.sin(ph2);
                        }
                        if (mode == 4) { ph1 += 2 * Math.PI * 200 / sr; ph2 += 2 * Math.PI * 210 / sr; }
                        for (int ch = 0; ch < 2; ch++) {
                            double w = r.nextDouble() * 2 - 1, v;
                            if (mode == 1) { br[ch] = (br[ch] + 0.02 * w) / 1.02; v = br[ch] * 3.5; }
                            else if (mode == 2) {
                                b0[ch] = 0.99765 * b0[ch] + w * 0.099046; b1[ch] = 0.963 * b1[ch] + w * 0.2965164; b2[ch] = 0.57 * b2[ch] + w * 1.0526913;
                                double pink = (b0[ch] + b1[ch] + b2[ch] + w * 0.1848) * 0.11;
                                if (r.nextDouble() < 0.0003) drop[ch] = 0.25 + r.nextDouble() * 0.35;
                                drop[ch] *= 0.9965;
                                v = pink * 0.8 + w * drop[ch];
                            }
                            else if (mode == 3) v = w * 0.3;
                            else if (mode == 4) {
                                br[ch] = (br[ch] + 0.02 * w) / 1.02;
                                v = Math.sin(ch == 0 ? ph1 : ph2) * 0.3 + br[ch] * 1.2;
                            }
                            else {
                                /* 엠씨: 좌우 반복음(이어폰) + 같은 박자로 맥박치는 파도 소리(스피커에서도 들림) */
                                b0[ch] = 0.99765 * b0[ch] + w * 0.099046; b1[ch] = 0.963 * b1[ch] + w * 0.2965164; b2[ch] = 0.57 * b2[ch] + w * 1.0526913;
                                double pink = (b0[ch] + b1[ch] + b2[ch] + w * 0.1848) * 0.11;
                                v = (ch == 0 ? carL : carR) * (0.18 + 0.22 * env) + pink * (0.25 + 0.55 * env);
                            }
                            v = Math.max(-1, Math.min(1, v * 0.8 * fade));
                            buf[i + ch] = (short) (v * 32767);
                        }
                        if (ph1 > 2 * Math.PI) ph1 -= 2 * Math.PI;
                        if (ph2 > 2 * Math.PI) ph2 -= 2 * Math.PI;
                        n++;
                    }
                    int wr = t.write(buf, 0, buf.length);
                    if (wr < 0) { err = "재생 오류 " + wr; break; }
                }
            } catch (Throwable e) {
                err = "소리 오류: " + e.getClass().getSimpleName();
            } finally {
                if (gen == my) on = false;
                try { if (t != null) { t.stop(); t.release(); } } catch (Exception e) { /* 무시 */ }
            }
        }).start();
    }

    static void stop() { on = false; gen++; }

    static void end() { preview = false; stop(); }
}
