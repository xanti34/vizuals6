package visuals;

import net.minecraft.client.util.InputMappings;

import java.util.Locale;

public class Keys {
    public static String name(int key) {
        try {
            String s = InputMappings.getKey(key, 0).getDisplayName().getString();
            if (s.length() > 4) s = s.substring(0, 4);
            return s.toUpperCase(Locale.ROOT);
        } catch (Exception e) {
            return "K" + key;
        }
    }
}
