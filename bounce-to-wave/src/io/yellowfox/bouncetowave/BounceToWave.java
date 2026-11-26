package io.yellowfox.bouncetowave;

import bitwig.obf.Exo; // the project's arranger context new clips are placed with
import bitwig.obf.PiT; // a track
import bitwig.obf.Uuc; // clipboard content: audio files, as dropped from the browser
import bitwig.obf.ila; // a prepared insertion
import bitwig.obf.lYN; // how dropped content will be inserted
import bitwig.obf.rll; // bounce options
import bitwig.obf.vT; // bounce points (pre-FX, pre-fader, post-fader)
import bitwig.obf.yvd; // sample formats
import bml.api.Bml;
import com.bitwig.base.async.PPR; // a result listener (none needed here)
import com.bitwig.base.io.Lpf; // a file, as clipboard content holds it
import com.bitwig.flt.app.Hvv; // the application (shows notifications)
import com.bitwig.flt.document.core.iface.clipboard.track.ArrangerTrackInsertionPoint; // a new track between tracks, at a time
import com.bitwig.flt.document.core.iface.clipboard.track.TrackHeaderInsertionPoint; // a place in the track list next to a track
import com.bitwig.flt.document.core.iface.uVN; // what holds tracks (the project or a group)
import com.bitwig.flt.document.core.iface.zCn; // a track in a list
import com.bitwig.flt.document.core.master.CmH; // a project

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Bounce to Wave: renders every track of the selection with Bitwig's own bounce (pre-FX, pre-fader
 * or post-fader), sums the renders, writes one WAV file in the project's bounce folder and puts it
 * on a new audio track under the selection, at the selection's start.
 */
final class BounceToWave {
    static final Bml.Mod MOD = Bml.mod("bounce-to-wave");

    /** The bounce points, in the order of {@code Settings.POINT_LABELS}. */
    private static final vT[] POINTS = {vT.beI, vT.Gef, vT.sCA}; // PRE_FX, PRE_FADER, POST_FADER

    private BounceToWave() { }

    static void run(Target target) {
        try {
            if (target == null) {
                note("Select clips or a time range on one or more tracks for Bounce to Wave.");
                return;
            }
            CmH project = target.tracks().get(0).cc_(); // its project
            String unavailable = project.RiZ(); // why Bitwig can't bounce now: recording, already bouncing, no engine
            if (unavailable != null) {
                note(unavailable + ".");
                return;
            }
            double endBeat = target.end();
            double tail = Settings.tail();
            if (tail > 0) { // let reverb and delay tails ring out
                double endSec = project.byf(target.end()) + tail; // beats to seconds
                endBeat = beatAt(project, endSec, target.end(), target.end() + tail * 20.0 + 1.0);
            }
            vT point = POINTS[Settings.pointIndex()];
            RenderTask.start(new RenderTask.Run(project, target, endBeat, () -> {
                rll options = rll.beI(point); // bounce options: the chosen point
                options.kwH().beI(yvd.sCA); // 32-bit float
                return options;
            })); // the tracks one after another, then the sum
        } catch (Throwable failure) {
            MOD.log("could not start the render", failure);
            note("Bounce to Wave could not start: " + failure);
        }
    }

    /** After the renders: sum them and write the file. Runs on Bitwig's UI thread. */
    static void finish(CmH project, Target target, double endBeat, List<File> rendered, String firstName) {
        Path out = null;
        try {
            int rate = 0;
            int frames = 0;
            float[][] mixL = new float[rendered.size()][];
            float[][] mixR = new float[rendered.size()][];
            for (int i = 0; i < rendered.size(); i++) {
                Wav w = Wav.read(rendered.get(i).toPath());
                if (rate == 0) rate = w.sampleRate;
                else if (rate != w.sampleRate) throw new IllegalStateException("the renders differ in sample rate");
                mixL[i] = w.left;
                mixR[i] = w.right;
                frames = Math.max(frames, w.left.length);
            }
            if (frames == 0) {
                note("The selection rendered as silence. Nothing was written.");
                return;
            }
            float[] left = new float[frames]; // the sum
            float[] right = new float[frames];
            for (int i = 0; i < rendered.size(); i++) {
                for (int f = 0; f < mixL[i].length; f++) {
                    left[f] += mixL[i][f];
                    right[f] += mixR[i][f];
                }
            }
            double peak = 0;
            for (int f = 0; f < frames; f++) peak = Math.max(peak, Math.max(Math.abs(left[f]), Math.abs(right[f])));
            if (peak < 1e-6) {
                note("The selection is silent at this bounce point. Nothing was written.");
                return;
            }
            double beats = endBeat - target.start();
            double seconds = project.byf(endBeat) - project.byf(target.start()); // beats to seconds
            double bpm = seconds > 0 ? 60.0 * beats / seconds : 120.0;
            out = uniqueName(rendered.get(0).toPath().resolveSibling(firstName), rendered.size());
            Wav.write(out, rate, left, right, beats, bpm);
            double db = 20.0 * Math.log10(peak);
            String over = peak > 1.0 ? String.format(Locale.ROOT, " (peak %+.1f dB: over full scale)", db) : "";
            String where = " saved in the bounce folder";
            try {
                placeBelow(project, lowest(target), target.start(), out.toFile(), target);
                where = " on a new track";
            } catch (Throwable failure) {
                MOD.log("could not put the bounce on a new track", failure);
                where += " (could not add a track: " + failure.getMessage() + ")";
            }
            note("Bounce to Wave: " + out.getFileName() + where + over + ".");
            MOD.log("bounced " + rendered.size() + " tracks, " + beats + " beats -> " + out);
        } catch (Throwable failure) {
            MOD.log("bounce to wave failed", failure);
            note("Bounce to Wave failed: " + failure);
            if (out != null) {
                try {
                    Files.deleteIfExists(out);
                } catch (Throwable ignored) {
                    // the file stays in the bounce folder; harmless
                }
            }
        } finally {
            discard(rendered); // the intermediate renders
        }
    }

