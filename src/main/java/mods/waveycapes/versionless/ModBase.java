/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.Gson
 *  com.google.gson.GsonBuilder
 *  lombok.Generated
 */
package mods.waveycapes.versionless;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import lombok.Generated;
import mods.waveycapes.versionless.CapeMovement;
import mods.waveycapes.versionless.CapeStyle;
import mods.waveycapes.versionless.WindMode;
import mods.waveycapes.versionless.config.Config;
import mods.waveycapes.versionless.nms.MinecraftPlayer;
import mods.waveycapes.versionless.util.Vector3;

public abstract class ModBase {
    public static Config config = new Config();
    public static boolean simulationBroken;
    private final File settingsFile = new File("config", "waveycapes.json");
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    public static ModBase INSTANCE;

    public void init() {
        INSTANCE = this;
        Config loaded = null;
        if (this.settingsFile.exists()) {
            try {
                loaded = (Config)this.gson.fromJson(new String(Files.readAllBytes(this.settingsFile.toPath()), StandardCharsets.UTF_8), Config.class);
            }
            catch (Exception exception) {
                // empty catch block
            }
        }
        if (loaded == null) {
            config = new Config();
            this.writeConfig();
        } else {
            config = loaded;
            if (config.windMode == null) {
                config.windMode = WindMode.NONE;
            }
            if (config.capeStyle == null) {
                config.capeStyle = CapeStyle.SMOOTH;
            }
            if (config.capeMovement == null) {
                config.capeMovement = CapeMovement.BASIC_SIMULATION_3D;
            }
            if (ModBase.config.configVersion == 1) {
                ModBase.config.configVersion = 2;
                if (ModBase.config.gravity < 0) {
                    ModBase.config.gravity *= -1;
                }
                this.writeConfig();
            }
        }
    }

    public void writeConfig() {
        try {
            File parent = this.settingsFile.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            Files.write(this.settingsFile.toPath(), this.gson.toJson((Object)config).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        }
        catch (IOException iOException) {
            // empty catch block
        }
    }

    public abstract void initSupportHooks();

    protected static boolean doesClassExist(String name) {
        try {
            if (Class.forName(name) != null) {
                return true;
            }
        }
        catch (ClassNotFoundException classNotFoundException) {
            // empty catch block
        }
        return false;
    }

    public abstract Vector3 applyModAnimations(MinecraftPlayer var1, Vector3 var2);

    @Generated
    public static ModBase getINSTANCE() {
        return INSTANCE;
    }

    static {
        simulationBroken = false;
    }
}

