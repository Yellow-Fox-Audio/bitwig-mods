package io.yellowfox.bouncetowave;

import bitwig.obf.Arq; // Bitwig's bounce task
import bitwig.obf.OaR; // what a render makes
import bitwig.obf.PKG; // one arranger render of a track
import bitwig.obf.PiT; // a track
import bitwig.obf.rll; // bounce options
import com.bitwig.flt.app.Hvv; // the application: runs code later on its UI thread
import com.bitwig.flt.document.core.master.CmH; // a project

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Renders the time range of one track to a file and makes nothing in the project. The tracks of a
 * selection are rendered one after another ({@link #start}): Bitwig names a render after the
 * project and the time of day in seconds, so two renders in one task got the same file and the
 * second overwrote the first. Each finished render is moved to a name of its own before the next
 * one starts; when all are done, {@link BounceToWave#finish} sums them.
 */
final class RenderTask extends Arq {
    private final Run run;
    private final PiT track;
    private final PKG render;

    /** One bounce of a whole selection: the tracks still to render and the files made so far. */
    static final class Run {
        final CmH project;
        final Target target;
        final double endBeat;
        final Supplier<rll> options;
        final List<File> files = new ArrayList<>();
        String firstName; // the first render's own name, for the result's name
        int next;

        Run(CmH project, Target target, double endBeat, Supplier<rll> options) {
            this.project = project;
            this.target = target;
            this.endBeat = endBeat;
            this.options = options;
        }
    }

    /** Starts rendering the selection's tracks, one at a time. */
    static void start(Run run) {
        start(run, 0);
    }

    /** The next track; while Bitwig still finishes the previous bounce, a little later. */
    private static void start(Run run, int tries) {
        if (run.next < run.target.tracks().size() && run.project.RiZ() != null) { // why it can't bounce now
            if (tries < 200) { Hvv.mEL().asyncExec(() -> start(run, tries + 1)); return; }
            BounceToWave.note("Bounce to Wave: " + run.project.RiZ() + ". Nothing was written.");
            BounceToWave.discard(run.files);
            return;
        }
        if (run.next >= run.target.tracks().size()) {
            BounceToWave.finish(run.project, run.target, run.endBeat, run.files, run.firstName);
            return;
        }
        PiT track = run.target.tracks().get(run.next++);
        new RenderTask(run, track).Gef(run.options.get()); // start this track's render
    }

    private RenderTask(Run run, PiT track) {
        super(run.project);
        this.run = run;
        this.track = track;
        this.render = new PKG(track, run.target.start(), run.endBeat, run.project.PqZ().DYQ()); // as Bitwig's own arranger bounces
        beI(render); // add the render to the task
    }

    @Override
    public String beI() { // the progress window's title
        int n = run.target.tracks().size();
        return n > 1 ? "Bounce to Wave (" + run.next + "/" + n + ")" : "Bounce to Wave";
    }

    @Override
    public void beI(rll options) { // the tracks the options apply to
        options.Gef(List.of(track));
    }

    @Override
    public OaR Gef() { // make no clip: only the file
        return OaR.beI;
    }

    @Override
    public void sCA() { // the render has started: nothing changes yet
    }

    @Override
    public void beI(boolean success, String message) { // the render ended and the engine is real time again
        super.beI(success, message);
        File file = render.scr(); // the rendered file
        if (!success) {
            BounceToWave.MOD.log("render failed: " + message);
            if (message != null && !message.isBlank()) BounceToWave.note("Bounce to Wave: " + message);
            discardAll(file);
            return;
        }
        if (file == null || !file.isFile()) {
            BounceToWave.note("Bounce to Wave: a track made no file. Nothing was written.");
            discardAll(null);
            return;
        }
        try {
            // A name of its own, so the next render (same second, same name) can't overwrite it.
            Path own = file.toPath().resolveSibling(".bounce-to-wave-" + System.nanoTime() + "-" + run.files.size() + ".wav");
            Files.move(file.toPath(), own, StandardCopyOption.REPLACE_EXISTING);
            run.files.add(own.toFile());
            BounceToWave.MOD.log("rendered track " + run.next + "/" + run.target.tracks().size() + ": " + file.getName() + " -> " + own.getFileName());
            if (run.firstName == null) run.firstName = file.getName();
        } catch (Throwable t) {
            BounceToWave.MOD.log("could not keep the render", t);
            BounceToWave.note("Bounce to Wave: could not keep a render: " + t.getMessage());
            discardAll(file);
            return;
        }
        Hvv.mEL().asyncExec(() -> start(run)); // the next track, or the sum, once this bounce has let go
    }

    private void discardAll(File last) {
        List<File> all = new ArrayList<>(run.files);
        if (last != null) all.add(last);
        BounceToWave.discard(all);
    }
}
