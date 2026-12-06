package ir.vir.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

public class Tones {
    static final int SR = 22050;
    static volatile AudioTrack track;
    static volatile Ringtone ring;
    static volatile long token = 0;

    static void beep(short[] buf, double f, double st, double len, int wave, double amp) {
        int s0 = (int) (st * SR), n = (int) (len * SR);
        for (int i = 0; i < n && s0 + i < buf.length; i++) {
            double t = i / (double) SR;
            double env = Math.min(1.0, t / 0.015) * Math.exp(-t * 6.0 / len);
            double ph = 2 * Math.PI * f * t;
            double v = wave == 1 ? (Math.sin(ph) >= 0 ? 1 : -1) * 0.5 : Math.sin(ph);
            int x = buf[s0 + i] + (int) (v * env * amp * 32767);
            buf[s0 + i] = (short) Math.max(-32767, Math.min(32767, x));
        }
    }

    static double pattern(short[] b, String id, double t0, double v) {
        if ("soft".equals(id)) {
            double[] f = {523, 659, 784, 1047, 784, 659};
            for (int i = 0; i < f.length; i++) beep(b, f[i], t0 + i * .32, .9, 0, .30 * v);
            return 2.4;
        }
        if ("digital".equals(id)) {
            for (int i = 0; i < 4; i++) beep(b, 2000, t0 + i * .14, .08, 1, .45 * v);
            return 1;
        }
        if ("chime".equals(id)) {
            double[][] nn = {{1568, 0}, {1319, .25}, {1047, .5}, {1319, .75}};
            for (double[] q : nn) { beep(b, q[0], t0 + q[1], 1.4, 0, .28 * v); beep(b, q[0] * 2.76, t0 + q[1], .6, 0, .08 * v); }
            return 2;
        }
        if ("strong".equals(id)) {
            int s0 = (int) (t0 * SR), n = SR;
            double ph = 0;
            for (int i = 0; i < n && s0 + i < b.length; i++) {
                double t = i / (double) SR;
                double f = t < .5 ? 600 + 1200 * t : 1200 - 1200 * (t - .5);
                ph += 2 * Math.PI * f / SR;
                double saw = 2 * ((ph / (2 * Math.PI)) % 1.0) - 1;
                b[s0 + i] = (short) (saw * .4 * v * 32767);
            }
            return 1;
        }
        double[] f = {880, 1175, 1568};
        for (int i = 0; i < 3; i++) beep(b, f[i], t0 + i * .18, .3, 0, .35 * v);
        return 2;
    }

    static short[] synth(String id, int vol, double secs) {
        short[] b = new short[(int) (secs * SR)];
        double v = Math.max(.05, vol / 100.0), t = .05;
        while (t < secs) t += pattern(b, id, t, v);
        return b;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("vir", Context.MODE_PRIVATE); }

    static void stop() {
        token++;
        try { if (track != null) { track.stop(); track.release(); } } catch (Exception e) { }
        track = null;
        try { if (ring != null) ring.stop(); } catch (Exception e) { }
        ring = null;
    }

    /** Plays the given tone, blocking for at most secs seconds (or until stop()). */
    static void play(Context c, String id, int vol, double secs) {
        stop();
        long my = token;
        try {
            if ("system".equals(id)) {
                String u = prefs(c).getString("toneUri", null);
                Uri uri = u != null ? Uri.parse(u) : RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                Ringtone r = RingtoneManager.getRingtone(c, uri);
                if (r == null) { id = "classic"; }
                else {
                    if (Build.VERSION.SDK_INT >= 21) r.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
                    if (Build.VERSION.SDK_INT >= 28) { r.setLooping(true); r.setVolume(Math.max(.05f, vol / 100f)); }
                    ring = r;
                    r.play();
                    long end = System.currentTimeMillis() + (long) (secs * 1000);
                    while (System.currentTimeMillis() < end && my == token) {
                        if (Build.VERSION.SDK_INT < 28 && !r.isPlaying()) r.play();
                        Thread.sleep(200);
                    }
                    if (my == token) stop();
                    return;
                }
            }
            short[] pcm = synth(id, vol, Math.min(secs, 30));
            AudioTrack t;
            if (Build.VERSION.SDK_INT >= 23) {
                t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(pcm.length * 2).setTransferMode(AudioTrack.MODE_STATIC).build();
            } else {
                t = new AudioTrack(AudioManager.STREAM_ALARM, SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, pcm.length * 2, AudioTrack.MODE_STATIC);
            }
            t.write(pcm, 0, pcm.length);
            track = t;
            t.play();
            long end = System.currentTimeMillis() + (long) (pcm.length * 1000L / SR) + 200;
            while (System.currentTimeMillis() < end && my == token) Thread.sleep(150);
            if (my == token) stop();
        } catch (Exception e) { }
    }

    static void playAsync(final Context c, final String id, final int vol, final double secs) {
        new Thread(new Runnable() { public void run() { play(c, id, vol, secs); } }).start();
    }
}
