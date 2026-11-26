package io.yellowfox.bouncetowave;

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
import bitwig.obf.gZu; // a clip-like block with a lane owner (a group track's block)
import bitwig.obf.hmr; // the arranger's time selection
import bitwig.obf.spA; // a track's main clip lane
import bml.actions.ActionContext;
import com.bitwig.flt.document.core.iface.uVN; // what holds tracks (the project or a group)
import com.bitwig.flt.document.core.iface.zCn; // a track in a list
import com.bitwig.flt.document.core.master.CmH; // a project
import com.bitwig.flt.document.core.master.sJU; // a track, as lanes name it

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What is bounced: a time range on one or more tracks. Either the arranger's time selection, or the
 * selected arranger clips (from the first one's start to the last one's end, on every track that
 * has a selected clip). MIDI and audio tracks may be mixed.
 *
 * @param tracks the tracks, in the order they were found
 * @param where  for a group: the group track itself (the track to put the result under); the PiT is its master
 * @param start  where the range starts, in beats
 * @param end    where it ends, in beats
 */
record Target(List<PiT> tracks, java.util.Map<PiT, zCn> where, double start, double end) {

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
            if (log) BounceToWave.MOD.log("could not read the selection", t);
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
        Set<PiT> tracks = new LinkedHashSet<>();
        java.util.Map<PiT, zCn> where = new java.util.HashMap<>();
        for (Object lane : time.MgQ()) { // the lanes in the time selection
            if (!(lane instanceof spA clipLane)) continue; // automation lanes and the like
            sJU owner = clipLane.HGy(); // the lane's track
            PiT t = owner == null ? null : owner.ocs();
            if (t != null) { tracks.add(t); if (owner != null && (Object) owner != t) where.put(t, owner); }
        }
        if (tracks.isEmpty()) return reject(log, "the time selection covers no track");
        return checked(tracks, where, start, end, log);
    }

    private static Target ofItems(List<?> items, boolean log) {
        if (items == null || items.isEmpty()) return reject(log, "nothing selected");
        Set<PiT> tracks = new LinkedHashSet<>();
        java.util.Map<PiT, zCn> where = new java.util.HashMap<>();
        double start = Double.POSITIVE_INFINITY;
        double end = Double.NEGATIVE_INFINITY;
        for (Object item : items) {
            PiT on;
            if (item instanceof gZu block) { // the block of a group track: the whole group, as one track
                sJU owner = block.vNR();
                on = owner == null ? null : owner.ocs();
                if (on == null) return reject(log, "a group block has no track");
                if ((Object) owner != on) where.put(on, owner); // the group itself, not its master
            } else {
                Pb event = item instanceof eOj clip ? clip.qVz() : item instanceof Pb e ? e : null; // the clip's event
                if (event == null) return reject(log, "not a clip: " + item.getClass().getName());
                on = event.daO(); // its track
                if (on == null) return reject(log, "a clip has no track");
            }
            tracks.add(on);
            AwH interval = item instanceof AwH i ? i : null;
            if (interval == null && item instanceof eOj c && c.qVz() instanceof AwH i) interval = i;
            if (interval == null && item instanceof Pb e && e instanceof AwH i) interval = i;
            if (interval == null) return reject(log, "no timeline position: " + item.getClass().getName());
            start = Math.min(start, interval.ie()); // its start
            end = Math.max(end, interval.oiY()); // its end
        }
        return checked(tracks, where, start, end, log);
    }

    private static Target checked(Set<PiT> tracks, java.util.Map<PiT, zCn> where, double start, double end, boolean log) {
        if (!(end > start) || !Double.isFinite(start) || !Double.isFinite(end))
            return reject(log, "bad range " + start + " .. " + end);
        List<PiT> kept = new ArrayList<>();
        for (PiT t : tracks) if (!insideAny(t, tracks, where)) kept.add(t); // a group already holds its children
        return new Target(kept, where, start, end);
    }

    /** Whether {@code t} sits (at any depth) inside another track of {@code all}: that group is bounced instead. */
    private static boolean insideAny(PiT t, Set<PiT> all, java.util.Map<PiT, zCn> where) {
        try {
            uVN parent = ((zCn) t).oHY();
            for (int depth = 0; parent != null && depth < 32; depth++) {
                if (parent instanceof PiT p && p != t && all.contains(p)) return true;
                if (where.containsValue(parent) && where.get(t) != parent) return true; // inside a selected group
                parent = parent instanceof zCn z ? z.oHY() : null;
            }
        } catch (Throwable ignored) {
            // keep the track
        }
        return false;
    }

    private static Target reject(boolean log, String why) {
        if (log) BounceToWave.MOD.log("selection not usable: " + why);
        return null;
    }
}
