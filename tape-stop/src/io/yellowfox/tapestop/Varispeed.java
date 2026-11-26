package io.yellowfox.tapestop;

/**
 * The tape effect: plays the audio at a speed that runs down (stop) or up (start), so pitch and
 * time move together as on a tape machine, with a volume fade on the slow end. Pure Java, no Bitwig.
 */
final class Varispeed {
    // How far the pitch falls is a setting (semitones, Settings.depth()). It falls in semitones,
    // the way the ear hears pitch, along an ease-in: it stays near the original pitch first and
    // falls further towards the end, where the volume fade takes it the rest of the way.
    /** The part of the effect, at its slow end, over which the volume fades (equal-power). */
    private static final double FADE_PART = 0.50;

    private Varispeed() { }

    /**
     * {@code length} output frames made from {@code inL/inR}. A stop starts at full speed at the
     * input's first frame; a start ends at full speed on the input's frame {@code length - 1}, so
     * either side that joins the rest of the clip carries on without a jump.
     */
    static float[][] process(float[] inL, float[] inR, int length, boolean stop, double depthSemitones) {
        double[] pos = new double[length];
        if (stop) {
            double p = 0;
            for (int i = 0; i < length; i++) {
                pos[i] = p;
                p += speed(i / (double) length, depthSemitones);
            }
        } else {
            double p = length - 1;
            for (int i = length - 1; i >= 0; i--) {
                pos[i] = p;
                p -= speed(1.0 - (i + 1) / (double) length, depthSemitones);
            }
        }
        float[] outL = new float[length];
        float[] outR = new float[length];
        for (int i = 0; i < length; i++) {
            double x = i / (double) (length - 1);
            double g = gain(stop ? x : 1.0 - x);
            outL[i] = (float) (g * hermite(inL, pos[i]));
            outR[i] = (float) (g * hermite(inR, pos[i]));
        }
        return new float[][]{outL, outR};
    }

    /**
     * {@code length} frames: the original audio, with the tape effect from frame {@code edge} to
     * the end (stop) or from the start to frame {@code edge} (start). The effect starts (stop) or
     * ends (start) on exactly the original sample at {@code edge}, so there is no seam.
     */
    static float[][] splice(float[] l, float[] r, int length, int edge, boolean stop, double depthSemitones) {
        float[] outL = new float[length], outR = new float[length];
        if (stop) {
            System.arraycopy(l, 0, outL, 0, Math.min(edge, l.length));
            System.arraycopy(r, 0, outR, 0, Math.min(edge, r.length));
            float[] tl = java.util.Arrays.copyOfRange(l, Math.min(edge, l.length), l.length);
            float[] tr = java.util.Arrays.copyOfRange(r, Math.min(edge, r.length), r.length);
            float[][] t = process(tl, tr, length - edge, true, depthSemitones);
            System.arraycopy(t[0], 0, outL, edge, length - edge);
            System.arraycopy(t[1], 0, outR, edge, length - edge);
        } else {
            float[][] t = process(l, r, edge, false, depthSemitones);
            System.arraycopy(t[0], 0, outL, 0, edge);
            System.arraycopy(t[1], 0, outR, 0, edge);
            int n = Math.max(0, Math.min(length, l.length) - edge);
            System.arraycopy(l, edge, outL, edge, n);
            System.arraycopy(r, edge, outR, edge, n);
        }
        return new float[][]{outL, outR};
    }

    /** Speed at {@code x} (0 .. 1) of a stop: 1 at the start, {@code depth} semitones down at the end. */
    static double speed(double x, double depthSemitones) {
        double t = Math.max(0, Math.min(1, x));
        return Math.pow(2.0, -depthSemitones * t * t / 12.0); // ease-in in semitones
    }

    /** Volume at {@code x} of a stop: full, then an equal-power (cosine) fade over the last part. */
    static double gain(double x) {
        double from = 1.0 - FADE_PART;
        if (x <= from) return 1;
        if (x >= 1) return 0;
        return Math.cos(0.5 * Math.PI * (x - from) / FADE_PART);
    }

    /** 4-point cubic Hermite interpolation at fractional index {@code p}; silence outside. */
    private static double hermite(float[] s, double p) {
        int i = (int) Math.floor(p);
        double f = p - i;
        double xm1 = at(s, i - 1), x0 = at(s, i), x1 = at(s, i + 1), x2 = at(s, i + 2);
        double c1 = 0.5 * (x1 - xm1);
        double c2 = xm1 - 2.5 * x0 + 2 * x1 - 0.5 * x2;
        double c3 = 0.5 * (x2 - xm1) + 1.5 * (x0 - x1);
        return ((c3 * f + c2) * f + c1) * f + x0;
    }

    private static double at(float[] s, int i) {
        return i < 0 || i >= s.length ? 0 : s[i];
    }
}
