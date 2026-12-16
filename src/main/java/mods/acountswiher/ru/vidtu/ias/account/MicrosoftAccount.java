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
import java.security.GeneralSecurityException;
import java.util.Objects;
import java.util.UUID;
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
import mods.acountswiher.ru.vidtu.ias.utils.IUtils;
import mods.acountswiher.ru.vidtu.ias.utils.exceptions.FriendlyException;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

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
        try {
            if (handler.cancelled()) {
                return;
            }
            byte[] raw = this.data;
            if (raw == null || raw.length == 0) {
                throw new FriendlyException("Account token data is empty.", "ias.error.decrypt");
            }
            handler.stage("ias.login.decrypting");
            String cryptType;
            byte[] encrypted;
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw))) {
                cryptType = in.readUTF();
                encrypted = in.readAllBytes();
            }

            Crypt crypt;
            switch (cryptType) {
                case "ias:dummy_crypt_v1" -> crypt = DummyCrypt.INSTANCE;
                case "ias:hardware_crypt_v1" -> crypt = HardwareCrypt.INSTANCE_V1;
                case "ias:hardware_crypt_v2" -> crypt = HardwareCrypt.INSTANCE_V2;
                case "ias:password_crypt_v1" -> {
                    String password = handler.password().join();
                    if (password == null || password.isBlank() || handler.cancelled()) {
                        if (!handler.cancelled()) {
                            handler.success(null, false);
                        }
                        return;
                    }
                    crypt = new PasswordCrypt(password);
                }
                default -> throw new IllegalArgumentException("Unknown crypt type: " + cryptType);
            }

            if (handler.cancelled()) {
                return;
            }

            byte[] unencrypted;
            try {
                unencrypted = crypt.decrypt(encrypted);
            } catch (Throwable ex) {
                if (IUtils.anyInCausalChain(ex, err -> err instanceof GeneralSecurityException)) {
                    throw new FriendlyException("Unable to decrypt Microsoft account tokens.", ex, "ias.error.decrypt");
                }
                throw new FriendlyException("Unable to decrypt Microsoft account tokens.", ex, "ias.error.decrypt");
            }

            String accessToken;
            String refreshToken;
            try (DataInputStream tokIn = new DataInputStream(new ByteArrayInputStream(unencrypted))) {
                accessToken = tokIn.readUTF();
                refreshToken = tokIn.readUTF();
            } catch (Throwable ex) {
                throw new FriendlyException("Corrupted Microsoft account token payload.", ex, "ias.error.decrypt");
            }

            if (handler.cancelled()) {
                return;
            }

            MCProfile profile;
            boolean refreshed = false;
            handler.stage("ias.login.mcaToMcp");
            try {
                profile = MSAuth.mcaToMcp(accessToken).join();
            } catch (Throwable expired) {
                if (handler.cancelled()) {
                    return;
                }
                if (IUtils.anyInCausalChain(expired, err -> err instanceof UnresolvedAddressException
                        || err instanceof NoRouteToHostException
                        || err instanceof HttpTimeoutException
                        || err instanceof ConnectException)) {
                    throw new FriendlyException("Unable to connect to Microsoft servers.", expired, "ias.error.connect");
                }
                if (FriendlyException.friendlyInChain(expired) != null) {
                    throw expired;
                }
                handler.stage("ias.login.msrToMsaMsr");
                MSTokens ms = MSAuth.msrToMsaMsr(refreshToken).join();
                if (handler.cancelled()) {
                    return;
                }
                handler.stage("ias.login.msaToXbl");
                XHashedToken xbl = MSAuth.msaToXbl(ms.access()).join();
                if (handler.cancelled()) {
                    return;
                }
                handler.stage("ias.login.xblToXsts");
                XHashedToken xsts = MSAuth.xblToXsts(xbl.token(), xbl.hash()).join();
                if (handler.cancelled()) {
                    return;
                }
                handler.stage("ias.login.xstsToMca");
                accessToken = MSAuth.xstsToMca(xsts.token(), xsts.hash()).join();
                refreshToken = ms.refresh();
                if (handler.cancelled()) {
                    return;
                }
                handler.stage("ias.login.mcaToMcp");
                profile = MSAuth.mcaToMcp(accessToken).join();
                refreshed = true;
            }

            if (handler.cancelled()) {
                return;
            }

            boolean changed = false;
            Crypt migrated = crypt.migrate();
            if (refreshed || migrated != null) {
                handler.stage("ias.login.encrypting");
                Crypt targetCrypt = migrated != null ? migrated : crypt;
                byte[] plainOut;
                try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
                     DataOutputStream dos = new DataOutputStream(bos)) {
                    dos.writeUTF(accessToken);
                    dos.writeUTF(refreshToken);
                    plainOut = bos.toByteArray();
                }
                byte[] encryptedOut = targetCrypt.encrypt(plainOut);
                try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
                     DataOutputStream dos = new DataOutputStream(bos)) {
                    dos.writeUTF(targetCrypt.type());
                    dos.write(encryptedOut);
                    this.data = bos.toByteArray();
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
        } catch (Throwable t) {
            if (handler.cancelled()) {
                return;
            }
            Throwable wrapped = t;
            if (FriendlyException.friendlyInChain(t) == null
                    && IUtils.anyInCausalChain(t, err -> err instanceof UnresolvedAddressException
                    || err instanceof NoRouteToHostException
                    || err instanceof HttpTimeoutException
                    || err instanceof ConnectException)) {
                wrapped = new FriendlyException("Unable to connect to Microsoft servers.", t, "ias.error.connect");
            }
            handler.error(wrapped);
        }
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

    @NotNull
    public static MicrosoftAccount read(@NotNull DataInput in) throws IOException {
        boolean insecure = in.readBoolean();
        UUID uuid = new UUID(in.readLong(), in.readLong());
        String name = in.readUTF();
        int len = in.readInt();
        byte[] data = new byte[len];
        if (len > 0) {
            in.readFully(data);
        }
        return new MicrosoftAccount(insecure, uuid, name, data);
    }
}
