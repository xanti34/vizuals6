package visuals;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.StringTextComponent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ClickGuiScreen extends Screen {
    private static final int W = 118, HEAD = 22, ROW = 17, GAP = 8, TOP = 24, PAD = 8;
    private static final int SV_W = 80, SV_H = 46, HUE_W = 10;
    private static final int D_NONE = 0, D_NUM = 1, D_SV = 2, D_HUE = 3;

    private float open = 0f;
    private long last = System.nanoTime();
    private float scroll = 0f;

    private int dragKind = D_NONE;
    private Setting.Num dragNum;
    private Setting.Color dragColor;
    private int dragX, dragY, dragW, dragH;

    private HudElement dragEl;
    private int dragMX, dragMY, dragDX, dragDY;

    private Module binding;

    public ClickGuiScreen() { super(new StringTextComponent("Kinetic Visuals")); }

    @Override public boolean isPauseScreen() { return false; }

    // ---------- геометрия ----------
    private int cats() { return Module.Category.values().length; }
    private float totalW() { return cats() * W + (cats() - 1) * GAP; }
    private float fit() { return Math.min(1f, (width - 8) / totalW()); }
    private int startX() { return (int) (width / 2f - totalW() / 2f); }
    private int vx(double mx) { return (int) ((mx - width / 2.0) / fit() + width / 2.0); }
    private int vy(double my) { return (int) (my / fit()); }
    private int top() { return TOP + (int) scroll; }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Раскладка чипов режимов: {x, y, w, индекс}, y относительно первой строки чипов. */
    private List<int[]> chips(Setting.Mode md) {
        List<int[]> l = new ArrayList<>();
        int max = W - 2 * PAD, cx = 0, row = 0;
        for (int i = 0; i < md.modes.length; i++) {
            int w = font.width(md.modes[i]) + 8;
            if (cx > 0 && cx + w > max) { row++; cx = 0; }
            l.add(new int[]{cx, row * 13, w, i});
            cx += w + 3;
        }
        return l;
    }

    private int hOf(Setting s) {
        if (s instanceof Setting.Mode) {
            List<int[]> c = chips((Setting.Mode) s);
            int rows = c.isEmpty() ? 1 : c.get(c.size() - 1)[1] / 13 + 1;
            return 13 + rows * 13 + 1;
        }
        return s.height();
    }

    private int settingsHeight(Module m) {
        int h = 0;
        for (Setting s : m.settings) h += hOf(s);
        return h;
    }

    private int panelHeight(List<Module> mods) {
        int h = HEAD + 3;
        for (Module m : mods) {
            h += ROW;
            if (m.expanded) h += settingsHeight(m) + 3;
        }
        return h + 3;
    }

    private void clampScroll() {
        int maxH = 0;
        for (Module.Category c : Module.Category.values()) maxH = Math.max(maxH, panelHeight(ModuleManager.of(c)));
        float limit = Math.min(0f, (height / fit()) - (TOP + maxH + 14));
        scroll = Math.max(limit, Math.min(0f, scroll));
    }

    // ---------- отрисовка ----------
    @Override
    public void render(MatrixStack ms, int mx, int my, float pt) {
        long now = System.nanoTime();
        float dt = Math.min((now - last) / 1_000_000_000f, 0.1f);
        last = now;
        open += (1f - open) * (1f - (float) Math.pow(0.0005, dt));
        float o = Math.min(open, 1f);
        clampScroll();

        Render2D.rect(ms, 0, 0, width, height, Render2D.alpha(0x04060D, 0.6f * o));

        if (ModuleManager.DRAG_DROP.enabled) {
            for (HudElement el : HudElement.ALL) {
                if (!el.visible) continue;
                int c = Render2D.alpha(Render2D.theme(0f), (el == dragEl ? 0.9f : 0.4f) * o);
                Render2D.rect(ms, el.x - 1, el.y - 1, el.w + 2, 1, c);
                Render2D.rect(ms, el.x - 1, el.y + el.h, el.w + 2, 1, c);
                Render2D.rect(ms, el.x - 1, el.y - 1, 1, el.h + 2, c);
                Render2D.rect(ms, el.x + el.w, el.y - 1, 1, el.h + 2, c);
            }
        }

        brand(ms, o);

        float s = 0.93f + 0.07f * Ease.outBack(o);
        float fit = fit();
        ms.pushPose();
        ms.translate(width / 2f, height / 2f, 0);
        ms.scale(s, s, 1f);
        ms.translate(-width / 2f, -height / 2f, 0);
        ms.translate(width / 2f, 0, 0);
        ms.scale(fit, fit, 1f);
        ms.translate(-width / 2f, 0, 0);

        walk(ms, vx(mx), vy(my), -1, true, o);
        ms.popPose();

        String hint = binding != null
                ? "Press a key for " + binding.name + "   (Esc - clear)"
                : "LMB toggle  \u00B7  RMB settings  \u00B7  MMB bind key  \u00B7  Wheel scroll  \u00B7  Drag HUD";
        font.drawShadow(ms, hint, width / 2f - font.width(hint) / 2f, height - 12, Render2D.alpha(0x9AA5C8, o));
        super.render(ms, mx, my, pt);
    }

    private void brand(MatrixStack ms, float o) {
        String t = "KINETIC VISUALS";
        int total = 0;
        for (int i = 0; i < t.length(); i++) total += font.width(String.valueOf(t.charAt(i))) + 1;
        int cx = (int) (width / 2f - total / 2f);
        int y = 8 - (int) ((1f - o) * 8);
        for (int i = 0; i < t.length(); i++) {
            String c = String.valueOf(t.charAt(i));
            font.drawShadow(ms, c, cx, y, Render2D.alpha(Render2D.theme(i * 0.07f), o));
            cx += font.width(c) + 1;
        }
    }

    private boolean walk(MatrixStack ms, int mx, int my, int button, boolean draw, float o) {
        int x = startX();
        int accent = Render2D.theme(0f);
        for (Module.Category cat : Module.Category.values()) {
            List<Module> mods = ModuleManager.of(cat);
            int ph = panelHeight(mods);
            int top = top();

            if (draw) {
                Render2D.glow(ms, x - 1, top - 1, W + 2, ph + 2, 7, accent, 0.5f * o);
                Render2D.rounded(ms, x - 1, top - 1, W + 2, ph + 2, 7, Render2D.alpha(0x2C365A, 0.85f * o));
                Render2D.rounded(ms, x, top, W, ph, 6, Render2D.alpha(0x131929, 0.96f * o));
                Render2D.rounded(ms, x, top, W, HEAD, 6, Render2D.alpha(0x1A2238, 0.98f * o));
                Render2D.rect(ms, x, top + HEAD - 6, W, 6, Render2D.alpha(0x1A2238, 0.98f * o));
                String title = cat.title.toUpperCase(Locale.ROOT);
                font.drawShadow(ms, title, x + W / 2f - font.width(title) / 2f, top + 7, Render2D.alpha(0xFFFFFF, o));
                Render2D.hgrad(ms, x + 8, top + HEAD - 1, W - 16, 1,
                        Render2D.alpha(accent, o), Render2D.alpha(Render2D.theme(0.5f), o));
            }

            int cy = top + HEAD + 3;
            for (Module m : mods) {
                if (draw) {
                    drawModule(ms, m, x, cy, mx, my, accent, o);
                } else if (in(mx, my, x, cy, W, ROW)) {
                    if (button == 0) {
                        if (m.alwaysOn) m.expanded = !m.expanded; else m.toggle();
                    } else if (button == 1 && !m.settings.isEmpty()) {
                        m.expanded = !m.expanded;
                    } else if (button == 2 && !m.alwaysOn) {
                        binding = m;
                    }
                    return true;
                }
                cy += ROW;

                if (m.expanded) {
                    int block = settingsHeight(m);
                    if (draw) Render2D.rect(ms, x + 4, cy, W - 8, block + 2, Render2D.alpha(0x0E1322, 0.8f * o));
                    cy += 1;
                    for (Setting st : m.settings) {
                        int sh = hOf(st);
                        if (draw) drawSetting(ms, st, x, cy, sh, accent, o);
                        else if (in(mx, my, x, cy, W, sh)) { clickSetting(st, mx, my, x, cy, button); return true; }
                        cy += sh;
                    }
                    cy += 2;
                }
            }
            x += W + GAP;
        }
        return false;
    }

    private void drawModule(MatrixStack ms, Module m, int x, int cy, int mx, int my, int accent, float o) {
        boolean hov = in(mx, my, x, cy, W, ROW);
        if (hov) Render2D.rounded(ms, x + 3, cy, W - 6, ROW - 1, 3, Render2D.alpha(0xFFFFFF, 0.06f * o));
        if (m.anim > 0.01f && !m.alwaysOn)
        {
            Render2D.rounded(ms, x + 3, cy, W - 6, ROW - 1, 3, Render2D.alpha(accent, 0.14f * m.anim * o));
            Render2D.rounded(ms, x + 3, cy + 3, 2, ROW - 7, 1, Render2D.alpha(accent, m.anim * o));
        }

        int light = Render2D.lerpColor(accent & 0xFFFFFF, 0xFFFFFF, 0.2f);
        int tc = m.alwaysOn ? 0xDDE3F5 : Render2D.lerpColor(0xD5DAEA, light, m.anim);
        String label = binding == m ? "..." : m.name;
        font.drawShadow(ms, label, x + 10, cy + 5, Render2D.alpha(tc, o));

        int rx = x + W - 10;
        if (!m.settings.isEmpty()) {
            font.drawShadow(ms, m.expanded ? "v" : ">", rx - 2, cy + 5, Render2D.alpha(0x8A94B8, o));
            rx -= 12;
        }
        if (m.key != 0 && binding != m) {
            String tag = "[" + Keys.name(m.key) + "]";
            font.drawShadow(ms, tag, rx - font.width(tag), cy + 5, Render2D.alpha(0x8A94B8, o));
        }
    }

    private void drawSetting(MatrixStack ms, Setting st, int x, int cy, int sh, int accent, float o) {
        int txt = Render2D.alpha(0xC8D0EA, o);
        int track = Render2D.alpha(0x252E4A, o);

        if (st instanceof Setting.Bool) {
            Setting.Bool b = (Setting.Bool) st;
            font.drawShadow(ms, b.name, x + PAD, cy + 3, txt);
            int bx = x + W - PAD - 9, by = cy + 2;
            Render2D.rounded(ms, bx, by, 9, 9, 2, b.value ? Render2D.alpha(accent, o) : track);
            if (b.value) Render2D.check(ms, bx, by, Render2D.alpha(0xFFFFFF, o));
        } else if (st instanceof Setting.Mode) {
            Setting.Mode md = (Setting.Mode) st;
            font.drawShadow(ms, md.name, x + PAD, cy + 2, Render2D.alpha(0xA8B2D0, o));
            for (int[] c : chips(md)) {
                boolean sel = c[3] == md.index;
                int cx = x + PAD + c[0], cyy = cy + 13 + c[1];
                Render2D.rounded(ms, cx, cyy, c[2], 11, 3, sel ? Render2D.alpha(accent, o) : Render2D.alpha(0x1E2640, o));
                font.drawShadow(ms, md.modes[c[3]], cx + 4, cyy + 2, Render2D.alpha(sel ? 0xFFFFFF : 0x9AA5C8, o));
            }
        } else if (st instanceof Setting.Num) {
            Setting.Num n = (Setting.Num) st;
            font.drawShadow(ms, n.name, x + PAD, cy + 2, txt);
            String v = n.text();
            int vw = font.width(v) + 6;
            Render2D.rounded(ms, x + W - PAD - vw, cy + 1, vw, 10, 3, Render2D.alpha(accent, o));
            font.drawShadow(ms, v, x + W - PAD - vw + 3, cy + 2, Render2D.alpha(0xFFFFFF, o));
            int tw = W - 2 * PAD;
            int fill = (int) (tw * n.t());
            Render2D.rounded(ms, x + PAD, cy + 16, tw, 3, 1, track);
            Render2D.rounded(ms, x + PAD, cy + 16, Math.max(2, fill), 3, 1, Render2D.alpha(accent, o));
            Render2D.rounded(ms, x + PAD + fill - 3, cy + 14, 6, 7, 3, Render2D.alpha(0xFFFFFF, o));
        } else if (st instanceof Setting.Action) {
            Render2D.rounded(ms, x + PAD, cy + 1, W - 2 * PAD, sh - 2, 3, Render2D.alpha(accent, 0.3f * o));
            font.drawShadow(ms, st.name, x + W / 2f - font.width(st.name) / 2f, cy + 4, Render2D.alpha(0xFFFFFF, o));
        } else if (st instanceof Setting.Color) {
            Setting.Color c = (Setting.Color) st;
            font.drawShadow(ms, c.name, x + PAD, cy + 2, txt);
            int sx = x + PAD, sy = cy + 12;
            int hue = 0xFF000000 | net.minecraft.util.math.MathHelper.hsvToRgb(c.h, 1f, 1f);
            // квадрат: белый -> оттенок слева направо, прозрачный -> чёрный сверху вниз
            Render2D.gradientQuad(ms, sx, sy, SV_W, SV_H, 0xFFFFFFFF, hue, hue, 0xFFFFFFFF);
            Render2D.gradientQuad(ms, sx, sy, SV_W, SV_H, 0x00000000, 0x00000000, 0xFF000000, 0xFF000000);
            int px = sx + (int) (c.s * (SV_W - 1)), py = sy + (int) ((1f - c.v) * (SV_H - 1));
            Render2D.rect(ms, px - 2, py - 2, 5, 5, Render2D.alpha(0x000000, o));
            Render2D.rect(ms, px - 1, py - 1, 3, 3, Render2D.alpha(0xFFFFFF, o));
            // полоса оттенка
            int hx = sx + SV_W + 6;
            for (int i = 0; i < 6; i++) {
                int y0 = sy + i * SV_H / 6, y1 = sy + (i + 1) * SV_H / 6;
                int c0 = 0xFF000000 | net.minecraft.util.math.MathHelper.hsvToRgb(i / 6f, 1f, 1f);
                int c1 = 0xFF000000 | net.minecraft.util.math.MathHelper.hsvToRgb((i + 1) / 6f, 1f, 1f);
                Render2D.gradientQuad(ms, hx, y0, HUE_W, y1 - y0, c0, c0, c1, c1);
            }
            int hy = sy + (int) (c.h * (SV_H - 1));
            Render2D.rect(ms, hx - 1, hy - 1, HUE_W + 2, 3, Render2D.alpha(0xFFFFFF, o));
        }
    }

    // ---------- ввод ----------
    private void clickSetting(Setting st, int mx, int my, int px, int cy, int button) {
        if (st instanceof Setting.Bool) {
            if (button == 0) ((Setting.Bool) st).value ^= true;
        } else if (st instanceof Setting.Mode) {
            Setting.Mode md = (Setting.Mode) st;
            if (button == 0) {
                for (int[] c : chips(md)) {
                    if (in(mx, my, px + PAD + c[0], cy + 13 + c[1], c[2], 11)) { md.index = c[3]; return; }
                }
            }
        } else if (st instanceof Setting.Num) {
            if (button == 0) {
                dragKind = D_NUM;
                dragNum = (Setting.Num) st;
                dragX = px + PAD;
                dragW = W - 2 * PAD;
                updateDrag(mx, my);
            }
        } else if (st instanceof Setting.Action) {
            if (button == 0) ((Setting.Action) st).run();
        } else if (st instanceof Setting.Color) {
            if (button != 0) return;
            Setting.Color c = (Setting.Color) st;
            int sx = px + PAD, sy = cy + 12, hx = sx + SV_W + 6;
            if (in(mx, my, sx, sy, SV_W, SV_H)) {
                dragKind = D_SV; dragColor = c;
                dragX = sx; dragY = sy; dragW = SV_W; dragH = SV_H;
                updateDrag(mx, my);
            } else if (in(mx, my, hx - 2, sy, HUE_W + 4, SV_H)) {
                dragKind = D_HUE; dragColor = c;
                dragX = hx; dragY = sy; dragW = HUE_W; dragH = SV_H;
                updateDrag(mx, my);
            }
        }
    }

    private static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }

    private void updateDrag(int vmx, int vmy) {
        switch (dragKind) {
            case D_NUM: {
                float t = clamp01((vmx - dragX) / (float) dragW);
                dragNum.set(dragNum.min + t * (dragNum.max - dragNum.min));
                break;
            }
            case D_SV:
                dragColor.s = clamp01((vmx - dragX) / (float) dragW);
                dragColor.v = 1f - clamp01((vmy - dragY) / (float) dragH);
                break;
            case D_HUE:
                dragColor.h = Math.min(0.999f, clamp01((vmy - dragY) / (float) dragH));
                break;
            default:
                break;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (binding != null) { binding = null; return true; }
        if (walk(null, vx(mx), vy(my), button, false, 1f)) return true;

        if (ModuleManager.DRAG_DROP.enabled) {
            for (int i = HudElement.ALL.size() - 1; i >= 0; i--) {
                HudElement el = HudElement.ALL.get(i);
                if (!el.hit((int) mx, (int) my)) continue;
                if (button == 1) { el.dx = 0; el.dy = 0; return true; }
                if (button == 0) {
                    dragEl = el;
                    dragMX = (int) mx; dragMY = (int) my;
                    dragDX = el.dx; dragDY = el.dy;
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double ddx, double ddy) {
        if (dragKind != D_NONE) { updateDrag(vx(mx), vy(my)); return true; }
        if (dragEl != null) {
            int nx = dragDX + (int) mx - dragMX;
            int ny = dragDY + (int) my - dragMY;
            int baseX = dragEl.x - dragEl.dx, baseY = dragEl.y - dragEl.dy;
            int absX = Math.max(0, Math.min(width - dragEl.w, baseX + nx));
            int absY = Math.max(0, Math.min(height - dragEl.h, baseY + ny));
            dragEl.dx = absX - baseX;
            dragEl.dy = absY - baseY;
            return true;
        }
        return super.mouseDragged(mx, my, button, ddx, ddy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragKind = D_NONE;
        dragNum = null;
        dragColor = null;
        dragEl = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll += (float) delta * 14f;
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (binding != null) {
            boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_RIGHT_SHIFT;
            binding.key = clear ? 0 : key;
            DynamicIsland.push(clear ? binding.name + " unbound" : binding.name + " [" + Keys.name(key) + "]");
            binding = null;
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        Config.save("auto");
        super.onClose();
    }
}
