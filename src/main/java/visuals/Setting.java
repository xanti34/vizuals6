package visuals;

import net.minecraft.util.math.MathHelper;

import java.util.Locale;

public abstract class Setting {
    public final String name;
    protected Setting(String name) { this.name = name; }
    public abstract int height();
    public String save() { return null; }
    public void load(String s) {}

    public static class Bool extends Setting {
        public boolean value;
        public Bool(String name, boolean def) { super(name); this.value = def; }
        @Override public int height() { return 14; }
        @Override public String save() { return String.valueOf(value); }
        @Override public void load(String s) { value = Boolean.parseBoolean(s); }
    }

    public static class Mode extends Setting {
        public final String[] modes;
        public int index = 0;
        public Mode(String name, String... modes) { super(name); this.modes = modes; }
        public Mode def(int i) { index = i; return this; }
        public String get() { return modes[index]; }
        public void next() { index = (index + 1) % modes.length; }
        public void prev() { index = (index - 1 + modes.length) % modes.length; }
        @Override public int height() { return 28; } // реальную высоту считает ClickGUI (чипы)
        @Override public String save() { return String.valueOf(index); }
        @Override public void load(String s) {
            try { int i = Integer.parseInt(s); if (i >= 0 && i < modes.length) index = i; } catch (Exception ignored) {}
        }
    }

    public static class Num extends Setting {
        public float value;
        public final float min, max, step;
        public Num(String name, float def, float min, float max, float step) {
            super(name);
            this.min = min; this.max = max; this.step = step; this.value = def;
        }
        public void set(float v) {
            v = min + Math.round((v - min) / step) * step;
            value = Math.max(min, Math.min(max, v));
        }
        public float t() { return (value - min) / (max - min); }
        public int i() { return (int) value; }
        public String text() {
            if (step >= 1f) return String.valueOf((int) value);
            return String.format(Locale.ROOT, step >= 0.1f ? "%.1f" : "%.2f", value);
        }
        @Override public int height() { return 22; }
        @Override public String save() { return String.valueOf(value); }
        @Override public void load(String s) { try { set(Float.parseFloat(s)); } catch (Exception ignored) {} }
    }

    public static class Action extends Setting {
        public final Runnable action;
        public Action(String name, Runnable action) { super(name); this.action = action; }
        public void run() { action.run(); }
        @Override public int height() { return 16; }
    }

    /** Палитра: квадрат насыщенность/яркость + полоса оттенка. */
    public static class Color extends Setting {
        public float h, s, v;
        public Color(String name, int rgb) { super(name); set(rgb); }

        public void set(int rgb) {
            float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
            float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
            float d = max - min;
            v = max;
            s = max == 0f ? 0f : d / max;
            if (d == 0f) h = 0f;
            else {
                if (max == r) h = ((g - b) / d) % 6f;
                else if (max == g) h = (b - r) / d + 2f;
                else h = (r - g) / d + 4f;
                h /= 6f;
                if (h < 0f) h += 1f;
            }
        }
        public int rgb() { return MathHelper.hsvToRgb(h, s, v); }
        @Override public int height() { return 63; }
        @Override public String save() { return String.valueOf(rgb()); }
        @Override public void load(String x) { try { set(Integer.parseInt(x)); } catch (Exception ignored) {} }
    }
}
