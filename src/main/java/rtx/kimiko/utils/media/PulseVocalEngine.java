package rtx.kimiko.utils.media;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Recode by ShadowTLS: чистая Java-реализация голосовых функций на Linux.
 * Нативный vocal-движок был вырезан из билда, поэтому nativeVocalStart /
 * nativeVocalLevel / nativeSetSessionMuted были пустышками на всех платформах.
 *
 * Как это работает:
 *  - Захват системного вывода (монитор дефолтного sink) через parec
 *    (PulseAudio/pipewire-pulse) в сыром PCM s16le mono 22050 Гц.
 *  - Каждые 1024 сэмплов (≈46 мс) — оконное FFT, считается доля энергии
 *    вокальной полосы 250–4000 Гц против полной 40–8000 Гц: когда в музыке
 *    поют — доля заметно выше, чем в инструментальных проигрышах.
 *  - Уровень 0..1 сглаживается и отдаётся в свечение лириков.
 *  - Мьют процесса — через pactl по application.process.binary, имя
 *    Windows-стиля ("Spotify.exe") автоматически нормализуется в "spotify".
 */
public final class PulseVocalEngine {

    private static final int FFT = 1024;
    private static final int RATE = 22050;
    private static final long RETRY_INTERVAL_MS = 5000L;

    private static volatile Process capture;
    private static volatile Thread worker;
    private static volatile boolean running;
    private static volatile boolean everRan;
    private static volatile float level = 0.0f;
    private static volatile float rawPeak = 0.0f;
    private static final AtomicInteger frames = new AtomicInteger();
    private static volatile long lastFailMs;
    private static volatile String target = "";

    private PulseVocalEngine() {
    }

    // =====================================================================
    // capture
    // =====================================================================

    public static synchronized boolean start(String process) {
        String norm = normalize(process);
        target = norm;
        if (running) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (now - lastFailMs < RETRY_INTERVAL_MS) {
            return false;
        }
        try {
            Process p = new ProcessBuilder("parec", "-d", "@DEFAULT_MONITOR@",
                    "--format=s16le", "--channels=1", "--rate=" + RATE)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            try {
                p.getOutputStream().close();
            } catch (Throwable ignored) {
            }
            capture = p;
            running = true;
            everRan = true;
            Thread t = new Thread(() -> readLoop(p), "Kimiko-Vocal");
            t.setDaemon(true);
            worker = t;
            t.start();
            return true;
        } catch (Throwable ignored) {
            lastFailMs = now;
            running = false;
            capture = null;
            return false;
        }
    }

    public static synchronized void stop() {
        running = false;
        Thread t = worker;
        if (t != null) {
            t.interrupt();
        }
        Process p = capture;
        if (p != null) {
            p.destroyForcibly();
            capture = null;
        }
        worker = null;
        level = 0.0f;
        rawPeak = 0.0f;
    }

    public static boolean isRunning() {
        return running;
    }

    public static float level() {
        return running ? level : -1.0f;
    }

    public static int frames() {
        return running ? frames.get() : -1;
    }

    public static float rawPeak() {
        return rawPeak;
    }

