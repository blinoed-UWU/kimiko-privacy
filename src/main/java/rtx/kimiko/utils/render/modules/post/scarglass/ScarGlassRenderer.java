package rtx.kimiko.utils.render.modules.post.scarglass;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import rtx.kimiko.Kimiko;
import rtx.kimiko.utils.render.others.RenderSampler;

public final class ScarGlassRenderer {
    public static final int MAX_SEGMENTS = 96;
    public static final int UNIFORM_FLOATS = (3 + MAX_SEGMENTS * 3) * 4; // 1164 floats
    private static final int UNIFORM_SIZE = UNIFORM_FLOATS * 4;          // 4656 bytes

    private static final Identifier PIPELINE_ID = id("pipeline/post/scarglass");
    private static final Identifier VERTEX = id("post/jumpdistort/jumpdistort");
    private static final Identifier SHADER = id("post/scarglass/scarglass");

    @Nullable
    private static RenderPipeline pipeline;
    @Nullable
    private static GpuBuffer uniformBuffer;
    @Nullable
    private static GpuTexture sceneCopyTexture;
    @Nullable
    private static GpuTextureView sceneCopyTextureView;
    @Nullable
    private static GpuTexture depthCopyTexture;
    @Nullable
    private static GpuTextureView depthCopyTextureView;
    @Nullable
    private static TextureFormat depthCopyFormat;
    private static int sceneWidth = -1;
    private static int sceneHeight = -1;
    private static boolean disabledAfterError;

    private ScarGlassRenderer() {
    }

    public static void apply(@Nullable Framebuffer target, @Nullable float[] glass) {
        if (disabledAfterError || target == null || glass == null || glass.length == 0 || glass[0] <= 0.5f
                || target.getColorAttachment() == null
                || target.getColorAttachmentView() == null
                || target.getDepthAttachment() == null
                || target.textureWidth <= 0
                || target.textureHeight <= 0) {
            return;
        }
        init();
        RenderPipeline currentPipeline = pipeline;
        GpuBuffer currentUniform = uniformBuffer;
        TextureFormat depthFormat = target.getDepthAttachment().getFormat();
        if (currentPipeline == null || currentUniform == null
                || !ensureSceneCopy(target.textureWidth, target.textureHeight, depthFormat)) {
            return;
        }
        try {
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(target.getColorAttachment(), sceneCopyTexture, 0, 0, 0, 0, 0, target.textureWidth, target.textureHeight);
            encoder.copyTextureToTexture(target.getDepthAttachment(), depthCopyTexture, 0, 0, 0, 0, 0, target.textureWidth, target.textureHeight);

            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer data = stack.calloc(UNIFORM_SIZE);
                int count = Math.min(UNIFORM_FLOATS, glass.length);
                for (int i = 0; i < count; i++) {
                    data.putFloat(i * 4, glass[i]);
                }
                data.position(0);
                encoder.writeToBuffer(currentUniform.slice(0L, UNIFORM_SIZE), data);
            }

            try (RenderPass pass = encoder.createRenderPass(() -> "kimiko:scar_glass", target.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(currentPipeline);
                pass.bindTexture("Scene", sceneCopyTextureView, RenderSampler.linear());
                pass.bindTexture("DepthSampler", depthCopyTextureView, RenderSampler.nearest());
                pass.setUniform("Scars", currentUniform);
                pass.draw(0, 6);
            }
        } catch (Throwable throwable) {
            disabledAfterError = true;
            closeTargets();
            closeUniform();
        }
    }

    public static void clear() {
        closeTargets();
        closeUniform();
    }

    private static void init() {
        if (disabledAfterError) {
            return;
        }
        try {
            if (pipeline == null) {
                pipeline = RenderPipelines.register(RenderPipeline.builder(new RenderPipeline.Snippet[0])
                        .withLocation(PIPELINE_ID)
                        .withVertexShader(VERTEX)
                        .withFragmentShader(SHADER)
                        .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                        .withUniform("Scars", UniformType.UNIFORM_BUFFER)
                        .withSampler("Scene")
                        .withSampler("DepthSampler")
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .build());
            }
            GpuBuffer current = uniformBuffer;
            if (current == null || current.isClosed() || current.size() < UNIFORM_SIZE) {
                closeUniform();
                uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "kimiko:scar_glass_uniforms", 136, UNIFORM_SIZE);
            }
        } catch (Throwable throwable) {
            disabledAfterError = true;
            closeUniform();
        }
    }

    private static boolean ensureSceneCopy(int width, int height, TextureFormat depthFormat) {
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null || depthFormat == null) {
            return false;
        }
        if (sceneCopyTexture != null && !sceneCopyTexture.isClosed()
                && sceneCopyTextureView != null && !sceneCopyTextureView.isClosed()
                && depthCopyTexture != null && !depthCopyTexture.isClosed()
                && depthCopyTextureView != null && !depthCopyTextureView.isClosed()
                && sceneWidth == width && sceneHeight == height
                && depthCopyFormat == depthFormat) {
            return true;
        }
        closeTargets();
        try {
            sceneCopyTexture = device.createTexture(() -> "kimiko:scar_glass_scene_copy", 5, TextureFormat.RGBA8, width, height, 1, 1);
            sceneCopyTextureView = device.createTextureView(sceneCopyTexture);
            depthCopyTexture = device.createTexture(() -> "kimiko:scar_glass_depth_copy", 5, depthFormat, width, height, 1, 1);
            depthCopyTextureView = device.createTextureView(depthCopyTexture);
            sceneWidth = width;
            sceneHeight = height;
            depthCopyFormat = depthFormat;
            return true;
        } catch (Throwable throwable) {
            closeTargets();
            return false;
        }
    }

    private static void closeTargets() {
        if (sceneCopyTextureView != null) {
            sceneCopyTextureView.close();
            sceneCopyTextureView = null;
        }
        if (sceneCopyTexture != null) {
            sceneCopyTexture.close();
            sceneCopyTexture = null;
        }
        if (depthCopyTextureView != null) {
            depthCopyTextureView.close();
            depthCopyTextureView = null;
        }
        if (depthCopyTexture != null) {
            depthCopyTexture.close();
            depthCopyTexture = null;
        }
        depthCopyFormat = null;
        sceneWidth = -1;
        sceneHeight = -1;
    }

    private static void closeUniform() {
        if (uniformBuffer != null) {
            uniformBuffer.close();
            uniformBuffer = null;
        }
    }

    private static Identifier id(String path) {
        return Identifier.of(Kimiko.Companion.namespace(), path);
    }
}
