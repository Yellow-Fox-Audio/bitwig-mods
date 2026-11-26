package io.yellowfox.reversereverb;

import bitwig.obf.CFn; // a track's arranger clip lane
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
import com.bitwig.flt.document.core.iface.clipboard.clip.ArrangerClipInsertionPoint; // a time on a track's clip lane
import com.bitwig.flt.document.core.master.CmH; // a project

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Reverse Reverb: renders the selection pre-FX with Bitwig's bounce, makes the swell from it and
 * drops the swell onto the same track so that it ends where the selection starts.
 */
final class ReverseReverb {
    static final Bml.Mod MOD = Bml.mod("reverse-reverb");

    private ReverseReverb() { }

    static void run(Target target) {
        try {
            if (target == null) {
                note("Select one or more clips on one track for Reverse Reverb.");
                return;
            }
            CmH project = target.track().cc_(); // its project
            String unavailable = project.RiZ(); // why Bitwig can't bounce now: recording, already bouncing, no engine
            if (unavailable != null) {
                note(unavailable + ".");
                return;
            }
            // Used only when the selection starts with sound; a silent lead-in sets its own length.
            double length = Math.min(Settings.lengthBeats(), target.start());
            rll options = rll.beI(vT.beI); // bounce options: pre-FX
            options.kwH().beI(yvd.sCA); // 32-bit float
            new RenderTask(project, target, length).Gef(options); // start
        } catch (Throwable failure) {
            MOD.log("could not start the render", failure);
            note("Reverse Reverb could not start: " + failure);
        }
    }

    /** After the render: make the swell and place it. Runs on Bitwig's UI thread. */
    static void finish(CmH project, Target target, double lengthBeats, File rendered) {
        Path swellFile = null;
        try {
            Wav src = Wav.read(rendered.toPath());
            int frames = src.left.length;
            if (frames == 0) {
                note("The selection rendered as silence. Nothing was changed.");
                return;
            }
            double peak = Math.max(Reverb.peak(src.left), Reverb.peak(src.right));
            if (peak < 1e-6) {
                note("The selection is silent before its effects. Nothing was changed.");
                return;
            }
            int rate = src.sampleRate;
            double startSec = project.byf(target.start()); // beats to seconds, on the project's tempo map
            float[] srcL = src.left;
            float[] srcR = src.right;
            double swellStart;
            double swellEndSec;
            int onset = onset(src.left, src.right, peak);
            if (onset >= LEAD_IN_MIN_SECONDS * rate) {
                // The selection starts with silence: the swell fills it and ends just before the first
                // sound, which becomes the source.
                swellStart = target.start();
                double onsetSec = startSec + onset / (double) rate;
                swellEndSec = onsetSec - ONSET_MARGIN_SECONDS;
                // Clips and notes sit on the grid: when a grid line lies just before the first sound,
                // the swell ends exactly there, so it joins the clip. It never reaches into the sound.
                double onsetBeat = beatAt(project, onsetSec, target.start(), target.end());
                double grid = Math.floor(onsetBeat * SNAP_PER_BEAT) / SNAP_PER_BEAT;
                if (grid > swellStart) {
                    double gridSec = project.byf(grid); // beats to seconds
                    if (gridSec <= onsetSec && gridSec >= onsetSec - SNAP_WINDOW_SECONDS) swellEndSec = gridSec;
                }
                srcL = java.util.Arrays.copyOfRange(src.left, onset, frames);
                srcR = java.util.Arrays.copyOfRange(src.right, onset, frames);
            } else {
                // The selection starts with sound: the swell goes before it, as long as the setting.
                if (lengthBeats < 0.25) {
                    note("There's no room before the selection for a reverse reverb. Nothing was changed.");
                    return;
                }
                swellStart = target.start() - lengthBeats;
                swellEndSec = startSec;
            }
            // Its length rounded down, so it never reaches into what follows (one sample too many and
            // Bitwig trims the clip it touches).
            double swellStartSec = project.byf(swellStart);
            double seconds = swellEndSec - swellStartSec;
            int length = (int) Math.floor(seconds * rate) - 1;
            if (length < rate / 100) {
                note("The reverse reverb would be too short. Nothing was changed.");
                return;
            }
            double swellBeats = beatAt(project, swellEndSec, swellStart, target.end()) - swellStart;
            double secondsPerBeat = seconds / swellBeats;
            float[][] swell = Reverb.swell(srcL, srcR, length, rate,
                    Settings.decay(), Settings.size(), Settings.brightness() / 100.0, Settings.level());
            swellFile = uniqueName(rendered.toPath());
            double fileBeats = length / (double) rate / secondsPerBeat; // a hair under swellBeats
            Wav.write(swellFile, rate, swell[0], swell[1], fileBeats, 60.0 / secondsPerBeat);
            place(project, target.track(), swellStart, swellFile.toFile());
            MOD.log("reverse reverb: " + swellBeats + " beats from " + swellStart + " -> " + swellFile);
        } catch (Throwable failure) {
            MOD.log("reverse reverb failed", failure);
            note("Reverse Reverb failed, and nothing was changed: " + failure);
            if (swellFile != null) {
                try {
                    Files.deleteIfExists(swellFile);
                } catch (Throwable ignored) {
                    // the file stays in the bounce folder; harmless
                }
            }
        } finally {
            try {
                Files.deleteIfExists(rendered.toPath()); // the intermediate render
            } catch (Throwable ignored) {
                // stays in the bounce folder; harmless
            }
        }
    }

