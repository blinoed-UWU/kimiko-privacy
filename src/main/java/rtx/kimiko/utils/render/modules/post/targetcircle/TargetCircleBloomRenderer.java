package rtx.kimiko.utils.render.modules.post.targetcircle;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.SequencedMap;
import java.util.function.Consumer;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import rtx.kimiko.Kimiko;
import rtx.kimiko.utils.render.others.RenderSampler;

public final class TargetCircleBloomRenderer {
    private static final Identifier THRESHOLD_PIPELINE_ID = id("pipeline/post/targetcircle/threshold");
    private static final Identifier KAWASE_DOWN_PIPELINE_ID = id("pipeline/post/targetcircle/kawase_down");
    private static final Identifier KAWASE_UP_PIPELINE_ID = id("pipeline/post/targetcircle/kawase_up");
    private static final Identifier COMPOSITE_PIPELINE_ID = id("pipeline/post/targetcircle/composite");

    private static final Identifier VERTEX_TC = id("post/targetcircle/fullscreen");
    private static final Identifier VERTEX_SH = id("post/shaderhands/shaderhands");
    private static final Identifier SHADER_THRESHOLD = id("post/targetcircle/threshold");
    private static final Identifier SHADER_KAWASE_DOWN = id("post/shaderhands/light_kawase_down");
    private static final Identifier SHADER_KAWASE_UP = id("post/shaderhands/light_kawase_up");
    private static final Identifier SHADER_COMPOSITE = id("post/targetcircle/composite");

    @Nullable
    private static RenderPipeline thresholdPipeline;
    @Nullable
    private static RenderPipeline kawaseDownPipeline;
    @Nullable
    private static RenderPipeline kawaseUpPipeline;
    @Nullable
    private static RenderPipeline compositePipeline;

    @Nullable
    private static GpuBuffer thresholdBuffer;
    @Nullable
    private static GpuBuffer kawaseBuffer;
    @Nullable
    private static GpuBuffer bloomBuffer;

    @Nullable
    private static SimpleFramebuffer captureFb;
    @Nullable
    private static SimpleFramebuffer blurA;
    @Nullable
    private static SimpleFramebuffer blurB;
    private static int targetWidth = -1;
    private static int targetHeight = -1;

    @Nullable
    private static BufferAllocator scratchAllocator;
    @Nullable
    private static VertexConsumerProvider.Immediate scratchImmediate;

    private static boolean disabledAfterError;

    private TargetCircleBloomRenderer() {
    }

    public static boolean isDisabledAfterError() {
        return disabledAfterError;
    }

