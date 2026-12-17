package rtx.kimiko.utils.render.modules.post.handshader;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import kotlin.jvm.JvmStatic;
import kotlin.jvm.internal.DefaultConstructorMarker;
import kotlin.text.StringsKt;
import net.minecraft.client.gl.ShaderSourceGetter;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL20C;
import rtx.kimiko.Kimiko;
import rtx.kimiko.api.lang.I18n;
import rtx.kimiko.utils.render.shaders.EmbeddedShaders;

public class HandShaderProgram {
    @NotNull
    public static final Companion Companion = new Companion(null);
    private static final Pattern MAIN_IMAGE = Pattern.compile("\\bmainImage\\s*\\(");
    private static final Pattern OWN_MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(");
    private static final AtomicInteger serial = new AtomicInteger();

    private static final String HEADER_WORLD = String.join("\n",
            "#version 150",
            "",
            "uniform sampler2D HandTex;",
            "uniform sampler2D SceneTex;",
            "uniform sampler2D HandDepthTex;",
            "uniform sampler2D BoundsTexL;",
            "uniform sampler2D BoundsTexR;",
            "",
            "layout(std140) uniform HandParams {",
            "    vec4 misc;",
            "    vec4 colorA;",
            "    vec4 colorB;",
            "    vec4 boundsL;",
            "    vec4 boundsR;",
            "    vec4 extra;",
            "};",
            "",
            "in vec2 texCoord;",
            "out vec4 fragColor;",
            "",
            "#define iTime (misc.x)",
            "#define iResolution vec3(misc.y, misc.z, 1.0)",
            "#define iTimeDelta 0.016",
            "#define iFrame int(misc.x * 60.0)",
            "#define iMouse vec4(0.0)",
            "",
            "vec4 handColorAt(vec2 uv) {",
            "    return texture(HandTex, clamp(uv, vec2(0.0), vec2(1.0)));",
            "}",
            "vec4 handColor() { return texture(HandTex, texCoord); }",
            "vec3 handAlbedo() { return texture(HandTex, texCoord).rgb; }",
            "float handMaskAt(vec2 uv) { return clamp(texture(HandTex, clamp(uv, vec2(0.0), vec2(1.0))).a, 0.0, 1.0); }",
            "float handMask() { return clamp(texture(HandTex, texCoord).a, 0.0, 1.0); }",
            "",
            "float kmk_linearDepth(vec2 uv) {",
            "    float d = texture(HandDepthTex, clamp(uv, vec2(0.0), vec2(1.0))).r;",
            "    if (d >= 0.9999) return 100.0;",
            "    float z = d * 2.0 - 1.0;",
            "    return (2.0 * 0.05 * 100.0) / max(100.0 + 0.05 - z * (100.0 - 0.05), 1e-4);",
            "}",
            "",
            "float handDepth() {",
            "    float lin = kmk_linearDepth(texCoord);",
            "    if (lin >= 99.0) return 0.0;",
            "    return clamp(1.0 - (lin - 0.15) / 1.85, 0.0, 1.0);",
            "}",
            "",
            "vec3 handViewPos() {",
            "    float lin = min(kmk_linearDepth(texCoord), 4.0);",
            "    float tanHalf = max(extra.x, 0.1);",
            "    float aspect = misc.y / max(misc.z, 1.0);",
            "    vec2 ndc = texCoord * 2.0 - 1.0;",
            "    return vec3(ndc.x * aspect * tanHalf * lin, ndc.y * tanHalf * lin, -lin);",
            "}",
            "",
            "vec2 handUv() {",
            "    vec3 vp = handViewPos();",
            "    return vp.xy * 1.15 + vec2(0.5, 0.5);",
            "}",
            "",
            "vec2 handBoxUv() {",
            "    vec4 l = texture(BoundsTexL, vec2(0.5));",
            "    vec4 r = texture(BoundsTexR, vec2(0.5));",
            "    bool lok = l.z > l.x + 0.001 && l.w > l.y + 0.001;",
            "    bool rok = r.z > r.x + 0.001 && r.w > r.y + 0.001;",
            "    vec4 b;",
            "    if (lok && rok) {",
            "        if (r.x - l.z > 0.04) {",
            "            float split = 0.5 * (l.z + r.x);",
            "            b = (texCoord.x < split) ? l : r;",
            "        } else {",
            "            b = vec4(min(l.xy, r.xy), max(l.zw, r.zw));",
            "        }",
            "    } else if (lok) {",
            "        b = l;",
            "    } else if (rok) {",
            "        b = r;",
            "    } else {",
            "        return texCoord;",
            "    }",
            "    return clamp((texCoord - b.xy) / max(b.zw - b.xy, vec2(1e-4)), vec2(0.0), vec2(1.0));",
            "}",
            "",
            "vec3 sceneColor(vec2 uv) { return texture(SceneTex, clamp(uv, vec2(0.0), vec2(1.0))).rgb; }",
            "vec3 kimikoColor() { return colorA.rgb; }",
            "vec3 kimikoColor2() { return colorB.rgb; }",
            "",
            "#line 1"
    );

    private static final String FOOTER_WORLD = String.join("\n",
            "",
            "void main() {",
            "    vec2 kmk_fragCoord = texCoord * iResolution.xy;",
            "    vec4 kmk_color = vec4(0.0);",
            "    mainImage(kmk_color, kmk_fragCoord);",
            "    fragColor = vec4(clamp(kmk_color.rgb, vec3(0.0), vec3(8.0)), clamp(kmk_color.a, 0.0, 1.0));",
            "}"
    );

    private static final String HEADER_PREVIEW = String.join("\n",
            "#version 150",
            "",
            "layout(std140) uniform HandParams {",
            "    vec4 misc;",
            "    vec4 colorA;",
            "    vec4 colorB;",
            "    vec4 boundsL;",
            "    vec4 boundsR;",
            "    vec4 extra;",
            "};",
            "",
            "in vec2 texCoord;",
            "out vec4 fragColor;",
            "",
            "#define iTime (misc.x)",
            "#define iResolution vec3(misc.y, misc.z, 1.0)",
            "#define iTimeDelta 0.016",
            "#define iFrame int(misc.x * 60.0)",
            "#define iMouse vec4(0.0)",
            "",
            "float kmk_sdBox(vec2 p, vec2 b) {",
            "    vec2 d = abs(p) - b;",
            "    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);",
            "}",
            "",
            "vec2 kmk_rot(vec2 p, float a) {",
            "    float c = cos(a), s = sin(a);",
            "    return vec2(c * p.x - s * p.y, s * p.x + c * p.y);",
            "}",
            "",
            "float kmk_handSdf(vec2 uv) {",
            "    vec2 p = kmk_rot(uv - vec2(0.60, 0.34), 0.34);",
            "    float arm = kmk_sdBox(p, vec2(0.16, 0.36)) - 0.025;",
            "    vec2 t = kmk_rot(uv - vec2(0.39, 0.44), -0.45);",
            "    float thumb = kmk_sdBox(t, vec2(0.045, 0.11)) - 0.018;",
            "    return min(arm, thumb);",
            "}",
            "",
            "float handMaskAt(vec2 uv) {",
            "    float d = kmk_handSdf(clamp(uv, vec2(0.0), vec2(1.0)));",
            "    return 1.0 - smoothstep(-0.008, 0.008, d);",
            "}",
            "float handMask() { return handMaskAt(texCoord); }",
            "",
            "vec4 handColorAt(vec2 uv) {",
            "    float m = handMaskAt(uv);",
            "    vec2 p = kmk_rot(uv - vec2(0.60, 0.34), 0.34);",
            "    float shade = clamp(0.68 + 0.32 * (0.5 - p.x * 2.2) + 0.14 * p.y, 0.25, 1.15);",
            "    vec3 skin = vec3(0.84, 0.66, 0.54);",
            "    vec3 sleeve = vec3(0.24, 0.28, 0.38);",
            "    vec3 base = mix(sleeve, skin, smoothstep(-0.08, -0.02, p.y));",
            "    return vec4(base * shade, m);",
            "}",
            "vec4 handColor() { return handColorAt(texCoord); }",
            "vec3 handAlbedo() { return handColorAt(texCoord).rgb; }",
            "",
            "float handDepth() {",
            "    float m = handMask();",
            "    if (m <= 0.001) return 0.0;",
            "    return clamp(0.52 + (1.0 - texCoord.y) * 0.35 + (texCoord.x - 0.4) * 0.18, 0.15, 0.98);",
            "}",
            "",
            "vec3 handViewPos() {",
            "    float lin = mix(1.25, 0.48, handDepth());",
            "    float tanHalf = max(extra.x, 0.1);",
            "    vec2 ndc = texCoord * 2.0 - 1.0;",
            "    return vec3(ndc.x * tanHalf * lin, ndc.y * tanHalf * lin, -lin);",
            "}",
            "",
            "vec2 handUv() {",
            "    vec3 vp = handViewPos();",
            "    return vp.xy * 1.15 + vec2(0.5, 0.5);",
            "}",
            "",
            "vec2 handBoxUv() {",
            "    vec2 mn = vec2(0.28, 0.0);",
            "    vec2 mx = vec2(0.88, 0.76);",
            "    return clamp((texCoord - mn) / (mx - mn), vec2(0.0), vec2(1.0));",
            "}",
            "",
            "vec3 sceneColor(vec2 uv) {",
            "    vec2 g = floor(uv * 12.0);",
            "    float chk = mod(g.x + g.y, 2.0);",
            "    vec3 bg = mix(vec3(0.06, 0.07, 0.10), vec3(0.10, 0.12, 0.16), uv.y);",
            "    return bg + vec3(0.018) * chk;",
            "}",
            "vec3 kimikoColor() { return colorA.rgb; }",
            "vec3 kimikoColor2() { return colorB.rgb; }",
            "",
            "#line 1"
    );

    private static final String FOOTER_PREVIEW = String.join("\n",
            "",
            "void main() {",
            "    vec2 kmk_fragCoord = texCoord * iResolution.xy;",
            "    vec4 kmk_color = vec4(0.0);",
            "    mainImage(kmk_color, kmk_fragCoord);",
            "    vec3 kmk_bg = sceneColor(texCoord);",
            "    vec3 kmk_rgb = mix(kmk_bg, clamp(kmk_color.rgb, vec3(0.0), vec3(8.0)), clamp(kmk_color.a, 0.0, 1.0));",
            "    fragColor = vec4(kmk_rgb, 1.0);",
            "}"
    );

    @Nullable
    private final RenderPipeline pipeline;
    @Nullable
    private final ShaderSourceGetter source;
    @Nullable
    private final String error;
    private boolean broken;

    public HandShaderProgram(@Nullable RenderPipeline pipeline, @Nullable String error) {
        this(pipeline, null, error);
    }

    public HandShaderProgram(@Nullable RenderPipeline pipeline, @Nullable ShaderSourceGetter source, @Nullable String error) {
        this.pipeline = pipeline;
        this.source = source;
        this.error = error;
    }

    public boolean hasError() {
        return this.error != null || this.broken;
    }

    @Nullable
    public String error() {
        if (this.error != null) {
            return this.error;
        }
        return this.broken ? I18n.tr("Ошибка сборки пайплайна.") : null;
    }

    @Nullable
    public RenderPipeline ensure() {
        if (this.pipeline == null || this.broken) {
            return null;
        }
        if (this.source == null) {
            return this.pipeline;
        }
        try {
            CompiledRenderPipeline compiled = RenderSystem.getDevice().precompilePipeline(this.pipeline, this.source);
            if (compiled == null || !compiled.isValid()) {
                this.broken = true;
                return null;
            }
            return this.pipeline;
        } catch (Throwable throwable) {
            this.broken = true;
            return null;
        }
    }

    @JvmStatic
    @NotNull
    public static HandShaderProgram compile(@Nullable String code, boolean preview) {
        return Companion.compile(code, preview);
    }

    public static final class Companion {
        private Companion() {
        }

        public /* synthetic */ Companion(DefaultConstructorMarker m) {
            this();
        }

        @NotNull
        public HandShaderProgram compile(@Nullable String code, boolean preview) {
            if (code == null || StringsKt.isBlank((CharSequence)code)) {
                return failed(I18n.tr("Шейдер пустой."));
            }
            if (OWN_MAIN.matcher(code).find()) {
                return failed(I18n.tr("Убери свой main() — он добавляется автоматически. Пиши логику в mainImage(out vec4 fragColor, in vec2 fragCoord)."));
            }
            if (!MAIN_IMAGE.matcher(code).find()) {
                return failed(I18n.tr("Нужна функция mainImage(out vec4 fragColor, in vec2 fragCoord)."));
            }

            String full = (preview ? HEADER_PREVIEW : HEADER_WORLD) + "\n" + code + (preview ? FOOTER_PREVIEW : FOOTER_WORLD);
            String log = validate(full);
            if (log != null) {
                return failed(log);
            }

            int idNum = serial.incrementAndGet();
            String fragPath = "post/handshader/" + (preview ? "preview_" : "world_") + idNum;
            RenderPipeline pipeline;
            try {
                RenderPipeline.Builder builder = RenderPipeline.builder(new RenderPipeline.Snippet[0])
                        .withLocation(id("pipeline/" + fragPath))
                        .withVertexShader(id("post/shaderhands/shaderhands"))
                        .withFragmentShader(id(fragPath))
                        .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                        .withUniform("HandParams", UniformType.UNIFORM_BUFFER)
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false);
                if (!preview) {
                    builder.withSampler("HandTex")
                           .withSampler("SceneTex")
                           .withSampler("HandDepthTex")
                           .withSampler("BoundsTexL")
                           .withSampler("BoundsTexR")
                           .withBlend(BlendFunction.TRANSLUCENT);
                }
                pipeline = builder.build();
            } catch (Throwable throwable) {
                return failed(I18n.tr("Не удалось создать пайплайн."));
            }

            ShaderSourceGetter source = (rid, type) -> resolveSource(fragPath, full, rid, type);
            return new HandShaderProgram(pipeline, source, null);
        }

        private HandShaderProgram failed(String error) {
            return new HandShaderProgram(null, null, error);
        }

        @Nullable
        private String validate(String source) {
            if (!RenderSystem.isOnRenderThread()) {
                return null;
            }
            try {
                int shader = GL20C.glCreateShader(GL20C.GL_FRAGMENT_SHADER);
                if (shader == 0) {
                    return null;
                }
                int status;
                String log;
                try {
                    GL20C.glShaderSource(shader, source);
                    GL20C.glCompileShader(shader);
                    status = GL20C.glGetShaderi(shader, GL20C.GL_COMPILE_STATUS);
                    log = GL20C.glGetShaderInfoLog(shader, 8192);
                } finally {
                    GL20C.glDeleteShader(shader);
                }
                if (status == 1) {
                    return null;
                }
                if (log == null || StringsKt.isBlank((CharSequence)log)) {
                    return I18n.tr("Ошибка компиляции шейдера.");
                }
                return log.trim();
            } catch (Throwable throwable) {
                return null;
            }
        }

        private Identifier id(String path) {
            return Identifier.of(Kimiko.Companion.namespace(), path);
        }

        @Nullable
        private static String resolveSource(String fragPath, String full, Identifier rid, ShaderType type) {
            String path = rid.getPath();
            if (path.startsWith("shaders/")) {
                path = path.substring(8);
            }
            if (path.endsWith(".vsh") || path.endsWith(".fsh")) {
                path = path.substring(0, path.length() - 4);
            }
            if (path.equals(fragPath)) {
                return full;
            }
            return EmbeddedShaders.SOURCES.get(path + (type == ShaderType.VERTEX ? ".vsh" : ".fsh"));
        }
    }
}
