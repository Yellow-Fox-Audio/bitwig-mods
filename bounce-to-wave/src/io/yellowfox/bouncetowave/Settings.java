package io.yellowfox.bouncetowave;

/** The mod's options, kept with bml.api.Settings; shown in Settings > Mods > Bounce to Wave. */
final class Settings {
    /** Where on the track the audio is taken: the labels, in the order of {@code BounceToWave.POINTS}. */
    static final String[] POINT_LABELS = {"Pre-FX", "Pre-fader", "Post-fader"};

    private static final bml.api.Settings STORE = BounceToWave.MOD.settings();

    private Settings() { }

    /** 0 = pre-FX, 1 = pre-fader, 2 = post-fader (default: what you hear on the track). */
    static int pointIndex() { return clampIndex(STORE.getInt("point", 2)); }
    static void setPointIndex(int i) { STORE.putInt("point", clampIndex(i)); }

    /** Seconds added after the end of the selection, so reverb and delay tails ring out. */
    static double tail() { return number("tail", 0.0); }
    static void setTail(double v) { putNumber("tail", clamp(v, 0, 30)); }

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
        return Math.max(0, Math.min(POINT_LABELS.length - 1, i));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