    /** A silent lead-in shorter than this counts as none. */
    private static final double LEAD_IN_MIN_SECONDS = 0.03;
    /** How far before the first sound the swell ends: instruments sound a little after the note starts. */
    private static final double ONSET_MARGIN_SECONDS = 0.005;
    /** The grid the swell's end snaps to: 1/16 beat (a 64th note). */
    private static final double SNAP_PER_BEAT = 16.0;
    /** How far before the first sound a grid line may lie for the swell to end on it. */
    private static final double SNAP_WINDOW_SECONDS = 0.015;
    /** The first sound: the first sample above -50 dB relative to the peak. */
    private static final double ONSET_DB = -50.0;

    private static int onset(float[] l, float[] r, double peak) {
        double threshold = peak * Math.pow(10.0, ONSET_DB / 20.0);
        for (int i = 0; i < l.length; i++) {
            if (Math.abs(l[i]) > threshold || Math.abs(r[i]) > threshold) return i;
        }
        return 0;
    }

    /** The beat at {@code seconds} on the project's tempo map, between {@code lo} and {@code hi} beats. */
    private static double beatAt(CmH project, double seconds, double lo, double hi) {
        for (int i = 0; i < 60; i++) {
            double mid = 0.5 * (lo + hi);
            if (project.byf(mid) < seconds) lo = mid; else hi = mid; // beats to seconds
        }
        return lo;
    }

    /** Bitwig's drop of a file on the track's clip lane at {@code beat}: one Undo step. */
    private static void place(CmH project, PiT track, double beat, File file) {
        CFn lane = track.ZNA(); // the track's arranger clip lane
        Exo context = project.PqZ().DYQ(); // the arranger context, as Bitwig's own drops use
        ArrangerClipInsertionPoint point = new ArrangerClipInsertionPoint(lane, beat, context, null);
        Uuc payload = new Uuc(List.of(new Lpf(file))); // the file, as a drop from the browser carries it
        lYN how = point.unz(payload); // how it will go in
        ila insertion = point.beI(payload, how); // prepare the insertion
        if (insertion == null) throw new IllegalStateException("Bitwig refused to place the swell");
        insertion.Gef((PPR) null); // insert
    }

    /** "<name>-reverse-reverb[-n].wav" next to the render. */
    private static Path uniqueName(Path rendered) {
        String name = rendered.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = (dot > 0 ? name.substring(0, dot) : name).replaceAll("-bounce(-\\d+)?$", "");
        Path dir = rendered.getParent();
        Path p = dir.resolve(base + "-reverse-reverb.wav");
        for (int i = 2; Files.exists(p); i++) p = dir.resolve(base + "-reverse-reverb-" + i + ".wav");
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
