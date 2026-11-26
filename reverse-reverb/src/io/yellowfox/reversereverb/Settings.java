package io.yellowfox.reversereverb;

/** The mod's options, kept with bml.api.Settings; shown in Settings > Mods > Reverse Reverb. */
final class Settings {
    /** Swell lengths offered, in beats, and their labels. */
    static final double[] LENGTH_BEATS = {1, 2, 4, 8, 16};
    static final String[] LENGTH_LABELS = {"1 beat", "2 beats", "1 bar", "2 bars", "4 bars"};

    private static final bml.api.Settings STORE = ReverseReverb.MOD.settings();

    private Settings() { }

    static int lengthIndex() { return clampIndex(STORE.getInt("length", 2)); }
    static void setLengthIndex(int i) { STORE.putInt("length", clampIndex(i)); }
    static double lengthBeats() { return LENGTH_BEATS[lengthIndex()]; }

    static double decay() { return number("decay", 4.0); }
    static void setDecay(double v) { putNumber("decay", clamp(v, 0.3, 30)); }

    static double size() { return number("size", 1.0); }
    static void setSize(double v) { putNumber("size", clamp(v, 0.5, 2.0)); }

    /** 0 .. 100 %. */
    static double brightness() { return number("brightness", 60.0); }
    static void setBrightness(double v) { putNumber("brightness", clamp(v, 0, 100)); }

    /** The swell's peak relative to the source's peak, in dB. */
    static double level() { return number("level", -3.0); }
    static void setLevel(double v) { putNumber("level", clamp(v, -24, 6)); }

    private static double number(String key, double fallback) {
        String s = STORE.get(key, null);
        if (s == null) return fallback;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void putNumber(String key, double v) {
        STORE.put(key, Double.toString(v));
    }

    private static int clampIndex(int i) {
        return Math.max(0, Math.min(LENGTH_BEATS.length - 1, i));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
