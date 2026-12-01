package rtx.kimiko.api.modules.impl.Visuals.customization;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;

public class FeatheredWingsRenderer {
    // Recode by ShadowTLS: the original FeatheredWingsRenderer failed to decompile (CFR
    // listed it under "could not load" in Customization.java), which left the "feathered"
    // wing style completely invisible. Until a bespoke feathered model exists, delegate to
    // the fully working royal-wings renderer so the style still renders wings in-world.
    public static void render(AbstractClientPlayerEntity player, MatrixStack stack, OrderedRenderCommandQueue collector, int packedLight, boolean flying, float walkSpeed, float attackTime) {
        if (player == null) {
            return;
        }
        RoyalWingsRenderer.render(stack, collector, packedLight, flying, walkSpeed, player.getVelocity().y);
    }

    public static void reset() {
    }

    public static void preload() {
        RoyalWingsRenderer.loadModel();
    }
}
