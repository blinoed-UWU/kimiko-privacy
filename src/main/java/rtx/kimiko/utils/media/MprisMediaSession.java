package rtx.kimiko.utils.media;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import recovery.privacy.NetworkPolicy;

/**
 * Recode by ShadowTLS: MPRIS media session support for Linux.
 * Windows uses the bundled OptMedia.dll (SMTC), but on Linux the original
 * build had no media source at all, so lyrics / media HUD never worked.
 * This class polls the MPRIS D-Bus interface (via playerctl, falling back
 * to raw dbus-send) so any Linux player (Spotify, VLC, browsers, mpv...)
 * becomes the media source. Position is extrapolated between polls so the
 * lyrics clock stays smooth.
 */
public final class MprisMediaSession {

    public static final class Track {
        public final String title;
        public final String artist;
        public final String album;
        public final String source;   // player name / bus suffix
        public final String artUrl;
        public final String trackId;
        public final long durationMs;
        public final long positionMs;
        public final boolean playing;

        Track(String title, String artist, String album, String source,
              String artUrl, String trackId, long durationMs, long positionMs, boolean playing) {
            this.title = title == null ? "" : title;
            this.artist = artist == null ? "" : artist;
            this.album = album == null ? "" : album;
            this.source = source == null ? "" : source;
            this.artUrl = artUrl == null ? "" : artUrl;
            this.trackId = trackId == null ? "" : trackId;
            this.durationMs = Math.max(0L, durationMs);
            this.positionMs = Math.max(0L, positionMs);
            this.playing = playing;
        }

        public boolean isEmpty() {
            return title.isBlank() && artist.isBlank();
        }
    }

