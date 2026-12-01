package rtx.kimiko.utils.media;

import recovery.privacy.NetworkPolicy;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Recode by ShadowTLS: pure-Java cross-platform radio engine.
 * The original OptMedia radio backend was stripped from this build, so
 * nativeRadioPlay() always returned false. This replacement decodes
 * MP3 streams via JLayer and AAC (ADTS) streams via JAAD, parses ICY
 * metadata (StreamTitle) and plays through javax.sound.sampled, so radio
 * works on both Windows and Linux without any native code.
 */
public final class JavaRadioPlayer {
    // states mirror rtx.kimiko.utils.media.Radio STATE_* constants
    public static final int STATE_IDLE = 0;
    public static final int STATE_CONNECTING = 1;
    public static final int STATE_BUFFERING = 2;
    public static final int STATE_PLAYING = 3;
    public static final int STATE_ERROR = 4;

    private static final Object LOCK = new Object();

    private static volatile Thread worker;
    private static volatile boolean stopFlag;
    private static volatile int state = STATE_IDLE;
    private static volatile String streamTitle = "";
    private static volatile String stationName = "";
    private static volatile String lastError = "";
    private static volatile float volume = 0.5f;
    private static volatile HttpURLConnection connection;
    private static volatile SourceDataLine line;
    private static volatile AudioFormat lineFormat;

    private JavaRadioPlayer() {
    }

    // =====================================================================
    // public control API (used by MediaNative)
    // =====================================================================

    public static boolean play(String url, float vol) {
        if (url == null || url.isBlank()) {
            return false;
        }
        final String target = url.trim();
        final URI uri;
        try {
            uri = URI.create(target);
            if (!NetworkPolicy.allowed(uri)) {
                return false;
            }
        } catch (Throwable t) {
            return false;
        }
        synchronized (LOCK) {
            stopLocked();
            volume = clamp(vol);
            stopFlag = false;
            state = STATE_CONNECTING;
            Thread t = new Thread(() -> run(target, uri), "Kimiko-Radio-Player");
            t.setDaemon(true);
            worker = t;
            t.start();
            return true;
        }
    }

    public static void stop() {
        synchronized (LOCK) {
            stopLocked();
        }
    }

    public static int state() {
        return state;
    }

    public static String streamTitle() {
        return streamTitle;
    }

    public static String stationName() {
        return stationName;
    }

    public static String errorText() {
        return lastError;
    }

    public static void setVolume(float vol) {
        volume = clamp(vol);
    }

    public static float getVolume() {
        return volume;
    }

    // =====================================================================
    // internals
    // =====================================================================

