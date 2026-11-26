package io.yellowfox.reversereverb;

import bitwig.obf.AwH; // something with a start and an end on the timeline
import bitwig.obf.Exo; // the project's arranger: its selections
import bitwig.obf.GRp; // a selection: what is selected
import bitwig.obf.Pb; // a timeline event (what an arranger clip holds)
import bitwig.obf.PiT; // a track
import bitwig.obf.QCB; // a time selection: start and end
import bitwig.obf.aZJ; // the arranger panel
import bitwig.obf.bju; // a view's selection, as the right-click menu gets it
import bitwig.obf.dwF; // a widget that holds other widgets (the project window)
import bitwig.obf.eOj; // an arranger clip
import bitwig.obf.hmr; // the arranger's time selection
import bitwig.obf.spA; // a track's main clip lane
import bml.actions.ActionContext;
import com.bitwig.flt.document.core.master.CmH; // a project
import com.bitwig.flt.document.core.master.sJU; // a track, as lanes name it

import java.util.List;

/**
 * What the swell is made for: a time range on one track. Either the arranger's time selection,
 * or the selected arranger clips on one track (from the first one's start to the last one's end).
 *
 * @param track the track
 * @param start where the range starts, in beats
 * @param end   where it ends, in beats
 */
record Target(PiT track, double start, double end) {

    /**
     * What the action was run on: in a right-click menu the selection it was opened on; from a
     * shortcut or the Commander the arranger's active selection. Null when nothing usable is
     * selected (reason in the mod log when {@code log}).
     */
    static Target of(ActionContext context, boolean log) {
        try {
            if (context == null) return reject(log, "no context");
            if (context.selection() instanceof bju view) {
                GRp selection = view.unz(); // the selection behind the view
                if (selection instanceof hmr time) return ofTime(time, log);
                return ofItems(selection == null ? null : selection.MgQ(), log); // the selected objects
            }
            CmH project = project(context.widget());
            if (project == null) return reject(log, "no arranger found");
            Exo arranger = project.PqZ().DYQ(); // the arranger's selections
            if (arranger.iqe()) return ofTime(arranger.nhI(), log); // the time selection is the active one
            return ofItems(arranger.XUO().MgQ(), log); // else the selected clips
        } catch (Throwable t) {
            if (log) ReverseReverb.MOD.log("could not read the selection", t);
            return null;
        }
    }

    /** The project shown in the window a shortcut was pressed in. */
    private static CmH project(Object widget) {
        if (!(widget instanceof dwF window)) return null;
        Object panel = widget instanceof aZJ ? widget : window.Bqk(aZJ.class).findFirst().orElse(null); // the arranger panel
        if (!(panel instanceof aZJ arranger)) return null;
        Object doc = arranger.yAy().z3j(); // its project
        return doc instanceof CmH p ? p : null;
    }

    private static Target ofTime(hmr time, boolean log) {
        QCB range = time; // start and end
        double start = range.scr();
        double end = range.ZRB();
        PiT track = null;
        for (Object lane : time.MgQ()) { // the lanes in the time selection
            if (!(lane instanceof spA clipLane)) continue; // automation lanes and the like
            sJU owner = clipLane.HGy(); // the lane's track
            PiT t = owner == null ? null : owner.ocs();
            if (t == null) continue;
            if (track != null && track != t) return reject(log, "the time selection covers more than one track");
            track = t;
        }
        if (track == null) return reject(log, "the time selection covers no track");
        return checked(track, start, end, log);
    }

    private static Target ofItems(List<?> items, boolean log) {
        if (items == null || items.isEmpty()) return reject(log, "nothing selected");
        PiT track = null;
        double start = Double.POSITIVE_INFINITY;
        double end = Double.NEGATIVE_INFINITY;
        for (Object item : items) {
            Pb event = item instanceof eOj clip ? clip.qVz() : item instanceof Pb e ? e : null; // the clip's event
            if (event == null) return reject(log, "not a clip: " + item.getClass().getName());
            PiT on = event.daO(); // its track
            if (on == null) return reject(log, "a clip has no track");
            if (track != null && track != on) return reject(log, "clips on more than one track");
            track = on;
            AwH interval = item instanceof AwH i ? i : event instanceof AwH i ? i : null;
            if (interval == null) return reject(log, "no timeline position: " + item.getClass().getName());
            start = Math.min(start, interval.ie()); // its start
            end = Math.max(end, interval.oiY()); // its end
        }
        return checked(track, start, end, log);
    }

    private static Target checked(PiT track, double start, double end, boolean log) {
        if (!(end > start) || !Double.isFinite(start) || !Double.isFinite(end))
            return reject(log, "bad range " + start + " .. " + end);
        return new Target(track, start, end);
    }

    private static Target reject(boolean log, String why) {
        if (log) ReverseReverb.MOD.log("selection not usable: " + why);
        return null;
    }
}
