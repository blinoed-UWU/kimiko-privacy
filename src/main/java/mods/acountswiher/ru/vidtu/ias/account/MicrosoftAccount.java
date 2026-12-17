package mods.acountswiher.ru.vidtu.ias.account;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import mods.acountswiher.ru.vidtu.ias.IAS;
import mods.acountswiher.ru.vidtu.ias.auth.LoginData;
import mods.acountswiher.ru.vidtu.ias.auth.handlers.LoginHandler;
import mods.acountswiher.ru.vidtu.ias.auth.microsoft.MSAuth;
import mods.acountswiher.ru.vidtu.ias.auth.microsoft.fields.MCProfile;
import mods.acountswiher.ru.vidtu.ias.auth.microsoft.fields.MSTokens;
import mods.acountswiher.ru.vidtu.ias.auth.microsoft.fields.XHashedToken;
import mods.acountswiher.ru.vidtu.ias.crypt.Crypt;
import mods.acountswiher.ru.vidtu.ias.crypt.DummyCrypt;
import mods.acountswiher.ru.vidtu.ias.crypt.HardwareCrypt;
import mods.acountswiher.ru.vidtu.ias.crypt.PasswordCrypt;
import mods.acountswiher.ru.vidtu.ias.utils.Holder;
import mods.acountswiher.ru.vidtu.ias.utils.IUtils;
import mods.acountswiher.ru.vidtu.ias.utils.exceptions.FriendlyException;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class MicrosoftAccount implements Account {
    private volatile boolean insecure;
    @NotNull
    private volatile UUID uuid;
    @NotNull
    private volatile String name;
    private volatile byte[] data;

    @Contract(pure=true)
    public MicrosoftAccount(boolean insecure, @NotNull UUID uuid, @NotNull String name, byte[] data) {
        this.insecure = insecure;
        this.uuid = uuid;
        this.name = name;
        this.data = data;
    }

    @Override
    @Contract(pure=true)
    @NotNull
    public String type() {
        return "ias:microsoft_v1";
    }

    @Override
    @Contract(pure=true)
    @NotNull
    public String typeTipKey() {
        return "ias.accounts.tip.type.microsoft";
    }

    @Override
    @Contract(pure=true)
    @NotNull
    public UUID uuid() {
        return this.uuid;
    }

    @Override
    @Contract(pure=true)
    @NotNull
    public String name() {
        return this.name;
    }

    @Override
    @Contract(pure=true)
    public boolean canLogin() {
        return true;
    }

    @Override
    @Contract(pure=true)
    public boolean insecure() {
        return this.insecure;
    }

    @Override
    @Contract(pure=true)
    @NotNull
    public UUID skin() {
        return this.uuid;
    }

    public byte[] data() {
        return this.data;
    }

    @Override
    public void login(@NotNull LoginHandler handler) {
        if (handler.cancelled()) {
            return;
        }
        try {
            byte[] raw = this.data;
            Holder<Crypt> cryptHolder = new Holder<>();
            Holder<String> accessHolder = new Holder<>();
            Holder<String> refreshHolder = new Holder<>();
            Holder<Boolean> refreshedHolder = new Holder<>(Boolean.FALSE);

            CompletableFuture.supplyAsync(() -> {
                if (handler.cancelled()) {
                    return null;
                }
                if (raw == null || raw.length == 0) {
                    throw new FriendlyException("Account token data is empty.", "ias.error.decrypt");
                }
                handler.stage("ias.login.decrypting");
                try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw))) {
                    String cryptType = in.readUTF();
                    byte[] encrypted = in.readAllBytes();
                    return new EncryptedPayload(cryptType, encrypted);
                } catch (IOException ex) {
                    throw new FriendlyException("Corrupted Microsoft account data.", ex, "ias.error.decrypt");
                }
            }, IAS.executor()).thenComposeAsync((EncryptedPayload payload) -> {
                if (payload == null || handler.cancelled()) {
                    return CompletableFuture.<CryptWithPayload>completedFuture(null);
                }
                return switch (payload.cryptType()) {
                    case "ias:dummy_crypt_v1" -> CompletableFuture.completedFuture(new CryptWithPayload(DummyCrypt.INSTANCE, payload.encrypted()));
                    case "ias:hardware_crypt_v1" -> CompletableFuture.completedFuture(new CryptWithPayload(HardwareCrypt.INSTANCE_V1, payload.encrypted()));
                    case "ias:hardware_crypt_v2" -> CompletableFuture.completedFuture(new CryptWithPayload(HardwareCrypt.INSTANCE_V2, payload.encrypted()));
                    case "ias:password_crypt_v1" -> handler.password().thenApplyAsync((String password) -> {
                        if (handler.cancelled()) {
                            return null;
                        }
                        if (password == null || password.isBlank()) {
                            handler.success(null, false);
                            return null;
                        }
                        return new CryptWithPayload(new PasswordCrypt(password), payload.encrypted());
                    }, IAS.executor());
                    default -> CompletableFuture.<CryptWithPayload>failedFuture(new IllegalArgumentException("Unknown crypt type: " + payload.cryptType()));
                };
            }, IAS.executor()).thenApplyAsync((CryptWithPayload cwp) -> {
                if (cwp == null || handler.cancelled()) {
                    return null;
                }
                cryptHolder.set(cwp.crypt());
                byte[] unencrypted;
                try {
                    unencrypted = cwp.crypt().decrypt(cwp.encrypted());
                } catch (Throwable ex) {
                    throw new FriendlyException("Unable to decrypt Microsoft account tokens.", ex, "ias.error.decrypt");
                }
                try (DataInputStream tokIn = new DataInputStream(new ByteArrayInputStream(unencrypted))) {
                    String accessToken = tokIn.readUTF();
                    String refreshToken = tokIn.readUTF();
                    accessHolder.set(accessToken);
                    refreshHolder.set(refreshToken);
                    return accessToken;
                } catch (Throwable ex) {
                    throw new FriendlyException("Corrupted Microsoft account token payload.", ex, "ias.error.decrypt");
                }
            }, IAS.executor()).thenComposeAsync((String accessToken) -> {
                if (accessToken == null || handler.cancelled()) {
                    return CompletableFuture.<MCProfile>completedFuture(null);
                }
                handler.stage("ias.login.mcaToMcp");
                return MSAuth.mcaToMcp(accessToken).handleAsync((MCProfile profile, Throwable expired) -> {
                    if (expired == null) {
                        return CompletableFuture.completedFuture(profile);
                    }
                    if (handler.cancelled()) {
                        return CompletableFuture.<MCProfile>completedFuture(null);
                    }
                    if (MicrosoftAccount.isConnectError(expired)) {
                        return CompletableFuture.<MCProfile>failedFuture(new FriendlyException("Unable to connect to Microsoft servers.", expired, "ias.error.connect"));
                    }
                    if (FriendlyException.friendlyInChain(expired) != null) {
                        return CompletableFuture.<MCProfile>failedFuture(expired);
                    }
                    String refreshToken = refreshHolder.get();
                    if (refreshToken == null || refreshToken.isEmpty()) {
                        return CompletableFuture.<MCProfile>failedFuture(expired);
                    }
                    handler.stage("ias.login.msrToMsaMsr");
                    return MSAuth.msrToMsaMsr(refreshToken).thenComposeAsync((MSTokens ms) -> {
                        if (ms == null || handler.cancelled()) {
                            return CompletableFuture.<XHashedToken>completedFuture(null);
                        }
                        refreshHolder.set(ms.refresh());
                        handler.stage("ias.login.msaToXbl");
                        return MSAuth.msaToXbl(ms.access());
                    }, IAS.executor()).thenComposeAsync((XHashedToken xbl) -> {
                        if (xbl == null || handler.cancelled()) {
                            return CompletableFuture.<XHashedToken>completedFuture(null);
                        }
                        handler.stage("ias.login.xblToXsts");
                        return MSAuth.xblToXsts(xbl.token(), xbl.hash());
                    }, IAS.executor()).thenComposeAsync((XHashedToken xsts) -> {
                        if (xsts == null || handler.cancelled()) {
                            return CompletableFuture.<String>completedFuture(null);
                        }
                        handler.stage("ias.login.xstsToMca");
                        return MSAuth.xstsToMca(xsts.token(), xsts.hash());
                    }, IAS.executor()).thenComposeAsync((String newAccess) -> {
                        if (newAccess == null || handler.cancelled()) {
                            return CompletableFuture.<MCProfile>completedFuture(null);
                        }
                        accessHolder.set(newAccess);
                        refreshedHolder.set(Boolean.TRUE);
                        handler.stage("ias.login.mcaToMcp");
                        return MSAuth.mcaToMcp(newAccess);
                    }, IAS.executor());
                }, IAS.executor()).thenCompose(Function.identity());
            }, IAS.executor()).thenAcceptAsync((MCProfile profile) -> {
                if (profile == null || handler.cancelled()) {
                    return;
                }
                Crypt crypt = cryptHolder.get();
                String accessToken = accessHolder.get();
                String refreshToken = refreshHolder.get();
                boolean refreshed = Boolean.TRUE.equals(refreshedHolder.get());
                boolean changed = false;
                Crypt migrated = crypt != null ? crypt.migrate() : null;
                if (refreshed || migrated != null) {
                    handler.stage("ias.login.encrypting");
                    Crypt targetCrypt = migrated != null ? migrated : crypt;
                    byte[] plainOut;
                    try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
                         DataOutputStream dos = new DataOutputStream(bos)) {
                        dos.writeUTF(accessToken);
                        dos.writeUTF(refreshToken);
                        plainOut = bos.toByteArray();
                    } catch (IOException ex) {
                        throw new RuntimeException("Unable to serialize refreshed Microsoft tokens.", ex);
                    }
                    byte[] encryptedOut = targetCrypt.encrypt(plainOut);
                    try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
                         DataOutputStream dos = new DataOutputStream(bos)) {
                        dos.writeUTF(targetCrypt.type());
                        dos.write(encryptedOut);
                        this.data = bos.toByteArray();
                    } catch (IOException ex) {
                        throw new RuntimeException("Unable to store encrypted Microsoft tokens.", ex);
                    }
                    this.insecure = targetCrypt.insecure();
                    changed = true;
                }
                if (!Objects.equals(this.uuid, profile.uuid()) || !Objects.equals(this.name, profile.name())) {
                    this.uuid = profile.uuid();
                    this.name = profile.name();
                    changed = true;
                }
                if (!handler.cancelled()) {
                    handler.stage("ias.login.finalizing");
                    handler.success(new LoginData(profile.name(), profile.uuid(), accessToken, true), changed);
                }
            }, IAS.executor()).exceptionallyAsync((Throwable t) -> {
                if (handler.cancelled()) {
                    return null;
                }
                Throwable wrapped = t;
                if (FriendlyException.friendlyInChain(t) == null && MicrosoftAccount.isConnectError(t)) {
                    wrapped = new FriendlyException("Unable to connect to Microsoft servers.", t, "ias.error.connect");
                }
                handler.error(wrapped);
                return null;
            }, IAS.executor());
        } catch (Throwable t) {
            if (!handler.cancelled()) {
                handler.error(t);
            }
        }
    }

    private static boolean isConnectError(@Nullable Throwable error) {
        return IUtils.anyInCausalChain(error, err -> err instanceof UnresolvedAddressException
                || err instanceof NoRouteToHostException
                || err instanceof HttpTimeoutException
                || err instanceof ConnectException);
    }

    @Override
    public void write(@NotNull DataOutput out) throws IOException {
        out.writeBoolean(this.insecure);
        out.writeLong(this.uuid.getMostSignificantBits());
        out.writeLong(this.uuid.getLeastSignificantBits());
        out.writeUTF(this.name);
        byte[] currentData = this.data;
        if (currentData != null) {
            out.writeInt(currentData.length);
            out.write(currentData);
        } else {
            out.writeInt(0);
        }
    }

    @Override
    @Contract(value="null -> false", pure=true)
    public boolean equals(@Nullable Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof MicrosoftAccount that)) {
            return false;
        }
        return Objects.equals(this.uuid, that.uuid);
    }

    @Override
    @Contract(pure=true)
    public int hashCode() {
        return Objects.hashCode(this.uuid);
    }

    @Override
    @Contract(pure=true)
    @NotNull
    public String toString() {
        return "MicrosoftAccount{insecure=" + this.insecure + ", uuid=" + this.uuid + ", name='" + this.name + "', data=[DATA]}";
    }

    @NotNull
    public static MicrosoftAccount read(@NotNull DataInput in) throws IOException {
        boolean insecure = in.readBoolean();
        UUID uuid = new UUID(in.readLong(), in.readLong());
        String name = in.readUTF();
        int len = in.readInt();
        if (len < 0 || len > 16 * 1024 * 1024) {
            throw new IOException("Invalid Microsoft account data length: " + len);
        }
        byte[] data = new byte[len];
        if (len > 0) {
            in.readFully(data);
        }
        return new MicrosoftAccount(insecure, uuid, name, data);
    }

    private record EncryptedPayload(@NotNull String cryptType, byte @NotNull [] encrypted) {
    }

    private record CryptWithPayload(@NotNull Crypt crypt, byte @NotNull [] encrypted) {
    }
}
