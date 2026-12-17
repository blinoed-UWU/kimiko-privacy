package rtx.kimiko.api.ui.settings.impl;

import java.awt.Color;
import org.jetbrains.annotations.NotNull;
import rtx.kimiko.api.drags.Position;
import rtx.kimiko.api.ui.settings.RenderHelper;
import rtx.kimiko.api.ui.settings.Setting;
import rtx.kimiko.utils.render.fonts.Fonts;
import rtx.kimiko.utils.render.render2d.Render2D;
import rtx.kimiko.utils.sounds.Sounds;

/**
 * Интерактивный виджет выбора цвета (HSV + Alpha) в ClickGUI.
 */
public class ColorSetting implements Setting {
    private static final float COLLAPSED_H = 16.0f;
    private static final float EXPANDED_H = 98.0f;
    private static final float SV_H = 54.0f;
    private static final float BAR_H = 6.0f;
    private static final int[] HUE_STOPS = {
        0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
    };

    private final rtx.kimiko.api.modules.settings.impl.ColorSetting backend;
    private boolean expanded;
    private int dragMode; // 0 = none, 1 = SV, 2 = Hue, 3 = Alpha

    public ColorSetting(@NotNull rtx.kimiko.api.modules.settings.impl.ColorSetting backend) {
        this.backend = backend;
    }

    @NotNull
    @Override
    public String name() {
        return this.backend.getName();
    }

    @Override
    public boolean isVisible() {
        return this.backend.isVisible();
    }

    @Override
    public float height() {
        return this.expanded ? EXPANDED_H : COLLAPSED_H;
    }

    @Override
    public float preferredWidth() {
        return Math.max(120.0f, 6.0f + Fonts.MEDIUM.width(this.backend.getDisplayName(), 6.5f) + 6.0f + 14.0f + 6.0f);
    }

    @Override
    public void render(float x, float y, float w, float alpha) {
        if (alpha <= 0.004f) {
            return;
        }
        float pad = 6.0f;
        float previewW = 14.0f;
        float previewH = 9.0f;
        float px = x + w - pad - previewW;
        float py = y + (COLLAPSED_H - previewH) * 0.5f;

        if (this.dragMode != 0 && this.expanded) {
            float mx = Position.Companion.mouseX();
            float my = Position.Companion.mouseY();
            this.applyDrag(x, y, w, mx, my);
        }

        RenderHelper.drawName(this.backend.getDisplayName(), x, y, px - (x + pad) - 6.0f, alpha);

        int col = mulAlpha(this.backend.getColor(), alpha);
        Render2D.rect(px, py, previewW, previewH, 2.5f, col);
        Render2D.outline(px - 0.5f, py - 0.5f, previewW + 1.0f, previewH + 1.0f, 2.5f, 0.5f, rgba(255, 255, 255, 110.0f * alpha));

        if (!this.expanded) {
            return;
        }

        float innerX = x + pad;
        float innerW = Math.max(20.0f, w - pad * 2.0f);
        float svY = y + COLLAPSED_H + 2.0f;

        // 1. SV квадрат: горизонтальный белый -> чистый Hue, поверх вертикальный прозрачный -> чёрный
        int pureHue = Color.HSBtoRGB(this.backend.getHue(), 1.0f, 1.0f) | 0xFF000000;
        int white = rgba(255, 255, 255, 255.0f * alpha);
        int pureHueAlpha = mulAlpha(pureHue, alpha);
        int black = rgba(0, 0, 0, 255.0f * alpha);
        Render2D.rect(innerX, svY, innerW, SV_H, 2.5f, white, pureHueAlpha, pureHueAlpha, white);
        Render2D.rect(innerX, svY, innerW, SV_H, 2.5f, 0, 0, black, black);
        Render2D.outline(innerX, svY, innerW, SV_H, 2.5f, 0.5f, rgba(255, 255, 255, 50.0f * alpha));

        float svDotX = innerX + clamp01(this.backend.getSaturation()) * innerW;
        float svDotY = svY + (1.0f - clamp01(this.backend.getBrightness())) * SV_H;
        Render2D.circle(svDotX, svDotY, 2.5f, rgba(255, 255, 255, 240.0f * alpha));
        Render2D.circleOutline(svDotX, svDotY, 2.5f, 0.6f, rgba(0, 0, 0, 200.0f * alpha));

        // 2. Полоса Hue (6 сегментов спектра)
        float hueY = svY + SV_H + 5.0f;
        float segW = innerW / 6.0f;
        for (int i = 0; i < 6; ++i) {
            int cL = mulAlpha(HUE_STOPS[i], alpha);
            int cR = mulAlpha(HUE_STOPS[i + 1], alpha);
            float rL = i == 0 ? 2.0f : 0.0f;
            float rR = i == 5 ? 2.0f : 0.0f;
            Render2D.rect(innerX + segW * i, hueY, segW + (i < 5 ? 0.5f : 0.0f), BAR_H, rL, rR, rR, rL, cL, cR, cR, cL);
        }
        float hueDotX = innerX + clamp01(this.backend.getHue()) * innerW;
        Render2D.rect(clamp(hueDotX - 1.5f, innerX, innerX + innerW - 3.0f), hueY - 1.0f, 3.0f, BAR_H + 2.0f, 1.5f, rgba(255, 255, 255, 245.0f * alpha));

        // 3. Полоса Alpha
        float alphaY = hueY + BAR_H + 5.0f;
        int opaque = mulAlpha(this.backend.getColorOpaque(), alpha);
        Render2D.rect(innerX, alphaY, innerW, BAR_H, 2.0f, rgba(20, 20, 24, 140.0f * alpha));
        Render2D.rect(innerX, alphaY, innerW, BAR_H, 2.0f, 0, opaque, opaque, 0);
        Render2D.outline(innerX, alphaY, innerW, BAR_H, 2.0f, 0.5f, rgba(255, 255, 255, 45.0f * alpha));
        float alphaDotX = innerX + clamp01(this.backend.getAlpha()) * innerW;
        Render2D.rect(clamp(alphaDotX - 1.5f, innerX, innerX + innerW - 3.0f), alphaY - 1.0f, 3.0f, BAR_H + 2.0f, 1.5f, rgba(255, 255, 255, 245.0f * alpha));
    }

