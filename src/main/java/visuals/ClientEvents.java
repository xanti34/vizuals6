package visuals;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolItem;
import net.minecraft.util.Hand;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.DrawHighlightEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderBlockOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderNameplateEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ClientEvents {
    private boolean handPushed = false;
    private float zoomCur = 1f;
    private long zoomLast = System.nanoTime();
    private boolean fbActive = false;
    private double savedGamma = 1.0;
    private boolean wasSwinging = false;
    private boolean wasOnGround = true;

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getAction() == 1 && mc.screen == null && mc.player != null) {
            for (Module m : ModuleManager.ALL) {
                if (m.key != 0 && m.key == e.getKey()) m.toggle();
            }
        }
        while (Visuals.openGui != null && Visuals.openGui.consumeClick()) {
            if (mc.screen == null && mc.player != null) mc.setScreen(new ClickGuiScreen());
        }
    }

    @SubscribeEvent
    public void onOverlayPre(RenderGameOverlayEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        handPushed = false;
        if (e.getType() == RenderGameOverlayEvent.ElementType.CROSSHAIRS && ModuleManager.CROSSHAIR.enabled) {
            e.setCanceled(true);
        }
        boolean f3 = ModuleManager.STREAMER.enabled && ModuleManager.ST_F3.value && mc.options.renderDebug;
        if (f3 && (e.getType() == RenderGameOverlayEvent.ElementType.DEBUG
                || e.getType() == RenderGameOverlayEvent.ElementType.TEXT)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Diag.hud++;
        HudRenderer.render(e.getMatrixStack());
    }

    @SubscribeEvent
    public void onWorld(RenderWorldLastEvent e) {
        handPushed = false; // новый кадр
        Diag.world++;
        ChinaHat.render(e.getMatrixStack(), e.getPartialTicks());
        WorldEffects.render(e.getMatrixStack(), e.getPartialTicks());
    }

    @SubscribeEvent
    public void onHighlight(DrawHighlightEvent.HighlightBlock e) {
        Diag.highlight++;
        if (ModuleManager.BLOCK_OVERLAY.enabled && ModuleManager.BO_HIDE.value) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onHand(RenderHandEvent e) {
        Diag.hand++;
        MatrixStack ms = e.getMatrixStack();
        if (handPushed) { ms.popPose(); handPushed = false; }

        boolean pos = ModuleManager.CUSTOM_HAND.anim > 0.01f;
        float swing = e.getSwingProgress();
        Item it = e.getItemStack().getItem();
        int tg = ModuleManager.ANIM_TARGET.index;
        boolean okItem = tg == 2 || (tg == 0 && it instanceof SwordItem)
                || (tg == 1 && (it instanceof SwordItem || it instanceof ToolItem));
        boolean sword = ModuleManager.ANIMATIONS.enabled
                && e.getHand() == Hand.MAIN_HAND
                && swing > 0f
                && ModuleManager.ANIM_MODE.index != 13
                && okItem;
        if (!pos && !sword) return;

        ms.pushPose();
        handPushed = true;

        if (pos) {
            float a = ModuleManager.CUSTOM_HAND.anim;
            ms.translate(ModuleManager.HAND_X.value * a, ModuleManager.HAND_Y.value * a, ModuleManager.HAND_Z.value * a);
            float sc = 1f + (ModuleManager.HAND_SCALE.value - 1f) * a;
            ms.scale(sc, sc, sc);
            ms.mulPose(Vector3f.ZP.rotationDegrees(ModuleManager.HAND_ROT.value * a));
        }
        if (sword) {
            // вращаем вокруг позиции руки, а не вокруг центра экрана
            ms.translate(0.56, -0.52, -0.72);
            SwordAnim.apply(ms, swing, ModuleManager.ANIM_STRENGTH.value, ModuleManager.ANIM_MODE.index);
            ms.translate(-0.56, 0.52, 0.72);
        }
    }

    /** Клиентский клик атаки. AttackEntityEvent приходит на серверном потоке, поэтому не подходит. */
    @SubscribeEvent
    public void onClick(InputEvent.ClickInputEvent e) {
        if (!e.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        Entity pe = mc.crosshairPickEntity;
        if (pe instanceof LivingEntity && pe != mc.player && pe.isAlive()
                && System.currentTimeMillis() - Combat.hitTime > 120) {
            Diag.attack++;
            Combat.onHit(pe);
        }
    }

    @SubscribeEvent
    public void onJump(LivingEvent.LivingJumpEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || e.getEntityLiving() != mc.player || !mc.player.level.isClientSide) return;
        Diag.jump++;
        WorldEffects.addJump(mc.player.getX(), mc.player.getY() + 0.04, mc.player.getZ());
    }

    @SubscribeEvent
    public void onNameplate(RenderNameplateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (ModuleManager.STREAMER.enabled && ModuleManager.ST_NICKS.value
                && e.getEntity() instanceof PlayerEntity && e.getEntity() != mc.player) {
            e.setContent(new StringTextComponent("Player"));
        }
    }

    @SubscribeEvent
    public void onFov(EntityViewRenderEvent.FOVModifier e) {
        Diag.fov++;
        long now = System.nanoTime();
        float dt = Math.min((now - zoomLast) / 1_000_000_000f, 0.1f);
        zoomLast = now;
        boolean on = ModuleManager.ZOOM.enabled && Visuals.zoomKey != null && Visuals.zoomKey.isDown()
                && Minecraft.getInstance().screen == null;
        float target = on ? ModuleManager.ZOOM_AMOUNT.value : 1f;
        zoomCur += (target - zoomCur) * (1f - (float) Math.pow(0.0005, dt));
        if (zoomCur > 1.001f) e.setFOV(e.getFOV() / zoomCur);
    }

    @SubscribeEvent
    public void onBlockOverlay(RenderBlockOverlayEvent e) {
        if (!ModuleManager.NO_OVERLAY.enabled) return;
        switch (e.getOverlayType()) {
            case FIRE:  if (ModuleManager.OV_FIRE.value)  e.setCanceled(true); break;
            case WATER: if (ModuleManager.OV_WATER.value) e.setCanceled(true); break;
            case BLOCK: if (ModuleManager.OV_BLOCK.value) e.setCanceled(true); break;
            default: break;
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) return;
        Diag.ticks++;
        for (Module m : ModuleManager.ALL) m.update();

        // Запасное определение удара: начало взмаха по существу под прицелом
        if (mc.player != null && mc.level != null) {
            boolean sw = mc.player.swinging;
            if (sw && !wasSwinging) {
                Entity pe = mc.crosshairPickEntity;
                if (pe instanceof LivingEntity && pe != mc.player && pe.isAlive()
                        && System.currentTimeMillis() - Combat.hitTime > 400) {
                    Combat.onHit(pe);
                    Diag.fallbackHits++;
                }
            }
            wasSwinging = sw;

            // Запасное определение прыжка
            boolean og = mc.player.isOnGround();
            if (wasOnGround && !og && mc.player.getDeltaMovement().y > 0.3
                    && System.currentTimeMillis() - WorldEffects.lastJump > 400) {
                WorldEffects.addJump(mc.player.getX(), mc.player.getY() + 0.04, mc.player.getZ());
                Diag.fallbackJumps++;
            }
            wasOnGround = og;
        }

        if (ModuleManager.FULLBRIGHT.enabled) {
            if (!fbActive) { savedGamma = Math.min(1.0, mc.options.gamma); fbActive = true; }
            mc.options.gamma = 15.0;
        } else if (fbActive) {
            mc.options.gamma = savedGamma;
            fbActive = false;
        }

        if (ModuleManager.TIME.enabled && mc.level != null) {
            mc.level.setDayTime((long) ModuleManager.TIME_VALUE.value);
        }
    }

    @SubscribeEvent
    public void onLogout(ClientPlayerNetworkEvent.LoggedOutEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (fbActive && mc.options != null) {
            mc.options.gamma = savedGamma;
            fbActive = false;
        }
        Config.save("auto");
    }
}
