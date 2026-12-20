package visuals;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.network.play.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.EffectInstance;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class HudRenderer {
    private static final Item[] CD_ITEMS = {
            Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE,
            Items.CHORUS_FRUIT, Items.SHIELD, Items.TOTEM_OF_UNDYING
    };

    private static float bps = 0f;
    private static int frames = 0, fps = 0;
    private static long fpsT = System.currentTimeMillis();
    private static float thAnim = 0f, thHp = 0f, pcHp = -1f;
    private static Entity thEntity;

    public static void render(MatrixStack ms) {
        for (Module m : ModuleManager.ALL) m.update();
        for (HudElement el : HudElement.ALL) el.visible = false;

        frames++;
        long now = System.currentTimeMillis();
        if (now - fpsT >= 500) {
            fps = (int) (frames * 1000L / (now - fpsT));
            frames = 0;
            fpsT = now;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        FontRenderer f = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        CrosshairRenderer.render(ms, mc, sw, sh);
        playerCard(ms, mc, f);
        watermark(ms, mc, f, sw);
        arrayList(ms, f, sw);
        fpsDisplay(ms, f);
        pingDisplay(ms, mc, f);
        keybinds(ms, f);
        info(ms, mc, f, sh);
        potions(ms, mc, f, sh);
        armor(ms, mc, f, sw, sh);
        cooldowns(ms, mc, sw, sh);
        targetHud(ms, mc, f, sw, sh);
        DynamicIsland.render(ms, mc, f, sw);
    }

    private static int[] place(HudElement el, int bx, int by, int w, int h) {
        int x = bx + el.dx, y = by + el.dy;
        el.set(x, y, w, h);
        return new int[]{x, y};
    }

    /** Голова игрока (лицо + второй слой). Для не-игроков — тёмный квадрат с буквой. */
    private static void head(MatrixStack ms, Minecraft mc, FontRenderer f, Entity en, int x, int y, int size, float a) {
        if (en instanceof AbstractClientPlayerEntity) {
            ResourceLocation loc = ((AbstractClientPlayerEntity) en).getSkinTextureLocation();
            mc.getTextureManager().bind(loc);
            RenderSystem.enableBlend();
            RenderSystem.color4f(1f, 1f, 1f, a);
            AbstractGui.blit(ms, x, y, size, size, 8f, 8f, 8, 8, 64, 64);
            AbstractGui.blit(ms, x, y, size, size, 40f, 8f, 8, 8, 64, 64);
            RenderSystem.color4f(1f, 1f, 1f, 1f);
        } else {
            Render2D.rounded(ms, x, y, size, size, 3, Render2D.alpha(0x232B45, a));
            String s = en.getName().getString();
            s = s.isEmpty() ? "?" : s.substring(0, 1).toUpperCase(Locale.ROOT);
            f.drawShadow(ms, s, x + size / 2f - f.width(s) / 2f, y + size / 2f - 4, Render2D.alpha(0xFFFFFF, a));
        }
    }

    private static void hpBar(MatrixStack ms, int x, int y, int w, float frac, float a) {
        Render2D.rounded(ms, x, y, w, 4, 2, Render2D.alpha(0x232B45, a));
        Render2D.rounded(ms, x, y, Math.max(3, (int) (w * Math.max(0f, Math.min(1f, frac)))), 4, 2,
                Render2D.alpha(Render2D.theme(0f), a));
    }

    // ---------------- Player Card ----------------
    private static void playerCard(MatrixStack ms, Minecraft mc, FontRenderer f) {
        Module m = ModuleManager.PLAYER_CARD;
        if (m.anim < 0.01f) return;
        float e = Ease.outCubic(m.anim);

        float hp = mc.player.getHealth(), max = Math.max(1f, mc.player.getMaxHealth());
        if (pcHp < 0f) pcHp = hp;
        pcHp += (hp - pcHp) * 0.15f;

        String name = Streamer.self(mc.player.getName().getString());
        int w = Math.max(112, f.width(name) + 42), h = 32;
        int[] p = place(HudElement.PLAYER, (int) (5 - (1f - e) * (w + 10)), 5, w, h);
        Render2D.panel(ms, p[0], p[1], w, h, e);
        head(ms, mc, f, mc.player, p[0] + 4, p[1] + 4, 24, e);
        f.drawShadow(ms, name, p[0] + 33, p[1] + 5, Render2D.alpha(0xFFFFFF, e));
        f.drawShadow(ms, String.format(Locale.ROOT, "HP: %.1f", hp), p[0] + 33, p[1] + 15, Render2D.alpha(0xA8B2D0, e));
        hpBar(ms, p[0] + 33, p[1] + 25, w - 38, pcHp / max, e);
    }

    // ---------------- Watermark ----------------
    private static void watermark(MatrixStack ms, Minecraft mc, FontRenderer f, int sw) {
        Module m = ModuleManager.WATERMARK;
        if (m.anim < 0.01f) return;
        float e = Ease.outCubic(m.anim);

        String brand = "Kinetic Visuals";
        String rest = "  \u00B7  " + Streamer.self(mc.player.getName().getString()) + "  \u00B7  " + fps + " fps";
        int w = f.width(brand) + f.width(rest) + 14;
        int[] p = place(HudElement.WATERMARK, sw / 2 - w / 2, (int) (24 - (1f - e) * 20), w, 14);
        Render2D.panel(ms, p[0], p[1], w, 14, e);

        int cx = p[0] + 7;
        for (int i = 0; i < brand.length(); i++) {
            String c = String.valueOf(brand.charAt(i));
            f.drawShadow(ms, c, cx, p[1] + 3, Render2D.alpha(Render2D.theme(i * 0.12f), e));
            cx += f.width(c);
        }
        f.drawShadow(ms, rest, cx, p[1] + 3, Render2D.alpha(0xA8B2D0, e));
        if (ModuleManager.HUD_ACCENT.value)
            Render2D.hgrad(ms, p[0] + 3, p[1] + 14 - 1, w - 6, 1,
                    Render2D.alpha(Render2D.theme(0f), e), Render2D.alpha(Render2D.theme(0.5f), e));
    }

    // ---------------- ArrayList ----------------
    private static int listWidth(FontRenderer f, Module m) {
        String suf = ModuleManager.suffix(m);
        return f.width(m.name) + (suf == null ? 0 : f.width(suf) + 4);
    }

    private static void arrayList(MatrixStack ms, FontRenderer f, int sw) {
        Module hud = ModuleManager.ARRAYLIST;
        if (hud.anim < 0.01f) return;

        List<Module> list = new ArrayList<>();
        for (Module m : ModuleManager.ALL) if (!m.alwaysOn && (m.enabled || m.anim > 0.01f)) list.add(m);
        list.sort(Comparator.comparingInt((Module m) -> listWidth(f, m)).reversed());

        HudElement el = HudElement.ARRAYLIST;
        int y0 = 5 + el.dy, y = y0, i = 0, maxW = 20;
        for (Module m : list) {
            float e = Ease.outCubic(m.anim) * hud.anim;
            String suf = ModuleManager.suffix(m);
            int w = listWidth(f, m) + 8;
            maxW = Math.max(maxW, w);
            int x = (int) (sw - 4 - w * e) + el.dx;
            int col = Render2D.theme(i * 0.15f);

            Render2D.panel(ms, x, y, w, 12, e);
            if (ModuleManager.HUD_ACCENT.value) Render2D.vgrad(ms, x + w - 2, y + 1, 2, 10, Render2D.alpha(col, e), Render2D.alpha(Render2D.theme((i + 1) * 0.15f), e));
            f.drawShadow(ms, m.name, x + 4, y + 2, Render2D.alpha(col, e));
            if (suf != null) f.drawShadow(ms, suf, x + 4 + f.width(m.name) + 4, y + 2, Render2D.alpha(0xA8B2D0, e));
            y += (int) (14 * Math.min(m.anim * hud.anim, 1f));
            i++;
        }
        el.set(sw - 4 - maxW + el.dx, y0, maxW, Math.max(12, y - y0));
    }

    // ---------------- FPS / Ping ----------------
    private static int valueColor(boolean byValue, int v, int good, int mid, boolean higherBetter) {
        if (!byValue) return 0xFFE0E6F5;
        boolean g = higherBetter ? v >= good : v <= good;
        boolean md = higherBetter ? v >= mid : v <= mid;
        return g ? 0xFF5CFF7A : (md ? 0xFFFFD05C : 0xFFFF5C5C);
    }

    private static void badge(MatrixStack ms, FontRenderer f, HudElement el, int bx, int by,
                              String label, String value, int vcol, float e) {
        int w = f.width(label) + f.width(value) + 14;
        int[] p = place(el, (int) (bx - (1f - e) * (w + 10)), by, w, 14);
        Render2D.panel(ms, p[0], p[1], w, 14, e);
        f.drawShadow(ms, label, p[0] + 5, p[1] + 3, Render2D.alpha(0xA8B2D0, e));
        f.drawShadow(ms, value, p[0] + 9 + f.width(label), p[1] + 3, vcol);
    }

    private static void fpsDisplay(MatrixStack ms, FontRenderer f) {
        Module m = ModuleManager.FPS_DISPLAY;
        if (m.anim < 0.01f) return;
        badge(ms, f, HudElement.FPS, 5, 40, "FPS", String.valueOf(fps),
                valueColor(ModuleManager.FPS_COLOR.value, fps, 60, 30, true), Ease.outCubic(m.anim));
    }

    private static void pingDisplay(MatrixStack ms, Minecraft mc, FontRenderer f) {
        Module m = ModuleManager.PING_DISPLAY;
        if (m.anim < 0.01f) return;
        int ping = 0;
        if (mc.getConnection() != null) {
            NetworkPlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) ping = info.getLatency();
        }
        String val = (ping <= 0 && mc.getSingleplayerServer() != null) ? "Local" : ping + " ms";
        badge(ms, f, HudElement.PING, 5, 57, "Ping", val,
                valueColor(ModuleManager.PING_COLOR.value, ping, 60, 150, false), Ease.outCubic(m.anim));
    }

    // ---------------- Keybinds ----------------
    private static void keybinds(MatrixStack ms, FontRenderer f) {
        Module m = ModuleManager.KEYBINDS;
        if (m.anim < 0.01f) return;
        List<Module> bound = new ArrayList<>();
        for (Module x : ModuleManager.ALL) if (x.key != 0) bound.add(x);
        if (bound.isEmpty()) return;
        float e = Ease.outCubic(m.anim);

        int w = f.width("Keybinds") + 20;
        for (Module x : bound) w = Math.max(w, f.width(x.name) + f.width("[" + Keys.name(x.key) + "]") + 20);
        int h = 17 + bound.size() * 12;
        int[] p = place(HudElement.KEYBINDS, (int) (5 - (1f - e) * (w + 10)), 74, w, h);
        Render2D.panel(ms, p[0], p[1], w, h, e);
        f.drawShadow(ms, "Keybinds", p[0] + 7, p[1] + 4, Render2D.alpha(Render2D.theme(0f), e));
        int y = p[1] + 16;
        for (Module x : bound) {
            String tag = "[" + Keys.name(x.key) + "]";
            int col = x.enabled ? Render2D.theme(0.2f) : 0xFFE0E6F5;
            f.drawShadow(ms, x.name, p[0] + 7, y, Render2D.alpha(col, e));
            f.drawShadow(ms, tag, p[0] + w - 7 - f.width(tag), y, Render2D.alpha(0xA8B2D0, e));
            y += 12;
        }
    }

    // ---------------- Info ----------------
    private static void info(MatrixStack ms, Minecraft mc, FontRenderer f, int sh) {
        Module m = ModuleManager.INFO;
        if (m.anim < 0.01f) return;
        float e = Ease.outCubic(m.anim);

        List<String> lines = new ArrayList<>();
        boolean hideXyz = ModuleManager.STREAMER.enabled && ModuleManager.ST_COORDS.value;
        if (ModuleManager.INFO_COORDS.value)
            lines.add(hideXyz ? "XYZ: hidden" : String.format(Locale.ROOT, "XYZ: %d  %d  %d",
                    (int) Math.floor(mc.player.getX()), (int) Math.floor(mc.player.getY()), (int) Math.floor(mc.player.getZ())));
        if (ModuleManager.INFO_BPS.value) {
            double dx = mc.player.getX() - mc.player.xo, dz = mc.player.getZ() - mc.player.zo;
            bps += ((float) (Math.sqrt(dx * dx + dz * dz) * 20.0) - bps) * 0.1f;
            lines.add(String.format(Locale.ROOT, "Speed: %.1f b/s", bps));
        }
        if (ModuleManager.INFO_DIR.value) {
            String d = mc.player.getDirection().getName();
            lines.add("Facing: " + d.substring(0, 1).toUpperCase(Locale.ROOT) + d.substring(1));
        }
        if (lines.isEmpty()) return;

        int w = 0;
        for (String s : lines) w = Math.max(w, f.width(s));
        w += 10;
        int h = lines.size() * 11 + 5;
        int[] p = place(HudElement.INFO, (int) (5 - (1f - e) * (w + 10)), sh - h - 5, w, h);
        Render2D.panel(ms, p[0], p[1], w, h, e);
        if (ModuleManager.HUD_ACCENT.value) Render2D.rect(ms, p[0], p[1] + 3, 1, h - 6, Render2D.theme(0.3f));
        int ty = p[1] + 4;
        for (String s : lines) {
            f.drawShadow(ms, s, p[0] + 5, ty, 0xFFE0E6F5);
            ty += 11;
        }
    }

    // ---------------- Potions ----------------
    private static void potions(MatrixStack ms, Minecraft mc, FontRenderer f, int sh) {
        Module m = ModuleManager.POTIONS;
        if (m.anim < 0.01f) return;
        Collection<EffectInstance> effs = mc.player.getActiveEffects();
        if (effs.isEmpty()) return;
        float e = Ease.outCubic(m.anim);

        List<String> names = new ArrayList<>(), times = new ArrayList<>();
        List<Integer> cols = new ArrayList<>();
        int maxW = 0;
        for (EffectInstance ef : effs) {
            String name = ef.getEffect().getDisplayName().getString() + " " + (ef.getAmplifier() + 1);
            int sec = ef.getDuration() / 20;
            String time = ef.getDuration() > 32000 ? "**" : String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60);
            names.add(name); times.add(time); cols.add(0xFF000000 | ef.getEffect().getColor());
            maxW = Math.max(maxW, f.width(name) + f.width(time) + 18);
        }
        int total = names.size() * 15 - 2;
        int[] p = place(HudElement.POTIONS, (int) (5 - (1f - e) * (maxW + 10)), sh / 2 - total / 2, maxW, total);
        int y = p[1];
        for (int i = 0; i < names.size(); i++) {
            Render2D.panel(ms, p[0], y, maxW, 13, e);
            Render2D.rect(ms, p[0], y + 2, 1, 9, cols.get(i));
            f.drawShadow(ms, names.get(i), p[0] + 5, y + 3, 0xFFE0E6F5);
            f.drawShadow(ms, times.get(i), p[0] + maxW - 5 - f.width(times.get(i)), y + 3, 0xFFA8B2D0);
            y += 15;
        }
    }

    // ---------------- Armor ----------------
    private static void armor(MatrixStack ms, Minecraft mc, FontRenderer f, int sw, int sh) {
        Module m = ModuleManager.ARMOR;
        if (m.anim < 0.01f) return;
        float e = Ease.outCubic(m.anim);
        int w = 4 * 18 + 6;
        int[] p = place(HudElement.ARMOR, (int) (sw - 4 - w + (1f - e) * (w + 10)), sh - 26, w, 22);
        Render2D.panel(ms, p[0], p[1], w, 22, e);
        for (int i = 0; i < 4; i++) {
            ItemStack st = mc.player.inventory.armor.get(3 - i);
            if (st.isEmpty()) continue;
            int ix = p[0] + 4 + i * 18, iy = p[1] + 3;
            mc.getItemRenderer().renderAndDecorateItem(st, ix, iy);
            mc.getItemRenderer().renderGuiItemDecorations(f, st, ix, iy);
        }
    }

    // ---------------- Cooldowns ----------------
    private static void cooldowns(MatrixStack ms, Minecraft mc, int sw, int sh) {
        Module m = ModuleManager.COOLDOWNS;
        if (m.anim < 0.01f || !ModuleManager.CD_ITEMS.value) return;

        List<ItemStack> stacks = new ArrayList<>();
        List<Float> vals = new ArrayList<>();
        for (Item it : CD_ITEMS) {
            float cd = mc.player.getCooldowns().getCooldownPercent(it, 0f);
            if (cd > 0.01f) { stacks.add(new ItemStack(it)); vals.add(cd); }
        }
        if (stacks.isEmpty()) return;

        int w = stacks.size() * 22 + 2;
        int[] p = place(HudElement.COOLDOWNS, sw / 2 - w / 2, sh - 64, w, 22);
        Render2D.panel(ms, p[0], p[1], w, 22, m.anim);
        for (int i = 0; i < stacks.size(); i++) {
            int ix = p[0] + 3 + i * 22, iy = p[1] + 3;
            mc.getItemRenderer().renderAndDecorateItem(stacks.get(i), ix, iy);
            int hh = (int) (16 * vals.get(i));
            ms.pushPose();
            ms.translate(0, 0, 250); // поверх предмета (предметы рисуются с z ~ 150)
            Render2D.rect(ms, ix, iy + 16 - hh, 16, hh, Render2D.alpha(0xFFFFFF, 0.4f));
            ms.popPose();
        }
    }

    // ---------------- Target HUD ----------------
    private static void targetHud(MatrixStack ms, Minecraft mc, FontRenderer f, int sw, int sh) {
        Module m = ModuleManager.TARGET_HUD;
        if (m.anim < 0.01f) return;

        int show = ModuleManager.TH_SHOW.index;
        LivingEntity t = null;
        Entity ch = mc.crosshairPickEntity;
        if ((show == 0 || show == 2) && ch instanceof LivingEntity && ch != mc.player) t = (LivingEntity) ch;
        if (t == null && (show == 0 || show == 1) && Combat.target instanceof LivingEntity && Combat.targetActive(5f))
            t = (LivingEntity) Combat.target;

        if (t != null) {
            if (thEntity != t) thHp = t.getHealth();
            thEntity = t;
            thAnim += (1f - thAnim) * 0.15f;
        } else {
            thAnim += (0f - thAnim) * 0.15f;
        }
        if (thAnim < 0.01f || !(thEntity instanceof LivingEntity)) return;

        LivingEntity le = (LivingEntity) thEntity;
        float maxHp = Math.max(1f, le.getMaxHealth());
        thHp += (le.getHealth() - thHp) * 0.12f;
        float e = Ease.outCubic(thAnim) * m.anim;

        boolean compact = ModuleManager.TH_STYLE.index == 1;
        String name = Streamer.other(le.getName().getString());
        int hs = compact ? 20 : 26;
        int w = Math.max(compact ? 100 : 124, f.width(name) + hs + 16);
        int h = compact ? 28 : 34;
        int[] p = place(HudElement.TARGET, sw / 2 + 22, sh / 2 + 18, w, h);

        Render2D.panel(ms, p[0], p[1], w, h, e);
        head(ms, mc, f, le, p[0] + 4, p[1] + 4, hs, e);
        int tx = p[0] + hs + 9;
        f.drawShadow(ms, name, tx, p[1] + 5, Render2D.alpha(0xFFFFFF, e));
        if (!compact)
            f.drawShadow(ms, String.format(Locale.ROOT, "HP: %.1f", Math.max(0f, le.getHealth())), tx, p[1] + 15,
                    Render2D.alpha(0xA8B2D0, e));
        hpBar(ms, tx, p[1] + h - 9, w - (tx - p[0]) - 5, thHp / maxHp, e);
    }
}