    private static void readLoop(Process p) {
        byte[] buf = new byte[FFT * 2];
        int filled = 0;
        try (InputStream in = p.getInputStream()) {
            while (running && capture == p && !Thread.currentThread().isInterrupted()) {
                int n = in.read(buf, filled, buf.length - filled);
                if (n < 0) {
                    break;
                }
                filled += n;
                if (filled >= buf.length) {
                    analyze(buf);
                    filled = 0;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            p.destroyForcibly();
            synchronized (PulseVocalEngine.class) {
                if (capture == p) {
                    running = false;
                    capture = null;
                    worker = null;
                    level = 0.0f;
                    rawPeak = 0.0f;
                    lastFailMs = System.currentTimeMillis();
                }
            }
        }
    }

    private static void analyze(byte[] buf) {
        double[] re = new double[FFT];
        double[] im = new double[FFT];
        float peak = 0.0f;
        for (int i = 0; i < FFT; ++i) {
            int lo = buf[i * 2] & 0xFF;
            int hi = buf[i * 2 + 1];
            double v = (short) ((hi << 8) | lo) / 32768.0;
            double a = (float) Math.abs(v);
            if (a > peak) {
                peak = (float) a;
            }
            // Hann window
            re[i] = v * (0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / (FFT - 1)));
        }
        fft(re, im);
        double vocal = 0.0;
        double total = 0.0;
        double binHz = (double) RATE / FFT;
        for (int k = 1; k < FFT / 2; ++k) {
            double mag = re[k] * re[k] + im[k] * im[k];
            double f = k * binHz;
            if (f >= 40.0 && f <= 8000.0) {
                total += mag;
            }
            if (f >= 250.0 && f <= 4000.0) {
                vocal += mag;
            }
        }
        double share = total > 1e-12 ? vocal / total : 0.0;
        // Доля вокальной полосы ~0.15-0.2 в инструментале, ~0.35-0.55 при вокале.
        double inst = Math.max(0.0, Math.min(1.0, (share - 0.18) / 0.22));
        float l = level;
        l = (float) Math.max(inst, l * 0.90); // быстрая атака, плавный спад
        if (peak < 0.01) {
            l *= 0.5f; // почти тишина — не держим уровень
        }
        level = Math.max(0.0f, Math.min(1.0f, l));
        rawPeak = peak;
        frames.incrementAndGet();
    }

    /** Компактное итеративное radix-2 FFT. */
    private static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; ++i) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) {
                j ^= bit;
            }
            j ^= bit;
            if (i < j) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2.0 * Math.PI / len;
            double wr = Math.cos(ang);
            double wi = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double cr = 1.0;
                double ci = 0.0;
                for (int k = 0; k < len / 2; ++k) {
                    int a = i + k;
                    int b = i + k + len / 2;
                    double ur = re[a];
                    double ui = im[a];
                    double vr = re[b] * cr - im[b] * ci;
                    double vi = re[b] * ci + im[b] * cr;
                    re[a] = ur + vr;
                    im[a] = ui + vi;
                    re[b] = ur - vr;
                    im[b] = ui - vi;
                    double ncr = cr * wr - ci * wi;
                    ci = cr * wi + ci * wr;
                    cr = ncr;
                }
            }
        }
    }

    // =====================================================================
    // per-application mute (pactl)
    // =====================================================================

    public static boolean setMuted(String process, boolean muted) {
        List<Integer> ids = findSinkInputs(process);
        if (ids.isEmpty()) {
            return false;
        }
        boolean any = false;
        for (int id : ids) {
            if (exec(2500, "pactl", "set-sink-input-mute", String.valueOf(id), muted ? "1" : "0") != null) {
                any = true;
            }
        }
        return any;
    }

    /** 1 — мьют, 0 — не мьют, -1 — стрим не найден. */
    public static int sessionMuted(String process) {
        List<int[]> found = new ArrayList<>(); // [id, mutedFlag]
        collectMatches(process, found);
        if (found.isEmpty()) {
            return -1;
        }
        for (int[] e : found) {
            if (e[1] == 0) {
                return 0;
            }
        }
        return 1;
    }

    private static List<Integer> findSinkInputs(String process) {
        List<int[]> found = new ArrayList<>();
        collectMatches(process, found);
        List<Integer> ids = new ArrayList<>();
        for (int[] e : found) {
            ids.add(e[0]);
        }
        return ids;
    }

    private static void collectMatches(String process, List<int[]> found) {
        String target = normalize(process);
        if (target.isEmpty()) {
            return;
        }
        String out = exec(2500, "pactl", "list", "sink-inputs");
        if (out == null || out.isBlank()) {
            return;
        }
        Integer curId = null;
        int curMuted = 0;
        String curBinary = "";
        String curPid = "";
        boolean inProps = false;
        for (String raw : out.split("\n", -1)) {
            String line = raw.trim();
            if (line.startsWith("Sink Input #")) {
                if (curId != null && matches(curBinary, curPid, target)) {
                    found.add(new int[]{curId, curMuted});
                }
                curId = null;
                curMuted = 0;
                curBinary = "";
                curPid = "";
                inProps = false;
                try {
                    curId = Integer.parseInt(line.substring("Sink Input #".length()).trim());
                } catch (NumberFormatException ignored) {
                }
                continue;
            }
            if (curId == null) {
                continue;
            }
            if (line.startsWith("Mute:")) {
                curMuted = line.toLowerCase(Locale.ROOT).contains("yes") ? 1 : 0;
                continue;
            }
            if (line.contains("application.process.binary")) {
                curBinary = propValue(line);
                continue;
            }
            if (line.contains("application.process.id")) {
                curPid = propValue(line);
                continue;
            }
            if (line.startsWith("properties:")) {
                inProps = true;
            }
        }
        if (curId != null && matches(curBinary, curPid, target)) {
            found.add(new int[]{curId, curMuted});
        }
    }

    private static String propValue(String line) {
        int eq = line.indexOf('=');
        if (eq < 0) {
            return "";
        }
        String v = line.substring(eq + 1).trim();
        if (v.startsWith("\"") && v.endsWith("\"") && v.length() >= 2) {
            v = v.substring(1, v.length() - 1);
        }
        return v.trim();
    }

    private static boolean matches(String binary, String pid, String target) {
        if (target.isEmpty()) {
            return false;
        }
        if (target.chars().allMatch(Character::isDigit) && pid != null && pid.equals(target)) {
            return true;
        }
        String b = normalize(binary);
        if (b.isEmpty()) {
            return false;
        }
        return b.equals(target)
                || (target.length() >= 3 && (b.contains(target) || target.contains(b)));
    }

    private static String normalize(String process) {
        if (process == null) {
            return "";
        }
        String s = process.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith(".exe")) {
            s = s.substring(0, s.length() - 4);
        }
        return s.trim();
    }

    // =====================================================================
    // exec
    // =====================================================================

    private static String exec(long timeoutMs, String... cmd) {
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
            pb.environment().put("LC_MESSAGES", "C");
            pb.environment().put("LANGUAGE", "C");
            p = pb.start();
            try {
                p.getOutputStream().close();
            } catch (Throwable ignored) {
            }
            final Process proc = p;
            final ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
            Thread pump = new Thread(() -> {
                try (InputStream in = proc.getInputStream()) {
                    byte[] b = new byte[4096];
                    int n;
                    while ((n = in.read(b)) > 0) {
                        int remaining = (1 << 20) - outBuf.size();
                        if (remaining > 0) {
                            outBuf.write(b, 0, Math.min(n, remaining));
                        }
                    }
                } catch (Throwable ignored) {
                }
            }, "Kimiko-Vocal-Exec");
            pump.setDaemon(true);
            pump.start();
            if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                return null;
            }
            pump.join(500L);
            return p.exitValue() == 0 ? outBuf.toString(StandardCharsets.UTF_8) : null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (p != null) {
                try {
                    p.getInputStream().close();
                } catch (Throwable ignored) {
                }
                if (p.isAlive()) {
                    p.destroyForcibly();
                }
            }
        }
    }
}
