package io.yellowfox.reversereverb;

/**
 * The reverb behind the swell: stereo input diffusion into an 8-line feedback delay network
 * (Householder matrix, per-line damping, slow delay modulation), wet only. Pure Java, no Bitwig.
 */
final class Reverb {
    /** Line lengths in milliseconds at size 1.0; mutually prime once scaled. */
    private static final double[] LINE_MS = {31.1, 37.3, 41.9, 47.3, 53.9, 59.3, 67.1, 73.7};
    /** Input allpass lengths in milliseconds and their gain. */
    private static final double[] DIFFUSER_MS = {4.77, 3.59, 12.73, 9.30};
    private static final double DIFFUSER_GAIN = 0.70;
    /** Output signs per line: two orthogonal patterns for left and right. */
    private static final double[] SIGN_L = {1, -1, 1, -1, 1, -1, 1, -1};
    private static final double[] SIGN_R = {1, 1, -1, -1, 1, 1, -1, -1};

    private Reverb() { }

    /**
     * Runs {@code inL/inR} through the reverb and returns {@code inL.length + extra} wet samples
     * per channel.
     *
     * @param decaySeconds RT60 at low frequencies
     * @param size         0.5 .. 2, scales the line lengths
     * @param brightness   0 (dark) .. 1 (bright): the damping filter's cutoff
     */
    static float[][] process(float[] inL, float[] inR, int extra, double sampleRate,
                             double decaySeconds, double size, double brightness) {
        int n = inL.length + extra;
        float[] outL = new float[n];
        float[] outR = new float[n];

        int lines = LINE_MS.length;
        int[] len = new int[lines];
        double[][] buf = new double[lines][];
        int[] pos = new int[lines];
        double[] gain = new double[lines];
        double[] lp = new double[lines];
        int modDepth = (int) Math.max(1, Math.round(0.0004 * sampleRate)); // about 0.4 ms
        for (int i = 0; i < lines; i++) {
            len[i] = nextPrime((int) Math.round(LINE_MS[i] * 0.001 * size * sampleRate));
            buf[i] = new double[len[i] + modDepth + 2];
            gain[i] = Math.pow(10.0, -3.0 * len[i] / (decaySeconds * sampleRate));
        }
        double cutoff = 1500.0 * Math.pow(12000.0 / 1500.0, clamp(brightness, 0, 1)); // 1.5 .. 12 kHz
        double damp = Math.exp(-2.0 * Math.PI * Math.min(cutoff, 0.45 * sampleRate) / sampleRate);

        Allpass[] diffL = new Allpass[DIFFUSER_MS.length];
        Allpass[] diffR = new Allpass[DIFFUSER_MS.length];
        for (int i = 0; i < DIFFUSER_MS.length; i++) {
            diffL[i] = new Allpass((int) Math.round(DIFFUSER_MS[i] * 0.001 * sampleRate), DIFFUSER_GAIN);
            diffR[i] = new Allpass((int) Math.round(DIFFUSER_MS[i] * 1.13 * 0.001 * sampleRate), DIFFUSER_GAIN);
        }

        double[] read = new double[lines];
        double lfoStep = 2.0 * Math.PI * 0.37 / sampleRate;
        double hpL = 0, hpR = 0, hpPrevL = 0, hpPrevR = 0;
        double hpCoef = Math.exp(-2.0 * Math.PI * 30.0 / sampleRate);
        double outScale = 1.0 / Math.sqrt(lines);

        for (int t = 0; t < n; t++) {
            double xl = t < inL.length ? inL[t] : 0.0;
            double xr = t < inR.length ? inR[t] : 0.0;
            for (Allpass a : diffL) xl = a.process(xl);
            for (Allpass a : diffR) xr = a.process(xr);

            double sum = 0;
            for (int i = 0; i < lines; i++) {
                double mod = modDepth * 0.5 * (1.0 + Math.sin(lfoStep * t + i * 0.785398));
                double d = len[i] - mod; // delay in samples, fractional
                double rp = pos[i] - d;
                int size0 = buf[i].length;
                while (rp < 0) rp += size0;
                int i0 = (int) rp;
                double frac = rp - i0;
                int i1 = i0 + 1 == size0 ? 0 : i0 + 1;
                double v = buf[i][i0] * (1.0 - frac) + buf[i][i1] * frac;
                lp[i] = v * (1.0 - damp) + lp[i] * damp; // damping
                read[i] = lp[i] * gain[i];
                sum += read[i];
            }
            double house = 2.0 / lines * sum; // Householder: x - 2/N * sum
            double yl = 0, yr = 0;
            for (int i = 0; i < lines; i++) {
                double input = (i & 1) == 0 ? xl : xr;
                double fb = read[i] - house;
                buf[i][pos[i]] = fb + input;
                pos[i] = pos[i] + 1 == buf[i].length ? 0 : pos[i] + 1;
                yl += SIGN_L[i] * read[i];
                yr += SIGN_R[i] * read[i];
            }
            yl *= outScale;
            yr *= outScale;
            // gentle DC/rumble high-pass
            hpL = hpCoef * (hpL + yl - hpPrevL); hpPrevL = yl;
            hpR = hpCoef * (hpR + yr - hpPrevR); hpPrevR = yr;
            outL[t] = (float) hpL;
            outR[t] = (float) hpR;
        }
        return new float[][]{outL, outR};
    }

