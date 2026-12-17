/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package recovery.privacy.mixin;

import java.util.function.Supplier;
import net.minecraft.util.SystemDetails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={SystemDetails.class})
public abstract class SystemDetailsMixin {
    @Inject(method={"tryAddGroup(Ljava/lang/String;Ljava/lang/Runnable;)V"}, at={@At(value="HEAD")}, cancellable=true, require=1)
    private void privacy$hardware(String string, Runnable runnable, CallbackInfo callbackInfo) {
        if ("hardware".equals(string) || "processor".equals(string) || "graphics".equals(string) || "memory".equals(string)) {
            callbackInfo.cancel();
        }
    }

    @Inject(method={"addSection(Ljava/lang/String;Ljava/util/function/Supplier;)V"}, at={@At(value="HEAD")}, cancellable=true, require=1)
    private void privacy$details(String string, Supplier<String> supplier, CallbackInfo callbackInfo) {
        if ("Memory".equals(string) || "CPUs".equals(string) || "JVM Flags".equals(string) || "Debug Flags".equals(string)) {
            callbackInfo.cancel();
        }
    }
}

