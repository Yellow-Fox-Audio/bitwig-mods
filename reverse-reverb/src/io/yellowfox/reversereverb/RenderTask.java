package io.yellowfox.reversereverb;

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
    private final double lengthBeats;
    private final PKG render;

    RenderTask(CmH project, Target target, double lengthBeats) {
        super(project);
        this.project = project;
        this.target = target;
        this.lengthBeats = lengthBeats;
        this.render = new PKG(target.track(), target.start(), target.end(), project.PqZ().DYQ()); // as Bitwig's own arranger bounces
        beI(render); // add the render to the task
    }

    @Override
    public String beI() { // the progress window's title
        return "Reverse Reverb";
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
            ReverseReverb.MOD.log("render failed: " + message);
            if (message != null && !message.isBlank()) ReverseReverb.note("Reverse Reverb: " + message);
            return;
        }
        if (file == null || !file.isFile()) {
            ReverseReverb.note("Reverse Reverb: the render made no file. Nothing was changed.");
            return;
        }
        ReverseReverb.finish(project, target, lengthBeats, file);
    }
}
