package io.yellowfox.reversereverb;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads the WAV files Bitwig renders and writes the swell in the same style. Pure Java. */
final class Wav {
    final int sampleRate;
    final float[] left;
    final float[] right;

    private Wav(int sampleRate, float[] left, float[] right) {
        this.sampleRate = sampleRate;
        this.left = left;
        this.right = right;
    }

    /** Reads PCM 16/24/32-bit or 32-bit float, mono or stereo (mono is copied to both sides). */
    static Wav read(Path file) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
        if (b.remaining() < 12 || b.getInt(0) != 0x46464952 || b.getInt(8) != 0x45564157) // RIFF, WAVE
            throw new IOException("not a WAV file: " + file);
        int format = -1, channels = 0, rate = 0, bits = 0;
        int dataPos = -1, dataLen = 0;
        int p = 12;
        while (p + 8 <= b.limit()) {
            int id = b.getInt(p);
            int len = b.getInt(p + 4);
            int body = p + 8;
            if (id == 0x20746d66) { // "fmt "
                format = b.getShort(body) & 0xffff;
                channels = b.getShort(body + 2) & 0xffff;
                rate = b.getInt(body + 4);
                bits = b.getShort(body + 14) & 0xffff;
                if (format == 0xFFFE && len >= 26) format = b.getShort(body + 24) & 0xffff; // extensible
            } else if (id == 0x61746164) { // "data"
                dataPos = body;
                dataLen = (int) Math.min(len & 0xffffffffL, b.limit() - body);
            }
            p = body + len + (len & 1);
        }
        if (format < 0 || dataPos < 0 || channels < 1) throw new IOException("incomplete WAV file: " + file);
        int bytes = bits / 8;
        int frames = dataLen / (bytes * channels);
        float[] l = new float[frames];
        float[] r = new float[frames];
        for (int f = 0; f < frames; f++) {
            for (int c = 0; c < Math.min(channels, 2); c++) {
                int at = dataPos + (f * channels + c) * bytes;
                float v;
                if (format == 3 && bits == 32) v = b.getFloat(at);
                else if (format == 1 && bits == 16) v = b.getShort(at) / 32768f;
                else if (format == 1 && bits == 24) {
                    int s = (b.get(at) & 0xff) | ((b.get(at + 1) & 0xff) << 8) | (b.get(at + 2) << 16);
                    v = s / 8388608f;
                } else if (format == 1 && bits == 32) v = b.getInt(at) / 2147483648f;
                else throw new IOException("unsupported WAV format " + format + "/" + bits + " bit: " + file);
                if (c == 0) l[f] = v; else r[f] = v;
            }
            if (channels == 1) r[f] = l[f];
        }
        return new Wav(rate, l, r);
    }

    /**
     * Writes 32-bit float stereo, with Bitwig's tempo information: the BPM in LIST/INFO and a BWBM
     * chunk that maps beat 0 to 0 s and {@code beats} to the file's end, as Bitwig's own bounces do.
     */
    static void write(Path file, int sampleRate, float[] l, float[] r, double beats, double bpm) throws IOException {
        int frames = l.length;
        int dataLen = frames * 8;
        byte[] isft = zstr("Bitwig Studio");
        byte[] ibpm = zstr(String.format(java.util.Locale.ROOT, "%.1f", bpm));
        int listLen = 4 + 8 + isft.length + (isft.length & 1) + 8 + ibpm.length + (ibpm.length & 1);
        int total = 4 + (8 + 18) + (8 + 4) + (8 + dataLen) + (8 + listLen) + (8 + 40);
        ByteBuffer b = ByteBuffer.allocate(8 + total).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(total).putInt(0x45564157);
        b.putInt(0x20746d66).putInt(18)
         .putShort((short) 3).putShort((short) 2).putInt(sampleRate).putInt(sampleRate * 8)
         .putShort((short) 8).putShort((short) 32).putShort((short) 0);
        b.putInt(0x74636166).putInt(4).putInt(frames); // "fact"
        b.putInt(0x61746164).putInt(dataLen);
        for (int f = 0; f < frames; f++) b.putFloat(l[f]).putFloat(r[f]);
        b.putInt(0x5453494c).putInt(listLen).put("INFO".getBytes(StandardCharsets.US_ASCII));
        chunk(b, "ISFT", isft);
        chunk(b, "IBPM", ibpm);
        b.put("BWBM".getBytes(StandardCharsets.US_ASCII)).putInt(40)
         .putInt(1).putInt(2)
         .putDouble(0.0).putDouble(0.0)
         .putDouble(beats).putDouble(frames / (double) sampleRate);
        Files.write(file, b.array());
    }

    private static void chunk(ByteBuffer b, String id, byte[] body) {
        b.put(id.getBytes(StandardCharsets.US_ASCII)).putInt(body.length).put(body);
        if ((body.length & 1) == 1) b.put((byte) 0);
    }

    private static byte[] zstr(String s) {
        byte[] t = s.getBytes(StandardCharsets.US_ASCII);
        byte[] z = new byte[t.length + 1];
        System.arraycopy(t, 0, z, 0, t.length);
        return z;
    }
}
