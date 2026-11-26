package io.yellowfox.tapestop;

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
 * Tape Stop / Tape Start: renders the selection pre-FX with Bitwig's bounce, slows it down to a
 * standstill (or speeds it up from one) and puts it back in place of the selection.
 */
final class TapeStop {
    static final Bml.Mod MOD = Bml.mod("tape-stop");

    private TapeStop() { }

    static void run(Target target, boolean stop) {
        if (target == null) { run(null, stop, 0, 0); return; }
        run(target, stop, target.start(), target.end());
    }

    /**
     * Renders {@code target} and makes the tape effect over {@code from .. to} (beats) inside it;
     * the rest of the target stays the original audio, in the same new clip, so there is no seam.
     */
    static void run(Target target, boolean stop, double from, double to) {
        String what = stop ? "Tape Stop" : "Tape Start";
        try {
            if (target == null) {
                note("Make a time selection on one track for " + what + ".");
                return;
            }
            CmH project = target.track().cc_(); // its project
            String unavailable = project.RiZ(); // why Bitwig can't bounce now: recording, already bouncing, no engine
            if (unavailable != null) {
                note(unavailable + ".");
                return;
            }
            rll options = rll.beI(vT.beI); // bounce options: pre-FX
            options.kwH().beI(yvd.sCA); // 32-bit float
            new RenderTask(project, target, stop, from, to).Gef(options); // start
        } catch (Throwable failure) {
            MOD.log("could not start the render", failure);
            note(what + " could not start: " + failure);
        }
    }

    /** After the render: make the tape effect and put it in place. Runs on Bitwig's UI thread. */
    static void finish(CmH project, Target target, boolean stop, double from, double to, File rendered) {
        String what = stop ? "Tape Stop" : "Tape Start";
        Path outFile = null;
        try {
            Wav src = Wav.read(rendered.toPath());
            if (src.left.length == 0) {
                note("The selection rendered as silence. Nothing was changed.");
                return;
            }
            int rate = src.sampleRate;
            double startSec = project.byf(target.start()); // beats to seconds, on the project's tempo map
            double endSec = project.byf(target.end());
            double seconds = endSec - startSec;
            // Reaching the target's end, the result is rounded up to cover it to the last sample: a
            // sliver of the original left behind would click (at most it trims a following clip by
            // part of a sample). Otherwise it is rounded down and joins the clip's own audio.
            boolean toEnd = to >= target.end() - 1e-9;
            int length = toEnd ? (int) Math.ceil(seconds * rate)
                               : Math.min((int) Math.floor(seconds * rate) - 1, src.left.length);
            int a = Math.max(0, Math.min(length, (int) Math.round((project.byf(from) - startSec) * rate)));
            int b = Math.max(0, Math.min(length, (int) Math.round((project.byf(to) - startSec) * rate)));
            if (length < rate / 50 || (stop ? length - a : b) < rate / 50) {
                note("The selection is too short for " + what + ". Nothing was changed.");
                return;
            }
            float[][] out = Varispeed.splice(src.left, src.right, length, stop ? a : b, stop, Settings.depth());
            double secondsPerBeat = seconds / (target.end() - target.start());
            outFile = uniqueName(rendered.toPath(), stop ? "tape-stop" : "tape-start");
            Wav.write(outFile, rate, out[0], out[1], length / (double) rate / secondsPerBeat, 60.0 / secondsPerBeat);
            place(project, target.track(), target.start(), outFile.toFile());
            MOD.log(what + ": " + target.start() + " .. " + target.end() + " -> " + outFile);
        } catch (Throwable failure) {
            MOD.log(what + " failed", failure);
            note(what + " failed, and nothing was changed: " + failure);
            if (outFile != null) {
                try {
                    Files.deleteIfExists(outFile);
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

    /** Bitwig's drop of a file on the track's clip lane at {@code beat}: one Undo step. */
    private static void place(CmH project, PiT track, double beat, File file) {
        CFn lane = track.ZNA(); // the track's arranger clip lane
        Exo context = project.PqZ().DYQ(); // the arranger context, as Bitwig's own drops use
        ArrangerClipInsertionPoint point = new ArrangerClipInsertionPoint(lane, beat, context, null);
        Uuc payload = new Uuc(List.of(new Lpf(file))); // the file, as a drop from the browser carries it
        lYN how = point.unz(payload); // how it will go in
        ila insertion = point.beI(payload, how); // prepare the insertion
        if (insertion == null) throw new IllegalStateException("Bitwig refused to place the result");
        insertion.Gef((PPR) null); // insert
    }

    /** "<name>-tape-stop[-n].wav" next to the render. */
    private static Path uniqueName(Path rendered, String suffix) {
        String name = rendered.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = (dot > 0 ? name.substring(0, dot) : name).replaceAll("-bounce(-\\d+)?$", "");
        Path dir = rendered.getParent();
        Path p = dir.resolve(base + "-" + suffix + ".wav");
        for (int i = 2; Files.exists(p); i++) p = dir.resolve(base + "-" + suffix + "-" + i + ".wav");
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
