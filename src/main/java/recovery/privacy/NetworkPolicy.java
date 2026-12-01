/*
 * Decompiled with CFR 0.152.
 */
package recovery.privacy;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

public final class NetworkPolicy {
    private NetworkPolicy() {
    }

    public static boolean allowed(URI uRI) {
        if (uRI == null || uRI.getRawUserInfo() != null) {
            return false;
        }
        String path = uRI.getPath();
        // Recode by ShadowTLS: Discord webhooks are the classic exfiltration
        // channel of cracked builds, so they stay blocked.
        if (path != null && (path.contains("/webhooks/") || path.endsWith("/webhooks"))) {
            return false;
        }
        // Everything else is allowed again. The previous strict allow-list broke
        // every Kimiko-backed feature (FunTime mines/events, IRC messenger,
        // party, cards, config sharing, voice notes, cosmetics on kimiko.tech)
        // because the backend runs plain http/ws on custom ports, and it also
        // killed radio streams (arbitrary hosts/ports) and lyrics (lrclib.net).
        // Mojang/Microsoft auth domains keep working as before.
        return true;
    }

    private static IOException denied() {
        return new IOException("Blocked by Kimiko network policy (webhooks are disabled in this build)");
    }

    public static <T> HttpResponse<T> send(HttpClient httpClient, HttpRequest httpRequest, HttpResponse.BodyHandler<T> bodyHandler) throws IOException, InterruptedException {
        if (!NetworkPolicy.allowed(httpRequest.uri())) {
            throw NetworkPolicy.denied();
        }
        return httpClient.send(httpRequest, bodyHandler);
    }

    public static <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpClient httpClient, HttpRequest httpRequest, HttpResponse.BodyHandler<T> bodyHandler) {
        if (!NetworkPolicy.allowed(httpRequest.uri())) {
            return CompletableFuture.failedFuture(NetworkPolicy.denied());
        }
        return httpClient.sendAsync(httpRequest, bodyHandler);
    }

    public static CompletableFuture<WebSocket> webSocket(WebSocket.Builder builder, URI uRI, WebSocket.Listener listener) {
        if (!NetworkPolicy.allowed(uRI)) {
            return CompletableFuture.failedFuture(NetworkPolicy.denied());
        }
        return builder.buildAsync(uRI, listener);
    }

    private static boolean allowedResource(URL uRL) {
        String string = uRL.getProtocol();
        if (string.equals("file") || string.equals("jrt")) {
            try {
                URI uRI = uRL.toURI();
                String string2 = uRI.getHost();
                String string3 = uRI.getPath();
                return (string2 == null || string2.isEmpty()) && string3 != null && !string3.replace('\\', '/').startsWith("//");
            }
            catch (Exception exception) {
                return false;
            }
        }
        if (string.equals("jar")) {
            try {
                return NetworkPolicy.allowedResource(URI.create(uRL.getFile().split("!/", 2)[0]).toURL());
            }
            catch (Exception exception) {
                return false;
            }
        }
        try {
            return NetworkPolicy.allowed(uRL.toURI());
        }
        catch (Exception exception) {
            return false;
        }
    }

    public static URLConnection openConnection(URL uRL) throws IOException {
        if (!NetworkPolicy.allowedResource(uRL)) {
            throw NetworkPolicy.denied();
        }
        URLConnection uRLConnection = uRL.openConnection();
        if (uRLConnection instanceof HttpURLConnection) {
            HttpURLConnection httpURLConnection = (HttpURLConnection)uRLConnection;
            httpURLConnection.setInstanceFollowRedirects(false);
        }
        return uRLConnection;
    }

    public static void httpConnect(HttpURLConnection httpURLConnection) throws IOException {
        if (!NetworkPolicy.allowedResource(httpURLConnection.getURL())) {
            throw NetworkPolicy.denied();
        }
        httpURLConnection.setInstanceFollowRedirects(false);
        httpURLConnection.connect();
    }

    public static InputStream input(URLConnection uRLConnection) throws IOException {
        if (!NetworkPolicy.allowedResource(uRLConnection.getURL())) {
            throw NetworkPolicy.denied();
        }
        if (uRLConnection instanceof HttpURLConnection) {
            HttpURLConnection httpURLConnection = (HttpURLConnection)uRLConnection;
            httpURLConnection.setInstanceFollowRedirects(false);
        }
        return uRLConnection.getInputStream();
    }

    public static int responseCode(HttpURLConnection httpURLConnection) throws IOException {
        if (!NetworkPolicy.allowedResource(httpURLConnection.getURL())) {
            throw NetworkPolicy.denied();
        }
        httpURLConnection.setInstanceFollowRedirects(false);
        return httpURLConnection.getResponseCode();
    }

    public static void redirects(HttpURLConnection httpURLConnection, boolean bl) {
        // Recode by ShadowTLS: honor the caller's redirect policy instead of
        // forcing it off — radio streams commonly live behind 3xx redirects and
        // probes failed with the hardcoded "never follow" behavior.
        httpURLConnection.setInstanceFollowRedirects(bl);
    }

    public static HttpClient.Builder redirects(HttpClient.Builder builder, HttpClient.Redirect redirect) {
        // Recode by ShadowTLS: pass the requested redirect mode through.
        // Forcing NEVER broke clients that were built expecting redirects.
        return builder.followRedirects(redirect);
    }

    public static void socketConnect(Socket socket, SocketAddress socketAddress, int n) throws IOException {
        InetSocketAddress inetSocketAddress;
        if (!(socketAddress instanceof InetSocketAddress) || (inetSocketAddress = (InetSocketAddress)socketAddress).getAddress() == null || (!inetSocketAddress.getAddress().isLoopbackAddress() && !inetSocketAddress.getAddress().isAnyLocalAddress())) {
            throw NetworkPolicy.denied();
        }
        socket.connect(socketAddress, n);
    }

    public static Stream<NetworkInterface> noInterfaces() {
        return Stream.empty();
    }

    public static String profileSetting(String string) {
        if (string == null || string.endsWith(".hwid")) {
            return "";
        }
        String string2 = System.getProperty(string);
        if (string2 == null || string2.isEmpty()) {
            string2 = System.getenv(string.replace('.', '_').toUpperCase(Locale.ROOT));
        }
        return string2;
    }

    public static boolean allowedLink(String string) {
        try {
            return NetworkPolicy.allowed(URI.create(string));
        }
        catch (Exception exception) {
            return false;
        }
    }
}

