package io.yellowfox.tapestop;

import bitwig.obf.Arq; // Bitwig's bounce task
import bitwig.obf.OaR; // what a render makes
import bitwig.obf.PKG; // one arranger render of a track
import bitwig.obf.rll; // bounce options
import com.bitwig.flt.document.core.master.CmH; // a project

import java.io.File;
import java.util.List;

/** Renders the selection's time range of its track to a file, and makes nothing in the project. */
final class RenderTask extends Arq {
    private final CmH project;
    private final Target target;
    private final boolean stop;
    private final double from, to;
    private final PKG render;

    RenderTask(CmH project, Target target, boolean stop, double from, double to) {
        super(project);
        this.project = project;
        this.target = target;
        this.stop = stop;
        this.from = from;
        this.to = to;
        this.render = new PKG(target.track(), target.start(), target.end(), project.PqZ().DYQ()); // as Bitwig's own arranger bounces
        beI(render); // add the render to the task
    }

    @Override
    public String beI() { // the progress window's title
        return stop ? "Tape Stop" : "Tape Start";
    }

    @Override
    public void beI(rll options) { // the tracks the options apply to
        options.Gef(List.of(target.track()));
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
            TapeStop.MOD.log("render failed: " + message);
            if (message != null && !message.isBlank()) TapeStop.note("Tape Stop: " + message);
            return;
        }
        if (file == null || !file.isFile()) {
            TapeStop.note("Tape Stop: the render made no file. Nothing was changed.");
            return;
        }
        TapeStop.finish(project, target, stop, from, to, file);
    }
}