    @Override
    public boolean click(float x, float y, float w, float mx, float my) {
        if (mx >= x && mx <= x + w && my >= y && my <= y + COLLAPSED_H) {
            this.expanded = !this.expanded;
            Sounds.play(this.expanded ? "settings_open" : "settings_close");
            return true;
        }
        if (!this.expanded) {
            return false;
        }
        float pad = 6.0f;
        float innerX = x + pad;
        float innerW = Math.max(20.0f, w - pad * 2.0f);
        float svY = y + COLLAPSED_H + 2.0f;
        float hueY = svY + SV_H + 5.0f;
        float alphaY = hueY + BAR_H + 5.0f;

        if (mx >= innerX - 3.0f && mx <= innerX + innerW + 3.0f) {
            if (my >= svY - 2.0f && my <= svY + SV_H + 2.0f) {
                this.dragMode = 1;
                this.applyDrag(x, y, w, mx, my);
                return true;
            }
            if (my >= hueY - 3.0f && my <= hueY + BAR_H + 3.0f) {
                this.dragMode = 2;
                this.applyDrag(x, y, w, mx, my);
                return true;
            }
            if (my >= alphaY - 3.0f && my <= alphaY + BAR_H + 3.0f) {
                this.dragMode = 3;
                this.applyDrag(x, y, w, mx, my);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean middleClick(float x, float y, float w, float mx, float my) {
        if (mx >= x && mx <= x + w && my >= y && my <= y + COLLAPSED_H) {
            this.dragMode = 0;
            this.backend.setColor(this.backend.getDefaultColor());
            Sounds.play("slider");
            return true;
        }
        return false;
    }

    @Override
    public void releaseDrag() {
        this.dragMode = 0;
    }

    private void applyDrag(float x, float y, float w, float mx, float my) {
        float pad = 6.0f;
        float innerX = x + pad;
        float innerW = Math.max(20.0f, w - pad * 2.0f);
        float svY = y + COLLAPSED_H + 2.0f;
        if (this.dragMode == 1) {
            float sat = clamp01((mx - innerX) / innerW);
            float bri = clamp01(1.0f - (my - svY) / SV_H);
            this.backend.setHSB(this.backend.getHue(), sat, bri);
        } else if (this.dragMode == 2) {
            float hue = clamp01((mx - innerX) / innerW);
            this.backend.setHSB(hue, this.backend.getSaturation(), this.backend.getBrightness());
        } else if (this.dragMode == 3) {
            float a = clamp01((mx - innerX) / innerW);
            this.backend.setAlpha(a);
        }
    }

    private static float clamp01(float v) {
        return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int rgba(int r, int g, int b, float a) {
        int alpha = Math.max(0, Math.min(255, Math.round(a)));
        return (alpha << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    private static int mulAlpha(int argb, float factor) {
        int baseA = (argb >>> 24) & 0xFF;
        int alpha = Math.max(0, Math.min(255, Math.round(baseA * clamp01(factor))));
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }
}