    public static void apply(
            @Nullable Framebuffer fb,
            float threshold,
            float strength,
            boolean throughWalls,
            @Nullable Consumer<VertexConsumerProvider.Immediate> drawAction
    ) {
        if (disabledAfterError || fb == null || drawAction == null || strength <= 0.001f
                || fb.getColorAttachmentView() == null
                || fb.textureWidth <= 0
                || fb.textureHeight <= 0) {
            return;
        }
        init();
        if (thresholdPipeline == null || kawaseDownPipeline == null || kawaseUpPipeline == null || compositePipeline == null
                || thresholdBuffer == null || kawaseBuffer == null || bloomBuffer == null
                || !ensureTargets(fb.textureWidth, fb.textureHeight)) {
            return;
        }

        try {
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

            // Clear offscreen capture color & depth
            try (RenderPass clearPass = encoder.createRenderPass(
                    () -> "kimiko:tc_clear",
                    captureFb.getColorAttachmentView(),
                    OptionalInt.of(0),
                    captureFb.getDepthAttachmentView(),
                    OptionalDouble.of(1.0)
            )) {
                // clear only
            }

            if (!throughWalls && fb.getDepthAttachment() != null && captureFb.getDepthAttachment() != null
                    && fb.getDepthAttachment().getFormat() == captureFb.getDepthAttachment().getFormat()) {
                encoder.copyTextureToTexture(fb.getDepthAttachment(), captureFb.getDepthAttachment(), 0, 0, 0, 0, 0, fb.textureWidth, fb.textureHeight);
            }

            // Capture bloom ring geometry into captureFb
            GpuTextureView prevColor = RenderSystem.outputColorTextureOverride;
            GpuTextureView prevDepth = RenderSystem.outputDepthTextureOverride;
            VertexConsumerProvider.Immediate immediate = scratchSource();
            try {
                RenderSystem.outputColorTextureOverride = captureFb.getColorAttachmentView();
                RenderSystem.outputDepthTextureOverride = captureFb.getDepthAttachmentView();
                drawAction.accept(immediate);
                immediate.draw();
            } finally {
                RenderSystem.outputColorTextureOverride = prevColor;
                RenderSystem.outputDepthTextureOverride = prevDepth;
            }

            GpuSampler linear = RenderSampler.linear();

            // 1. Threshold captureFb -> blurB
            writeVec4(encoder, thresholdBuffer, threshold, 0.0f, 0.0f, 0.0f);
            try (RenderPass pass = encoder.createRenderPass(() -> "kimiko:tc_threshold", blurB.getColorAttachmentView(), OptionalInt.of(0))) {
                pass.setPipeline(thresholdPipeline);
                pass.bindTexture("Sampler0", captureFb.getColorAttachmentView(), linear);
                pass.setUniform("ThresholdParams", thresholdBuffer);
                pass.draw(0, 6);
            }

            // 2. Dual Kawase pyramid blur (3 down + 3 up)
            int w = fb.textureWidth;
            int h = fb.textureHeight;
            float rx = 1.0f / (float)w;
            float ry = 1.0f / (float)h;
            kawasePass(encoder, kawaseDownPipeline, blurB.getColorAttachmentView(), blurA, rx, ry, 2.2f, linear, quad(w, 1, 40), quad(h, 1, 40));
            kawasePass(encoder, kawaseDownPipeline, blurA.getColorAttachmentView(), blurB, rx, ry, 2.4f, linear, quad(w, 2, 18), quad(h, 2, 18));
            kawasePass(encoder, kawaseDownPipeline, blurB.getColorAttachmentView(), blurA, rx, ry, 2.6f, linear, quad(w, 3, 8), quad(h, 3, 8));
            kawasePass(encoder, kawaseUpPipeline, blurA.getColorAttachmentView(), blurB, rx, ry, 2.6f, linear, quad(w, 2, 6), quad(h, 2, 6));
            kawasePass(encoder, kawaseUpPipeline, blurB.getColorAttachmentView(), blurA, rx, ry, 2.4f, linear, quad(w, 1, 4), quad(h, 1, 4));
            kawasePass(encoder, kawaseUpPipeline, blurA.getColorAttachmentView(), blurB, rx, ry, 2.2f, linear, w, h);

            // 3. Additive composite onto main framebuffer
            writeVec4(encoder, bloomBuffer, strength, 0.0f, 0.0f, 0.0f);
            try (RenderPass pass = encoder.createRenderPass(() -> "kimiko:tc_composite", fb.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(compositePipeline);
                pass.bindTexture("Sampler0", blurB.getColorAttachmentView(), linear);
                pass.setUniform("BloomParams", bloomBuffer);
                pass.draw(0, 6);
            }
        } catch (Throwable throwable) {
            disabledAfterError = true;
            closeTargets();
            closeBuffers();
        }
    }

    public static void clear() {
        closeTargets();
        closeBuffers();
        if (scratchAllocator != null) {
            try {
                scratchAllocator.close();
            } catch (Throwable ignored) {
            }
            scratchAllocator = null;
        }
        scratchImmediate = null;
    }

    private static void kawasePass(
            CommandEncoder encoder,
            RenderPipeline pipeline,
            GpuTextureView source,
            SimpleFramebuffer target,
            float rx,
            float ry,
            float offset,
            GpuSampler sampler,
            int scissorW,
            int scissorH
    ) {
        writeVec4(encoder, kawaseBuffer, rx, ry, offset, 0.0f);
        try (RenderPass pass = encoder.createRenderPass(() -> "kimiko:tc_kawase", target.getColorAttachmentView(), OptionalInt.of(0))) {
            pass.setPipeline(pipeline);
            if (scissorW < target.textureWidth || scissorH < target.textureHeight) {
                pass.enableScissor(0, 0, scissorW, scissorH);
            }
            pass.bindTexture("Image", source, sampler);
            pass.setUniform("KawaseParams", kawaseBuffer);
            pass.draw(0, 6);
        }
    }

    private static void writeVec4(CommandEncoder encoder, GpuBuffer buf, float x, float y, float z, float w) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.calloc(16);
            data.putFloat(0, x);
            data.putFloat(4, y);
            data.putFloat(8, z);
            data.putFloat(12, w);
            data.position(0);
            encoder.writeToBuffer(buf.slice(0L, 16L), data);
        }
    }

    private static int quad(int full, int shift, int margin) {
        return Math.min(full, (full >> shift) + margin);
    }

    private static VertexConsumerProvider.Immediate scratchSource() {
        if (scratchImmediate == null) {
            Object2ObjectLinkedOpenHashMap<RenderLayer, BufferAllocator> fixed = new Object2ObjectLinkedOpenHashMap<>();
            scratchAllocator = new BufferAllocator(262144);
            scratchImmediate = VertexConsumerProvider.immediate((SequencedMap<RenderLayer, BufferAllocator>)fixed, scratchAllocator);
        }
        return scratchImmediate;
    }

    private static void init() {
        if (disabledAfterError) {
            return;
        }
        try {
            if (thresholdPipeline == null) {
                thresholdPipeline = RenderPipelines.register(RenderPipeline.builder(new RenderPipeline.Snippet[0])
                        .withLocation(THRESHOLD_PIPELINE_ID)
                        .withVertexShader(VERTEX_TC)
                        .withFragmentShader(SHADER_THRESHOLD)
                        .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                        .withUniform("ThresholdParams", UniformType.UNIFORM_BUFFER)
                        .withSampler("Sampler0")
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .build());
            }
            if (kawaseDownPipeline == null) {
                kawaseDownPipeline = RenderPipelines.register(RenderPipeline.builder(new RenderPipeline.Snippet[0])
                        .withLocation(KAWASE_DOWN_PIPELINE_ID)
                        .withVertexShader(VERTEX_SH)
                        .withFragmentShader(SHADER_KAWASE_DOWN)
                        .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                        .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
                        .withSampler("Image")
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .build());
            }
            if (kawaseUpPipeline == null) {
                kawaseUpPipeline = RenderPipelines.register(RenderPipeline.builder(new RenderPipeline.Snippet[0])
                        .withLocation(KAWASE_UP_PIPELINE_ID)
                        .withVertexShader(VERTEX_SH)
                        .withFragmentShader(SHADER_KAWASE_UP)
                        .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                        .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
                        .withSampler("Image")
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .build());
            }
            if (compositePipeline == null) {
                compositePipeline = RenderPipelines.register(RenderPipeline.builder(new RenderPipeline.Snippet[0])
                        .withLocation(COMPOSITE_PIPELINE_ID)
                        .withVertexShader(VERTEX_TC)
                        .withFragmentShader(SHADER_COMPOSITE)
                        .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                        .withUniform("BloomParams", UniformType.UNIFORM_BUFFER)
                        .withSampler("Sampler0")
                        .withBlend(BlendFunction.LIGHTNING)
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .build());
            }
            thresholdBuffer = ensureBuffer(thresholdBuffer, "kimiko:tc_threshold_ubo");
            kawaseBuffer = ensureBuffer(kawaseBuffer, "kimiko:tc_kawase_ubo");
            bloomBuffer = ensureBuffer(bloomBuffer, "kimiko:tc_bloom_ubo");
        } catch (Throwable throwable) {
            disabledAfterError = true;
            closeBuffers();
        }
    }

    private static GpuBuffer ensureBuffer(@Nullable GpuBuffer current, String name) {
        if (current != null && !current.isClosed() && current.size() >= 16L) {
            return current;
        }
        if (current != null) {
            current.close();
        }
        return RenderSystem.getDevice().createBuffer(() -> name, 136, 16L);
    }

    private static boolean ensureTargets(int width, int height) {
        if (captureFb != null && blurA != null && blurB != null
                && captureFb.getColorAttachmentView() != null && !captureFb.getColorAttachmentView().isClosed()
                && captureFb.getDepthAttachmentView() != null && !captureFb.getDepthAttachmentView().isClosed()
                && blurA.getColorAttachmentView() != null && !blurA.getColorAttachmentView().isClosed()
                && blurB.getColorAttachmentView() != null && !blurB.getColorAttachmentView().isClosed()
                && targetWidth == width && targetHeight == height) {
            return true;
        }
        closeTargets();
        try {
            captureFb = new SimpleFramebuffer("kimiko_tc_capture", width, height, true);
            blurA = new SimpleFramebuffer("kimiko_tc_blur_a", width, height, false);
            blurB = new SimpleFramebuffer("kimiko_tc_blur_b", width, height, false);
            if (captureFb.getColorAttachmentView() == null || captureFb.getDepthAttachmentView() == null
                    || blurA.getColorAttachmentView() == null || blurB.getColorAttachmentView() == null) {
                closeTargets();
                return false;
            }
            targetWidth = width;
            targetHeight = height;
            return true;
        } catch (Throwable throwable) {
            closeTargets();
            return false;
        }
    }

    private static void closeTargets() {
        captureFb = destroy(captureFb);
        blurA = destroy(blurA);
        blurB = destroy(blurB);
        targetWidth = -1;
        targetHeight = -1;
    }

    @Nullable
    private static SimpleFramebuffer destroy(@Nullable SimpleFramebuffer fb) {
        if (fb != null) {
            try {
                fb.delete();
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static void closeBuffers() {
        thresholdBuffer = closeBuffer(thresholdBuffer);
        kawaseBuffer = closeBuffer(kawaseBuffer);
        bloomBuffer = closeBuffer(bloomBuffer);
    }

    @Nullable
    private static GpuBuffer closeBuffer(@Nullable GpuBuffer buf) {
        if (buf != null) {
            try {
                buf.close();
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Identifier id(String path) {
        return Identifier.of(Kimiko.Companion.namespace(), path);
    }
}
