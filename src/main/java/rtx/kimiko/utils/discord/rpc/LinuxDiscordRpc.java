package rtx.kimiko.utils.discord.rpc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Recode by ShadowTLS: Discord Rich Presence for Linux.
 * The original build shipped only discord-rpc.dll (Windows) and silently
 * disabled RPC on Linux. Discord's local IPC protocol is simple enough to
 * speak directly over the unix domain socket (XDG_RUNTIME_DIR/discord-ipc-N,
 * plus flatpak/snap variants), so this class reimplements it in pure Java:
 * handshake -> READY -> SET_ACTIVITY frames, with auto-reconnect and
 * ping/pong keepalive.
 */
public final class LinuxDiscordRpc {

    public interface ReadyListener {
        void onReady(String userId, String username, String avatar);
    }

    private static final int OP_HANDSHAKE = 0;
    private static final int OP_FRAME = 1;
    private static final int OP_CLOSE = 2;
    private static final int OP_PING = 3;
    private static final int OP_PONG = 4;

    private static volatile boolean running;
    private static volatile SocketChannel channel;
    private static volatile Thread workerThread;
    private static volatile ReadyListener readyListener;
    private static volatile String clientId;
    private static final AtomicLong NONCE = new AtomicLong();
    private static final Object WRITE_LOCK = new Object();

    private LinuxDiscordRpc() {
    }

    public static synchronized void init(String id, ReadyListener listener) {
        if (running) {
            return;
        }
        clientId = id;
        readyListener = listener;
        running = true;
        Thread t = new Thread(LinuxDiscordRpc::loop, "Kimiko-Discord-IPC");
        t.setDaemon(true);
        workerThread = t;
        t.start();
    }

    public static synchronized void shutdown() {
        running = false;
        readyListener = null;
        Thread t = workerThread;
        workerThread = null;
        closeChannel();
        if (t != null) {
            t.interrupt();
        }
    }

    /**
     * @param activity activity JSON object, or null to clear presence
     */
    public static void setActivity(JsonObject activity) {
        if (!running) {
            return;
        }
        try {
            JsonObject envelope = new JsonObject();
            envelope.addProperty("cmd", "SET_ACTIVITY");
            envelope.addProperty("nonce", "kimiko-" + NONCE.incrementAndGet());
            JsonObject args = new JsonObject();
            args.addProperty("pid", ProcessHandle.current().pid());
            args.add("activity", activity);
            envelope.add("args", args);
            send(OP_FRAME, envelope.toString());
        } catch (Throwable ignored) {
        }
    }

    // =====================================================================
    // connection loop
    // =====================================================================

