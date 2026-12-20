package visuals;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.MathHelper;

public class Render2D {
    private static final int[][] PAL = {
            {0x7A5CFF, 0xD05CFF}, // Purple
            {0x3C8CFF, 0x5CE1FF}, // Blue
            {0xFF5C9A, 0xFFAA5C}, // Pink
            {0x3CFF8A, 0x5CD0FF}, // Green
            {0xFF8A3C, 0xFFD05C}, // Orange
            {0x3CF0FF, 0x5C8CFF}  // Cyan
    };

    public static void rect(MatrixStack ms, int x, int y, int w, int h, int color) {
        AbstractGui.fill(ms, x, y, x + w, y + h, color);
    }

    public static void rounded(MatrixStack ms, int x, int y, int w, int h, int r, int color) {
        if (r * 2 > Math.min(w, h)) r = Math.min(w, h) / 2;
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.ceil(r - Math.sqrt(r * r - dy * dy));
            AbstractGui.fill(ms, x + inset, y + i, x + w - inset, y + i + 1, color);
            AbstractGui.fill(ms, x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
        AbstractGui.fill(ms, x, y + r, x + w, y + h - r, color);
    }

    /** Панель HUD: стиль берётся из Custom HUD. */
    public static void panel(MatrixStack ms, int x, int y, int w, int h, float a) {
        int style = ModuleManager.HUD_STYLE.index;
        int r = style == 1 ? 0 : (int) ModuleManager.HUD_RADIUS.value;
        float op = ModuleManager.HUD_OPACITY.value * a;
        int bg = 0x10152A;
        if (style == 2) { bg = 0x2A3354; op *= 0.65f; }
        // мягкая тень
        if (style != 1) rounded(ms, x - 1, y - 1, w + 2, h + 2, r + 1, alpha(0x000000, 0.22f * a));
        rounded(ms, x, y, w, h, r, alpha(bg, op));
        // лёгкий блик сверху
        if (h > 8) {
            int top = Math.max(2, Math.min(h / 2, 8));
            gradientQuad(ms, x + r, y + 1, Math.max(1, w - 2 * r), top,
                    alpha(0xFFFFFF, 0.07f * a), alpha(0xFFFFFF, 0.07f * a), alpha(0xFFFFFF, 0f), alpha(0xFFFFFF, 0f));
        }
        if (style == 3) {
            int c = alpha(theme(0f), a);
            rect(ms, x, y, w, 1, c);
            rect(ms, x, y + h - 1, w, 1, c);
            rect(ms, x, y, 1, h, c);
            rect(ms, x + w - 1, y, 1, h, c);
        }
    }

    /** Свечение вокруг прямоугольника (несколько полупрозрачных слоёв). */
    public static void glow(MatrixStack ms, int x, int y, int w, int h, int r, int rgb, float a) {
        for (int i = 3; i >= 1; i--)
            rounded(ms, x - i, y - i, w + 2 * i, h + 2 * i, r + i, alpha(rgb, a * 0.10f / i));
    }

    /** Горизонтальный градиент c1 -> c2 (ARGB). */
    public static void hgrad(MatrixStack ms, int x, int y, int w, int h, int c1, int c2) {
        gradientQuad(ms, x, y, w, h, c1, c2, c2, c1);
    }

    /** Вертикальный градиент c1 (сверху) -> c2 (снизу). */
    public static void vgrad(MatrixStack ms, int x, int y, int w, int h, int c1, int c2) {
        gradientQuad(ms, x, y, w, h, c1, c1, c2, c2);
    }

    private static void vtx(BufferBuilder b, Matrix4f m, float x, float y, int c) {
        b.vertex(m, x, y, 0f).color((c >> 16) & 255, (c >> 8) & 255, c & 255, (c >>> 24) & 255).endVertex();
    }

    /** Четырёхугольник с цветом в каждом углу (ARGB). */
    public static void gradientQuad(MatrixStack ms, int x, int y, int w, int h, int tl, int tr, int br, int bl) {
        Matrix4f m = ms.last().pose();
        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.disableAlphaTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.shadeModel(7425);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuilder();
        b.begin(7, DefaultVertexFormats.POSITION_COLOR);
        vtx(b, m, x + w, y, tr);
        vtx(b, m, x, y, tl);
        vtx(b, m, x, y + h, bl);
        vtx(b, m, x + w, y + h, br);
        t.end();
        RenderSystem.shadeModel(7424);
        RenderSystem.disableBlend();
        RenderSystem.enableAlphaTest();
        RenderSystem.enableTexture();
    }

    public static void check(MatrixStack ms, int x, int y, int col) {
        line(ms, x + 2, y + 4, x + 4, y + 6, 1, col);
        line(ms, x + 4, y + 6, x + 7, y + 2, 1, col);
    }

    public static void line(MatrixStack ms, float x1, float y1, float x2, float y2, int th, int color) {
        float dx = x2 - x1, dy = y2 - y1;
        int steps = (int) Math.max(Math.abs(dx), Math.abs(dy));
        if (steps == 0) steps = 1;
        for (int i = 0; i <= steps; i++) {
            int x = Math.round(x1 + dx * i / steps), y = Math.round(y1 + dy * i / steps);
            AbstractGui.fill(ms, x, y, x + th, y + th, color);
        }
    }

    public static int alpha(int rgb, float a) {
        // Minecraft рисует текст с альфой <= 3 полностью непрозрачным, поэтому минимум 4
        int al = Math.max(4, (int) (255 * Math.max(0f, Math.min(1f, a))));
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    public static int lerpColor(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static int rgb(float r, float g, float b) {
        return ((int) r << 16) | ((int) g << 8) | (int) b;
    }

    /** Основной цвет темы (Custom Colors). */
    public static int theme(float offset) {
        int idx = ModuleManager.CC_PRESET.index;
        if (idx == 7) return rainbow(offset);
        int c1, c2;
        if (idx == 6) {
            c1 = ModuleManager.CC_COLOR1.rgb();
            c2 = ModuleManager.CC_COLOR2.rgb();
        } else {
            c1 = PAL[idx][0];
            c2 = PAL[idx][1];
        }
        float p = (float) (Math.sin((System.currentTimeMillis() / 900.0) + offset * 6.0) * 0.5 + 0.5);
        return 0xFF000000 | lerpColor(c1, c2, p);
    }

    public static int rainbow(float offset) {
        float h = ((System.currentTimeMillis() / 20f) % 360f) / 360f + offset;
        return 0xFF000000 | MathHelper.hsvToRgb(h - (float) Math.floor(h), 0.65f, 1f);
    }

    /** 0 Theme, 1 Rainbow, 2 White, 3 Red, 4 Green. */
    public static int pick(int mode, float off) {
        switch (mode) {
            case 0: return theme(off);
            case 1: return rainbow(off);
            case 2: return 0xFFFFFFFF;
            case 3: return 0xFFFF4040;
            default: return 0xFF40FF70;
        }
    }
}