    /** The track lowest in the arranger: the highest index in its list (cBV is -1 for tracks inside a group). */
    private static zCn lowest(Target target) {
        List<PiT> tracks = target.tracks();
        zCn low = anchor(target, tracks.get(tracks.size() - 1));
        try {
            int best = Integer.MIN_VALUE;
            for (PiT t : tracks) {
                zCn a = anchor(target, t);
                int key = indexIn(a);
                if (key >= best) { best = key; low = a; }
            }
        } catch (Throwable ignored) {
            // keep the last one found
        }
        return low;
    }

    /** What the result goes under: a group track itself (not its master), else the track. */
    private static zCn anchor(Target target, PiT t) {
        zCn group = target.where().get(t);
        return group != null ? group : t;
    }

    /** A track's place in the list that holds it (the project or its group), or -1. */
    private static int indexIn(zCn z) {
        try {
            uVN parent = z.oHY();
            if (parent != null) {
                int i = parent.beI(z);
                if (i >= 0) return i;
            }
        } catch (Throwable ignored) {
            // fall through
        }
        return z instanceof PiT t ? t.cBV() : -1;
    }

    /**
     * Bitwig's drop of a file between tracks, right under {@code below}: a new audio track there
     * (in the same group), with the file as a clip at {@code beat}. One Undo step.
     */
    private static void placeBelow(CmH project, zCn below, double beat, File file, Target target) {
        TrackHeaderInsertionPoint next = TrackHeaderInsertionPoint.beI(below, true, null); // the place right after the track
        Exo context = project.PqZ().DYQ(); // the arranger context, as Bitwig's own drops use
        int index = next.ZRB(); // Bitwig's own index is the track's own place: the new track would go before it
        int own = indexIn(below);
        boolean listed = false;
        try { listed = below.oHY() != null; } catch (Throwable ignored) { /* keep Bitwig's index */ }
        if (listed && own >= 0) index = own + 1; // right after the track, inside its group or the project
        // Bitwig's own point says "next to this existing track" (flags true); an index just after the last track is not
        // valid there. A plain slot (flags false) right after the track is, in a group and in the project alike.
        boolean slot = listed && own >= 0;
        ArrangerTrackInsertionPoint point = new ArrangerTrackInsertionPoint(beat,
                next.gNZ(), next.jTs(), index, slot ? false : next.tWW(), slot ? false : next.wLf(), null, context); // list, kind, index, flags
        Uuc payload = new Uuc(List.of(new Lpf(file))); // the file, as a drop from the browser carries it
        lYN how = point.unz(payload); // how it will go in
        ila insertion = point.beI(payload, how); // prepare the insertion
        if (insertion == null) throw new IllegalStateException("Bitwig refused the new track");
        insertion.Gef((PPR) null); // insert
    }

    /** Deletes the per-track renders. */
    static void discard(List<File> files) {
        for (File file : files) {
            try {
                Files.deleteIfExists(file.toPath());
            } catch (Throwable ignored) {
                // stays in the bounce folder; harmless
            }
        }
    }

    /** The beat at {@code seconds} on the project's tempo map, between {@code lo} and {@code hi} beats. */
    private static double beatAt(CmH project, double seconds, double lo, double hi) {
        for (int i = 0; i < 60; i++) {
            double mid = 0.5 * (lo + hi);
            if (project.byf(mid) < seconds) lo = mid; else hi = mid; // beats to seconds
        }
        return lo;
    }

    /** "<first track>[-plus-n]-bounce-to-wave[-n].wav" next to the renders. */
    private static Path uniqueName(Path rendered, int tracks) {
        String name = rendered.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = (dot > 0 ? name.substring(0, dot) : name).replaceAll("-bounce(-\\d+)?$", "");
        if (tracks > 1) base += "-plus-" + (tracks - 1);
        Path dir = rendered.getParent();
        Path p = dir.resolve(base + "-bounce-to-wave.wav");
        for (int i = 2; Files.exists(p); i++) p = dir.resolve(base + "-bounce-to-wave-" + i + ".wav");
        return p;
    }

    /** A message in Bitwig's notification bar. */
    static void note(String text) {
        MOD.log(text);
        try {
            Hvv.mEL().Anf(text); // Bitwig's on-screen notification
        } catch (Throwable t) {
            MOD.log("could not show the notification", t);
        }
    }
}
