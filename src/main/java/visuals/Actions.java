package visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.OptionsScreen;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;

public class Actions {
    public static void openPackFolder() {
        Minecraft mc = Minecraft.getInstance();
        Util.getPlatform().openFile(mc.getResourcePackDirectory());
    }

    public static void openOptions() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new OptionsScreen(mc.screen, mc.options));
    }

    public static void cfgSave() {
        String slot = ModuleManager.CFG_SLOT.get();
        boolean ok = Config.save(slot);
        DynamicIsland.push(ok ? "Config " + slot + " saved" : "Save failed");
    }

    public static void cfgLoad() {
        String slot = ModuleManager.CFG_SLOT.get();
        boolean ok = Config.load(slot);
        DynamicIsland.push(ok ? "Config " + slot + " loaded" : "Config " + slot + " is empty");
    }

    public static void cfgReset() {
        Config.resetDefaults();
        DynamicIsland.push("Config reset");
    }

    public static void diag() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null) mc.gui.getChat().addMessage(new StringTextComponent("[Kinetic Visuals] " + Diag.text()));
    }
}