    private static final Pattern LINE_STRING_KEY = Pattern.compile("^\\s*string\\s+\"(.*)\"\\s*$");
    private static final Pattern LINE_STRING_VAL = Pattern.compile("^\\s*variant\\s+string\\s+\"(.*)\"\\s*$");
    // Recode by ShadowTLS: Spotify отдаёт mpris:length / Position как uint64,
    // другие плееры — как int64; ловим оба варианта.
    private static final Pattern LINE_INT_VAL = Pattern.compile("^\\s*variant\\s+(?:u)?int64\\s+(-?\\d+)\\s*$");
    private static final Pattern LINE_OBJ_VAL = Pattern.compile("^\\s*variant\\s+objectpath\\s+\"(.*)\"\\s*$");
    private static final HttpClient ART_HTTP = NetworkPolicy.redirects(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)),
            HttpClient.Redirect.NORMAL
    ).build();

    private static volatile boolean detected;
    private static volatile String backend; // "playerctl" | "dbus" | null
    private static volatile String player;  // org.mpris.MediaPlayer2.* bus name (dbus mode)
    private static volatile Track lastTrack;
    private static volatile long lastTrackStamp;
    private static volatile long lastPollMs;

    private MprisMediaSession() {
    }

    // =====================================================================
    // capability detection
    // =====================================================================

    public static boolean isSupported() {
        if (!detected) {
            detect();
        }
        return backend != null;
    }

    private static synchronized void detect() {
        if (detected) {
            return;
        }
        detected = true;
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (!os.contains("linux")) {
            return;
        }
        if (exec(3000, "playerctl", "--version") != null) {
            backend = "playerctl";
            return;
        }
        // Recode by ShadowTLS: раньше проверяли "dbus-send --version", но эта
        // команда на многих системах (в т.ч. Arch/Ubuntu dbus 1.12+) выходит
        // с кодом 1, из-за чего exec() возвращал null и медиа-источник на Linux
        // считался "недоступным" — лирики не работали вовсе. Проверяем реальным
        // запросом ListNames к сессионной шине.
        if (sessionBusAvailable() && exec(3000, "dbus-send", "--session", "--print-reply",
                "--dest=org.freedesktop.DBus", "/org/freedesktop/DBus",
                "org.freedesktop.DBus.ListNames") != null) {
            backend = "dbus";
        }
    }

    private static boolean sessionBusAvailable() {
        String addr = System.getenv("DBUS_SESSION_BUS_ADDRESS");
        if (addr != null && !addr.isBlank()) {
            return true;
        }
        String xdg = System.getenv("XDG_RUNTIME_DIR");
        return xdg != null && !xdg.isBlank() && Files.exists(Path.of(xdg, "bus"));
    }

    public static void reset() {
        lastTrack = null;
        lastPollMs = 0L;
        lastTrackStamp = 0L;
    }

    // =====================================================================
    // polling
    // =====================================================================

    public static Track poll() {
        if (!isSupported()) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (now - lastPollMs < 400L) {
            return lastTrack;
        }
        lastPollMs = now;
        Track t = "playerctl".equals(backend) ? pollPlayerctl() : pollDbus();
        lastTrack = t;
        lastTrackStamp = System.currentTimeMillis();
        return t;
    }

    /**
     * Smooth position: extrapolated from the last poll while playing.
     */
    public static long positionMs() {
        Track t = lastTrack;
        if (t == null) {
            return 0L;
        }
        long p = t.positionMs;
        if (t.playing) {
            p += System.currentTimeMillis() - lastTrackStamp;
        }
        if (t.durationMs > 0L) {
            p = Math.min(p, t.durationMs);
        }
        return Math.max(0L, p);
    }

    private static Track pollPlayerctl() {
        String fmt = "{{status}}\n{{position}}\n{{duration}}\n{{title}}\n{{artist}}\n{{album}}"
                + "\n{{playerName}}\n{{mpris:trackid}}\n{{mpris:artUrl}}";
        String out = exec(2500, "playerctl", "metadata", "--format", fmt);
        if (out == null) {
            return null;
        }
        String[] lines = out.split("\n", -1);
        if (lines.length < 9) {
            return null;
        }
        String status = lines[0].trim();
        if (status.isEmpty() || status.toLowerCase(Locale.ROOT).startsWith("no ")) {
            return null;
        }
        String title = lines[3].trim();
        if (title.isEmpty()) {
            return null;
        }
        boolean playing = status.equalsIgnoreCase("Playing");
        long pos = parseTimeToMs(lines[1]);
        long dur = parseTimeToMs(lines[2]);
        return new Track(title, lines[4].trim(), lines[5].trim(), lines[6].trim(),
                lines[8].trim(), lines[7].trim(), dur, pos, playing);
    }

    private static Track pollDbus() {
        String p = player;
        if (p == null) {
            p = pickPlayer();
            player = p;
            if (p == null) {
                return null;
            }
        }
        String out = exec(2500, "dbus-send", "--session", "--print-reply",
                "--dest=" + p, "/org/mpris/MediaPlayer2",
                "org.freedesktop.DBus.Properties.GetAll",
                "string:org.mpris.MediaPlayer2.Player");
        if (out == null) {
            player = null; // player vanished, relist next poll
            return null;
        }
        return parseDbusReply(out, p);
    }

    private static String pickPlayer() {
        String out = exec(2500, "dbus-send", "--session", "--print-reply",
                "--dest=org.freedesktop.DBus", "/org/freedesktop/DBus",
                "org.freedesktop.DBus.ListNames");
        if (out == null) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (String line : out.split("\n", -1)) {
            Matcher m = LINE_STRING_KEY.matcher(line);
            if (m.find()) {
                String v = m.group(1);
                if (v.startsWith("org.mpris.MediaPlayer2.")) {
                    names.add(v);
                }
            }
        }
        return names.isEmpty() ? null : names.get(0);
    }

    /**
     * Parses the (line-oriented) output of
     * dbus-send --print-reply ... Properties.GetAll string:org.mpris.MediaPlayer2.Player
     */
    private static Track parseDbusReply(String reply, String busName) {
        String title = null;
        String album = null;
        String artUrl = null;
        String trackId = null;
        String status = null;
        Long positionUs = null;
        Long durationUs = null;
        List<String> artists = new ArrayList<>();

        String topKey = null;
        String metaKey = null;
        boolean inMetadata = false;
        int metaArrays = 0;
        boolean inArtist = false;

        for (String raw : reply.split("\n", -1)) {
            String line = raw.trim();
            if (line.contains("dict entry(")) {
                if (!inMetadata) {
                    topKey = null;
                }
                metaKey = null;
                inArtist = false;
                continue;
            }
            if (line.equals("]") || line.equals("] )")) {
                if (inMetadata && metaArrays > 1) {
                    metaArrays--;
                    inArtist = false;
                } else if (inMetadata) {
                    // Recode by ShadowTLS: закрывающая скобка самого массива
                    // Metadata — выходим из него, иначе топ-уровневые свойства
                    // (Position и т.п.) продолжали парситься как метаданные
                    // и позиция трека никогда не считывалась.
                    inMetadata = false;
                    metaArrays = 0;
                    metaKey = null;
                    inArtist = false;
                }
                continue;
            }
            if (line.equals("array [") || line.equals("variant array [") || line.endsWith("array [")) {
                if (inMetadata) {
                    metaArrays++;
                    inArtist = metaKey != null && metaKey.equals("xesam:artist");
                } else if (topKey != null && topKey.equals("Metadata")) {
                    // Recode by ShadowTLS: вход в блок Metadata никуда не выставлялся
                    // (inMetadata всегда оставался false), поэтому title/artist/length
                    // никогда не парсились и pollDbus() возвращал null для любого плеера.
                    inMetadata = true;
                    metaArrays = 1;
                    inArtist = false;
                }
                continue;
            }
            Matcher strVal = LINE_STRING_VAL.matcher(line);
            if (strVal.find()) {
                String v = strVal.group(1);
                if (inMetadata) {
                    if (metaKey != null) {
                        switch (metaKey) {
                            case "xesam:title" -> title = v;
                            case "xesam:album" -> album = v;
                            case "mpris:artUrl" -> artUrl = v;
                            // Recode by ShadowTLS: Spotify шлёт mpris:trackid строкой,
                            // а не objectpath (как VLC/mpv) — ловим оба варианта.
                            case "mpris:trackid" -> trackId = v;
                        }
                    }
                } else if (topKey != null && topKey.equals("PlaybackStatus")) {
                    status = v;
                }
                continue;
            }
            Matcher intVal = LINE_INT_VAL.matcher(line);
            if (intVal.find()) {
                try {
                    long v = Long.parseLong(intVal.group(1));
                    if (inMetadata) {
                        if (metaKey != null && metaKey.equals("mpris:length")) {
                            durationUs = v;
                        }
                    } else if (topKey != null && topKey.equals("Position")) {
                        positionUs = v;
                    }
                } catch (NumberFormatException ignored) {
                }
                continue;
            }
            Matcher objVal = LINE_OBJ_VAL.matcher(line);
            if (objVal.find()) {
                if (inMetadata && metaKey != null && metaKey.equals("mpris:trackid")) {
                    trackId = objVal.group(1);
                }
                continue;
            }
            Matcher plainKey = LINE_STRING_KEY.matcher(line);
            if (plainKey.find()) {
                String v = plainKey.group(1);
                if (inMetadata) {
                    if (inArtist) {
                        artists.add(v);
                    } else {
                        metaKey = v;
                        inArtist = false;
                    }
                } else {
                    topKey = v;
                }
            }
        }

        if (title == null || title.isBlank()) {
            return null;
        }
        boolean playing = status != null && status.equalsIgnoreCase("Playing");
        long pos = positionUs == null ? 0L : positionUs / 1000L;
        long dur = durationUs == null ? 0L : durationUs / 1000L;
        String artist = String.join(", ", artists);
        String prefix = "org.mpris.MediaPlayer2.";
        String source = busName != null && busName.startsWith(prefix)
                ? busName.substring(prefix.length())
                : (busName == null ? "" : busName);
        return new Track(title, artist, album, source, artUrl, trackId, dur, pos, playing);
    }

    // =====================================================================
    // transport controls
    // =====================================================================

    public static boolean play() {
        return control("Play", "play");
    }

    public static boolean pause() {
        return control("Pause", "pause");
    }

    public static boolean playPause() {
        return control("PlayPause", "play-pause");
    }

    public static boolean next() {
        return control("Next", "next");
    }

    public static boolean previous() {
        return control("Previous", "previous");
    }

    public static boolean seekTo(long ms) {
        if (!isSupported()) {
            return false;
        }
        ms = Math.max(0L, ms);
        if ("playerctl".equals(backend)) {
            return exec(2500, "playerctl", "position", String.format(Locale.ROOT, "%.3f", ms / 1000.0)) != null;
        }
        Track t = lastTrack;
        String p = player;
        if (p == null || t == null || t.trackId.isBlank()) {
            return false;
        }
        return exec(2500, "dbus-send", "--session", "--print-reply", "--dest=" + p,
                "/org/mpris/MediaPlayer2", "org.mpris.MediaPlayer2.Player.SetPosition",
                "objpath:" + t.trackId, "int64:" + (ms * 1000L)) != null;
    }

    public static boolean seekBy(long deltaMs) {
        if (!isSupported()) {
            return false;
        }
        if ("playerctl".equals(backend)) {
            String offset = String.format(Locale.ROOT, "%.3f", Math.abs(deltaMs) / 1000.0)
                    + (deltaMs >= 0 ? "+" : "-");
            return exec(2500, "playerctl", "position", offset) != null;
        }
        String p = player;
        if (p == null) {
            return false;
        }
        return exec(2500, "dbus-send", "--session", "--print-reply", "--dest=" + p,
                "/org/mpris/MediaPlayer2", "org.mpris.MediaPlayer2.Player.Seek",
                "int64:" + (deltaMs * 1000L)) != null;
    }

    private static boolean control(String dbusMethod, String playerctlArg) {
        if (!isSupported()) {
            return false;
        }
        if ("playerctl".equals(backend)) {
            return exec(2500, "playerctl", playerctlArg) != null;
        }
        String p = player;
        if (p == null) {
            return false;
        }
        return exec(2500, "dbus-send", "--session", "--print-reply", "--dest=" + p,
                "/org/mpris/MediaPlayer2", "org.mpris.MediaPlayer2.Player." + dbusMethod) != null;
    }

    // =====================================================================
    // album art
    // =====================================================================

    public static byte[] loadArt(Track t) {
        if (t == null || t.artUrl == null || t.artUrl.isBlank()) {
            return null;
        }
        String url = t.artUrl.trim();
        try {
            if (url.startsWith("file://")) {
                URI uri = URI.create(url);
                Path path = uri.getQuery() == null && uri.getFragment() == null
                        ? Path.of(uri)
                        : Path.of(uri.getPath());
                if (Files.isRegularFile(path) && Files.size(path) <= 4L << 20) {
                    return Files.readAllBytes(path);
                }
                return null;
            }
            if (url.startsWith("http://") || url.startsWith("https://")) {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(4))
                        .GET()
                        .build();
                HttpResponse<byte[]> resp = NetworkPolicy.send(ART_HTTP, request, HttpResponse.BodyHandlers.ofByteArray());
                if (resp.statusCode() == 200) {
                    byte[] body = resp.body();
                    if (body != null && body.length > 0 && body.length <= 4L << 20) {
                        return body;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    // =====================================================================
    // process helpers
    // =====================================================================

    private static String exec(int timeoutMs, String... cmd) {
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            p = pb.start();
            try {
                p.getOutputStream().close();
            } catch (Throwable ignored) {
            }
            final Process proc = p;
            final ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
            Thread outReader = new Thread(() -> {
                try (InputStream in = proc.getInputStream()) {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        int remaining = (1 << 20) - outBuf.size();
                        if (remaining > 0) {
                            outBuf.write(buf, 0, Math.min(n, remaining));
                        }
                    }
                } catch (Throwable ignored) {
                }
            }, "kimiko-mpris-stdout");
            outReader.setDaemon(true);
            outReader.start();
            if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                return null;
            }
            outReader.join(500L);
            if (p.exitValue() != 0) {
                return null;
            }
            return outBuf.toString(StandardCharsets.UTF_8);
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

    /**
     * playerctl prints positions/durations either in seconds or in
     * microseconds depending on version; disambiguate by magnitude.
     */
    private static long parseTimeToMs(String raw) {
        if (raw == null) {
            return 0L;
        }
        String s = raw.trim();
        if (s.isEmpty() || !s.matches("-?\\d+(\\.\\d+)?")) {
            return 0L;
        }
        try {
            double v = Double.parseDouble(s);
            if (!Double.isFinite(v) || v <= 0.0) {
                return 0L;
            }
            if (s.contains(".")) {
                return (long) (v * 1000.0); // fractional seconds -> ms
            }
            if (v > 10000.0) {
                return (long) (v / 1000.0); // microseconds -> ms
            }
            return (long) (v * 1000.0); // seconds -> ms
        } catch (Throwable ignored) {
            return 0L;
        }
    }
}