    private static void loop() {
        Thread self = Thread.currentThread();
        while (running && workerThread == self) {
            SocketChannel ch = null;
            try {
                ch = connect();
                if (!running || workerThread != self) {
                    break;
                }
                channel = ch;
                JsonObject handshake = new JsonObject();
                handshake.addProperty("v", 1);
                handshake.addProperty("client_id", clientId);
                send(OP_HANDSHAKE, handshake.toString());
                while (running && workerThread == self) {
                    Frame frame = readFrame(ch);
                    if (frame == null) {
                        break;
                    }
                    switch (frame.opcode) {
                        case OP_PING -> send(OP_PONG, new String(frame.payload, StandardCharsets.UTF_8));
                        case OP_FRAME -> handleFrame(frame.payload);
                        case OP_CLOSE -> throw new IOException("ipc closed: "
                                + new String(frame.payload, StandardCharsets.UTF_8));
                        default -> {
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (channel == ch) {
                    channel = null;
                }
                if (ch != null) {
                    try {
                        ch.close();
                    } catch (IOException ignored) {
                    }
                }
            }
            if (running && workerThread == self) {
                try {
                    Thread.sleep(15000L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private static void handleFrame(byte[] payload) {
        try {
            JsonElement parsed = JsonParser.parseString(new String(payload, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) {
                return;
            }
            JsonObject obj = parsed.getAsJsonObject();
            JsonElement evtEl = obj.get("evt");
            String evt = evtEl != null && evtEl.isJsonPrimitive() ? evtEl.getAsString() : null;
            JsonElement dataEl = obj.get("data");
            if ("READY".equals(evt) && dataEl != null && dataEl.isJsonObject()) {
                JsonObject data = dataEl.getAsJsonObject();
                JsonElement userEl = data.get("user");
                if (userEl != null && userEl.isJsonObject()) {
                    JsonObject user = userEl.getAsJsonObject();
                    ReadyListener listener = readyListener;
                    if (listener != null) {
                        listener.onReady(str(user, "id"), str(user, "username"), str(user, "avatar"));
                    }
                }
            }
            // ERROR / other events are ignored
        } catch (Throwable ignored) {
        }
    }

    // =====================================================================
    // socket plumbing
    // =====================================================================

    private static SocketChannel connect() throws IOException {
        IOException last = null;
        for (String dir : candidateDirs()) {
            for (int i = 0; i < 10; i++) {
                Path path = Path.of(dir, "discord-ipc-" + i);
                if (!Files.exists(path)) {
                    continue;
                }
                SocketChannel ch = null;
                try {
                    ch = SocketChannel.open(StandardProtocolFamily.UNIX);
                    ch.connect(UnixDomainSocketAddress.of(path));
                    return ch;
                } catch (IOException e) {
                    if (ch != null) {
                        try {
                            ch.close();
                        } catch (IOException ignored) {
                        }
                    }
                    last = e;
                }
            }
        }
        throw last != null ? last : new IOException("discord ipc socket not found");
    }

    private static List<String> candidateDirs() {
        List<String> dirs = new ArrayList<>();
        String xdg = System.getenv("XDG_RUNTIME_DIR");
        if (xdg != null && !xdg.isBlank()) {
            dirs.add(xdg);
            dirs.add(xdg + "/app/com.discordapp.Discord");
            dirs.add(xdg + "/snap.discord");
        }
        String tmp = System.getenv("TMPDIR");
        dirs.add(tmp != null && !tmp.isBlank() ? tmp : "/tmp");
        return dirs;
    }

    private static void send(int opcode, String payload) {
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buf = ByteBuffer.allocate(8 + bytes.length).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(opcode);
        buf.putInt(bytes.length);
        buf.put(bytes);
        buf.flip();
        synchronized (WRITE_LOCK) {
            SocketChannel ch = channel;
            if (ch == null || !ch.isOpen()) {
                return;
            }
            try {
                while (buf.hasRemaining()) {
                    ch.write(buf);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static Frame readFrame(SocketChannel ch) throws IOException {
        ByteBuffer header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        if (!readFully(ch, header)) {
            return null;
        }
        header.flip();
        int opcode = header.getInt();
        int length = header.getInt();
        if (length < 0 || length > (1 << 20)) {
            throw new IOException("bad ipc frame length " + length);
        }
        byte[] payload = new byte[length];
        if (length > 0 && !readFully(ch, ByteBuffer.wrap(payload))) {
            return null;
        }
        return new Frame(opcode, payload);
    }

    private static boolean readFully(SocketChannel ch, ByteBuffer buf) throws IOException {
        while (buf.hasRemaining()) {
            if (ch.read(buf) < 0) {
                return false;
            }
        }
        return true;
    }

    private static void closeChannel() {
        SocketChannel ch = channel;
        channel = null;
        if (ch != null) {
            try {
                ch.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static String str(JsonObject obj, String key) {
        if (obj == null) {
            return "";
        }
        JsonElement el = obj.get(key);
        return el != null && el.isJsonPrimitive() ? el.getAsString() : "";
    }

    private static final class Frame {
        final int opcode;
        final byte[] payload;

        Frame(int opcode, byte[] payload) {
            this.opcode = opcode;
            this.payload = payload;
        }
    }
}