    /**
     * The reverse reverb swell: {@code length} samples that end where the source begins.
     * Reverses the source, reverbs it, keeps the tail after the reversed source ends and reverses
     * that back. Fades in over the first quarter, and is scaled so its peak sits {@code levelDb}
     * relative to the source's peak.
     */
    static float[][] swell(float[] srcL, float[] srcR, int length, double sampleRate,
                           double decaySeconds, double size, double brightness, double levelDb) {
        int n = srcL.length;
        float[] revL = reversed(srcL);
        float[] revR = reversed(srcR);
        float[][] wet = process(revL, revR, length, sampleRate, decaySeconds, size, brightness);
        float[] outL = new float[length];
        float[] outR = new float[length];
        for (int i = 0; i < length; i++) {
            outL[length - 1 - i] = wet[0][n + i];
            outR[length - 1 - i] = wet[1][n + i];
        }
        int fade = Math.max(1, length / 4);
        for (int i = 0; i < fade; i++) {
            double g = 0.5 - 0.5 * Math.cos(Math.PI * i / fade);
            outL[i] *= (float) g;
            outR[i] *= (float) g;
        }
        double srcPeak = Math.max(peak(srcL), peak(srcR));
        double outPeak = Math.max(peak(outL), peak(outR));
        if (srcPeak > 0 && outPeak > 0) {
            double g = srcPeak * Math.pow(10.0, levelDb / 20.0) / outPeak;
            for (int i = 0; i < length; i++) {
                outL[i] *= (float) g;
                outR[i] *= (float) g;
            }
        }
        return new float[][]{outL, outR};
    }

    static double peak(float[] x) {
        double p = 0;
        for (float v : x) p = Math.max(p, Math.abs(v));
        return p;
    }

    private static float[] reversed(float[] x) {
        float[] r = new float[x.length];
        for (int i = 0; i < x.length; i++) r[i] = x[x.length - 1 - i];
        return r;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int nextPrime(int v) {
        int p = Math.max(2, v);
        while (!isPrime(p)) p++;
        return p;
    }

    private static boolean isPrime(int v) {
        if (v < 2) return false;
        for (int d = 2; (long) d * d <= v; d++) if (v % d == 0) return false;
        return true;
    }

    /** Schroeder allpass. */
    private static final class Allpass {
        private final double[] buf;
        private final double g;
        private int pos;

        Allpass(int delay, double g) {
            this.buf = new double[Math.max(1, delay)];
            this.g = g;
        }

        double process(double x) {
            double d = buf[pos];
            double v = x + g * d;
            buf[pos] = v;
            pos = pos + 1 == buf.length ? 0 : pos + 1;
            return d - g * v;
        }
    }
}
