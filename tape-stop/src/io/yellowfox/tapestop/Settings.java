package io.yellowfox.tapestop;

/** The mod's options, kept with bml.api.Settings; shown in Settings > Mods > Tape Stop. */
final class Settings {
    static final double DEPTH_MIN = 1, DEPTH_MAX = 36, DEPTH_DEFAULT = 12;

    private static final bml.api.Settings STORE = TapeStop.MOD.settings();

    private Settings() { }

    /** How far the pitch falls (stop) or rises from (start), in semitones. */
    static double depth() {
        String s = STORE.get("depth", null);
        if (s == null) return DEPTH_DEFAULT;
        try {
            return clamp(Double.parseDouble(s));
        } catch (NumberFormatException e) {
            return DEPTH_DEFAULT;
        }
    }

    static void setDepth(double v) { STORE.put("depth", Double.toString(clamp(v))); }

    private static double clamp(double v) { return Math.max(DEPTH_MIN, Math.min(DEPTH_MAX, v)); }
}