    private static float clamp(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    private static void stopLocked() {
        stopFlag = true;
        Thread t = worker;
        worker = null;
        HttpURLConnection conn = connection;
        connection = null;
        if (t != null) {
            t.interrupt();
        }
        if (conn != null) {
            try {
                conn.disconnect();
            } catch (Throwable ignored) {
            }
        }
        closeLine();
        state = STATE_IDLE;
        streamTitle = "";
        stationName = "";
        lastError = "";
    }

    private static void run(String url, URI uri) {
        HttpURLConnection conn = null;
        try {
            URLConnection raw = uri.toURL().openConnection();
            if (!(raw instanceof HttpURLConnection)) {
                throw new IOException("unsupported protocol");
            }
            conn = (HttpURLConnection) raw;
            connection = conn;
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Kimiko/1.5 (radio)");
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Icy-MetaData", "1");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code);
            }
            String type = str(conn.getContentType()).toLowerCase(Locale.ROOT);
            String icyName = conn.getHeaderField("icy-name");
            if (icyName != null && !icyName.isBlank()) {
                stationName = icyName.trim();
            }
            int metaInt = parseIntSafe(conn.getHeaderField("icy-metaint"));
            InputStream in = conn.getInputStream();
            if (metaInt > 0) {
                in = new IcyInputStream(in, metaInt);
            }
            in = new BufferedInputStream(in, 1 << 16);
            if (stopFlag) {
                return;
            }
            state = STATE_BUFFERING;

            boolean aac;
            if (type.contains("aac")) {
                aac = true;
            } else if (type.contains("mpeg") || type.contains("mp3")) {
                aac = false;
            } else {
                // unknown content type: sniff ADTS sync word
                PushbackInputStream pb = new PushbackInputStream(in, 4);
                int b0 = pb.read();
                int b1 = pb.read();
                if (b1 >= 0) {
                    pb.unread(b1);
                }
                if (b0 >= 0) {
                    pb.unread(b0);
                }
                in = new BufferedInputStream(pb, 1 << 16);
                aac = b0 == 0xFF && (b1 & 0xF0) == 0xF0;
            }
            if (aac) {
                playAac(in);
            } else {
                playMp3(in);
            }
            // clean return from a live stream means the station died
            if (!stopFlag) {
                fail("stream ended");
            }
        } catch (Throwable t) {
            if (!stopFlag) {
                fail(t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
            }
        } finally {
            if (connection == conn) {
                connection = null;
            }
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
            closeLine();
        }
    }

    private static void playMp3(InputStream in) throws Exception {
        javazoom.jl.decoder.Decoder decoder = new javazoom.jl.decoder.Decoder();
        javazoom.jl.decoder.Bitstream bitstream = new javazoom.jl.decoder.Bitstream(in);
        while (!stopFlag) {
            javazoom.jl.decoder.Header header = bitstream.readFrame();
            if (header == null) {
                throw new EOFException("stream ended");
            }
            try {
                javazoom.jl.decoder.Obuffer out = decoder.decodeFrame(header, bitstream);
                if (out instanceof javazoom.jl.decoder.SampleBuffer) {
                    javazoom.jl.decoder.SampleBuffer sb = (javazoom.jl.decoder.SampleBuffer) out;
                    int len = sb.getBufferLength();
                    if (len > 0) {
                        writeShorts(sb.getBuffer(), len,
                                decoder.getOutputFrequency(), decoder.getOutputChannels());
                    }
                }
            } catch (javazoom.jl.decoder.JavaLayerException ignored) {
                // bad frame: skip it, keep streaming
            } finally {
                bitstream.closeFrame();
            }
        }
    }

    private static void playAac(InputStream in) throws Exception {
        net.sourceforge.jaad.adts.ADTSDemultiplexer demux =
                new net.sourceforge.jaad.adts.ADTSDemultiplexer(in);
        net.sourceforge.jaad.SampleBuffer buffer = new net.sourceforge.jaad.SampleBuffer();
        net.sourceforge.jaad.aac.Decoder decoder = null;
        byte[] frame = null;
        int headerTries = 0;
        while (!stopFlag) {
            if (frame == null) {
                frame = demux.readNextFrame();
                if (frame == null) {
                    throw new EOFException("stream ended");
                }
            }
            if (decoder == null) {
                net.sourceforge.jaad.aac.AudioDecoderInfo info = demux.getDecoderInfo();
                if (info == null) {
                    frame = null;
                    if (++headerTries > 10) {
                        throw new IOException("no aac header found");
                    }
                    continue;
                }
                decoder = net.sourceforge.jaad.aac.Decoder.create(info);
            }
            try {
                decoder.decodeFrame(frame, buffer);
            } catch (Throwable ignored) {
                frame = null;
                continue;
            }
            frame = null;
            byte[] pcm = buffer.getData();
            if (pcm != null && pcm.length > 0) {
                writePcm(pcm, buffer.getSampleRate(), buffer.getChannels(),
                        buffer.getBitsPerSample(), buffer.isBigEndian());
                if (state != STATE_PLAYING) {
                    state = STATE_PLAYING;
                }
            }
        }
    }

    // =====================================================================
    // audio output
    // =====================================================================

    private static void writeShorts(short[] samples, int len, int frequency, int channels) {
        if (len <= 0 || frequency <= 0 || channels <= 0) {
            return;
        }
        try {
            ensureLine(frequency, 16, channels, false);
        } catch (Throwable t) {
            throw new IllegalStateException("audio line unavailable", t);
        }
        float g = volume;
        byte[] bytes = new byte[len * 2];
        for (int i = 0; i < len; i++) {
            int s = Math.round(samples[i] * g);
            if (s > Short.MAX_VALUE) {
                s = Short.MAX_VALUE;
            } else if (s < Short.MIN_VALUE) {
                s = Short.MIN_VALUE;
            }
            bytes[i << 1] = (byte) s;
            bytes[(i << 1) + 1] = (byte) (s >> 8);
        }
        SourceDataLine l = line;
        if (l != null) {
            l.write(bytes, 0, bytes.length);
            if (state != STATE_PLAYING) {
                state = STATE_PLAYING;
            }
        }
    }

    private static void writePcm(byte[] pcm, int frequency, int channels, int bits, boolean bigEndian) {
        if (pcm == null || pcm.length == 0 || frequency <= 0 || channels <= 0 || bits <= 0) {
            return;
        }
        try {
            ensureLine(frequency, bits, channels, bigEndian);
        } catch (Throwable t) {
            throw new IllegalStateException("audio line unavailable", t);
        }
        float g = volume;
        if (bits == 16 && g < 0.999f) {
            for (int i = 0; i + 1 < pcm.length; i += 2) {
                int s = (short) (bigEndian
                        ? ((pcm[i] & 0xFF) << 8) | (pcm[i + 1] & 0xFF)
                        : ((pcm[i + 1] & 0xFF) << 8) | (pcm[i] & 0xFF));
                s = Math.round(s * g);
                if (s > Short.MAX_VALUE) {
                    s = Short.MAX_VALUE;
                } else if (s < Short.MIN_VALUE) {
                    s = Short.MIN_VALUE;
                }
                if (bigEndian) {
                    pcm[i] = (byte) (s >> 8);
                    pcm[i + 1] = (byte) s;
                } else {
                    pcm[i] = (byte) s;
                    pcm[i + 1] = (byte) (s >> 8);
                }
            }
        }
        SourceDataLine l = line;
        if (l != null) {
            l.write(pcm, 0, pcm.length);
        }
    }

    private static void ensureLine(float frequency, int bits, int channels, boolean bigEndian) {
        if (frequency <= 0 || bits <= 0 || channels <= 0) {
            throw new IllegalArgumentException("bad audio format");
        }
        AudioFormat format = new AudioFormat(frequency, bits, channels, true, bigEndian);
        SourceDataLine current = line;
        if (current != null && lineFormat != null && lineFormat.matches(format)) {
            return;
        }
        synchronized (JavaRadioPlayer.class) {
            current = line;
            if (current != null && lineFormat != null && lineFormat.matches(format)) {
                return;
            }
            closeLine();
            try {
                SourceDataLine l = AudioSystem.getSourceDataLine(format);
                int bufferBytes = (int) Math.min(1L << 18,
                        Math.max(8192L, (long) frequency * channels * (bits / 8) * 2L));
                l.open(format, bufferBytes);
                l.start();
                line = l;
                lineFormat = format;
            } catch (LineUnavailableException e) {
                throw new IllegalStateException("no audio output", e);
            }
        }
    }

    private static void closeLine() {
        synchronized (JavaRadioPlayer.class) {
            SourceDataLine l = line;
            line = null;
            lineFormat = null;
            if (l != null) {
                try {
                    l.stop();
                    l.flush();
                } catch (Throwable ignored) {
                }
                try {
                    l.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void fail(String message) {
        lastError = message == null ? "unknown error" : message;
        state = STATE_ERROR;
        MediaLog.note("radio", "error: " + lastError);
    }

    private static String str(String s) {
        return s == null ? "" : s;
    }

    private static int parseIntSafe(String s) {
        if (s == null || s.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable ignored) {
            return 0;
        }
    }

    // =====================================================================
    // ICY metadata stream filter
    // =====================================================================

    /**
     * Strips ICY metadata frames (StreamTitle etc.) from an icecast/shoutcast
     * stream so decoders only ever see raw audio frames.
     */
    private static final class IcyInputStream extends FilterInputStream {
        private final int metaInt;
        private long untilMeta;
        private byte[] metaBuf = new byte[4096];

        IcyInputStream(InputStream in, int metaInt) {
            super(in);
            this.metaInt = metaInt;
            this.untilMeta = metaInt;
        }

        @Override
        public int read() throws IOException {
            while (untilMeta <= 0) {
                readMetadata();
            }
            int b = in.read();
            if (b >= 0) {
                untilMeta--;
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (len <= 0) {
                return 0;
            }
            while (untilMeta <= 0) {
                readMetadata();
            }
            int n = in.read(b, off, (int) Math.min(len, untilMeta));
            if (n > 0) {
                untilMeta -= n;
            }
            return n;
        }

        @Override
        public int available() throws IOException {
            return (int) Math.min(in.available(), Math.max(0L, untilMeta));
        }

        private void readMetadata() throws IOException {
            int lenByte = in.read();
            if (lenByte < 0) {
                throw new EOFException("stream ended");
            }
            int blocks = lenByte & 0xFF;
            if (blocks > 0) {
                int total = blocks * 16;
                if (metaBuf.length < total) {
                    metaBuf = new byte[total];
                }
                int off = 0;
                while (off < total) {
                    int n = in.read(metaBuf, off, total - off);
                    if (n < 0) {
                        throw new EOFException("stream ended");
                    }
                    off += n;
                }
                String meta = new String(metaBuf, 0, total, StandardCharsets.ISO_8859_1);
                int i = meta.indexOf("StreamTitle='");
                if (i >= 0) {
                    StringBuilder title = new StringBuilder();
                    int k = i + 13;
                    while (k < meta.length()) {
                        char c = meta.charAt(k);
                        if (c == '\'') {
                            break;
                        }
                        if (c == '\\' && k + 1 < meta.length() && meta.charAt(k + 1) == '\'') {
                            title.append('\'');
                            k += 2;
                            continue;
                        }
                        title.append(c);
                        k++;
                    }
                    String t = decodeIcyCharset(title.toString()).trim();
                    if (!t.isEmpty()) {
                        streamTitle = t;
                    }
                }
            }
            untilMeta = metaInt;
        }

        /**
         * ICY metadata is nominally ISO-8859-1, but Russian stations send
         * UTF-8 or windows-1251 track titles. The raw bytes survive the
         * ISO-8859-1 decode, so re-decode heuristically.
         */
        private static String decodeIcyCharset(String s) {
            if (s.isEmpty()) {
                return s;
            }
            boolean hasHigh = false;
            for (int i = 0; i < s.length(); i++) {
                if (s.charAt(i) > 0x7F) {
                    hasHigh = true;
                    break;
                }
            }
            if (!hasHigh) {
                return s; // pure ASCII
            }
            byte[] raw = s.getBytes(StandardCharsets.ISO_8859_1);
            // strict UTF-8 re-decode
            try {
                java.nio.charset.CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder();
                String utf8 = decoder.decode(java.nio.ByteBuffer.wrap(raw)).toString();
                boolean nonLatin = false;
                for (int i = 0; i < utf8.length(); i++) {
                    char c = utf8.charAt(i);
                    if (c >= 0x400 && c <= 0x4FF) { // Cyrillic
                        nonLatin = true;
                        break;
                    }
                }
                if (nonLatin) {
                    return utf8;
                }
            } catch (java.nio.charset.CharacterCodingException ignored) {
            }
            // windows-1251 fallback (Cyrillic block 0xC0..0xFF in single bytes)
            try {
                String cp1251 = new String(raw, Charset.forName("windows-1251"));
                for (int i = 0; i < cp1251.length(); i++) {
                    char c = cp1251.charAt(i);
                    if (c >= 0x400 && c <= 0x4FF) {
                        return cp1251;
                    }
                }
            } catch (Throwable ignored) {
            }
            return s;
        }
    }
}
