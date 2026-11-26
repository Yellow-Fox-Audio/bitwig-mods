package io.yellowfox.tapestop;

import bitwig.obf.AwH; // something with a start and an end on the timeline
import bitwig.obf.Pb; // a timeline event (what an arranger clip holds): knows its track
import bitwig.obf.PiT; // a track
import bitwig.obf.WSI; // the selection's editor: applies fade changes, shows their preview
import bitwig.obf.dLc; // a mouse event: knows the modifier keys held
import bitwig.obf.dLi; // the mouse event a drag starts with
import bitwig.obf.dLk; // a mouse drag event
import bitwig.obf.SZB; // a colour
import bitwig.obf.dsD; // the modifier hints a drag shows in the status bar
import bitwig.obf.dwF; // a widget
import bitwig.obf.epr; // converts coordinates between widgets
import bitwig.obf.eqw; // modifier keys
import com.bitwig.base.geom.uXa; // a rectangle in whole pixels: x, y, width, height
import com.bitwig.flt.widget.core.timeline.KSR; // the arranger widget that makes a clip's fade handles
import com.bitwig.flt.widget.core.timeline.interaction.AbstractClipFadeDragAction;
import com.bitwig.graphics.ijY; // Bitwig's drawing context (Cairo underneath)
import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.flt.widget.core.timeline.interaction.AbstractEventTimeDragAction;
import com.bitwig.flt.widget.core.timeline.interaction.AbstractFadeDragAction;
import com.bitwig.flt.widget.core.timeline.interaction.ClipFadeInDragAction;
import com.bitwig.flt.widget.core.timeline.interaction.ClipFadeOutDragAction;

import java.util.List;

/**
 * Cmd + drag a clip's fade handle (Ctrl on Windows and Linux): on release, the fade's part of
 * the clip becomes a Tape Stop (fade-out) or Tape Start (fade-in) instead of a volume fade.
 * Bitwig's own drag keys stay as they are: Shift turns snapping off, Alt is fine adjustment.
 */
public final class TapeStopHooks {
    /** The primary modifier (Cmd on macOS) was held at the drag's last mouse event. */
    private static volatile boolean primaryHeld;

    /**
     * The clip lane under the mouse, from the last fade handles Bitwig made: the lane widget and its
     * rectangle in its own coordinates (x, y, width, height). Noted again when a fade drag starts,
     * with where the mouse went down in the timeline's coordinates.
     */
    private static volatile long[] lastRect, dragRect;
    private static volatile dwF lastLane, dragLane;
    private static volatile double downY;
    private static volatile boolean loggedPaint;
    /** Logic's colour for a speed fade. */
    private static final SZB RED = new SZB(0.95f, 0.22f, 0.20f, 1.0f);

    private TapeStopHooks() { }

    /** Bitwig makes a clip's fade handles when the mouse is over it: note the clip's rectangle. */
    @Hook(target = KSR.class, method = "byf", at = At.ENTRY, id = "fade-handles-rect")
    public static void fadeHandlesRect(@This KSR lane, @Arg(6) uXa rect) {
        if (rect == null) return;
        lastRect = new long[]{rect.MgQ(), rect.BBg(), rect.unz(), rect.Anf()}; // x, y, width, height
        lastLane = lane;
    }

    /**
     * A clip fade drag always asks to paint: Bitwig asks only once, when the drag starts, usually
     * before Cmd is pressed, and never paints an action that said no. The paint draws only with Cmd.
     */
    @Hook(target = AbstractClipFadeDragAction.class, method = "wantsToPaint", at = At.OVERRIDE_INSTEAD, id = "fade-wants-paint")
    public static boolean fadeWantsPaint(@This AbstractClipFadeDragAction action) {
        return true;
    }

    @Hook(target = AbstractClipFadeDragAction.class, method = "paint", at = At.OVERRIDE_AFTER_SUPER, id = "fade-paint")
    public static void fadePaint(@This AbstractClipFadeDragAction action, @Arg(0) ijY g) {
        if (!primaryHeld) return;
        try {
            long[] r = dragRect;
            if (r == null || !(action.mReferenceEvent instanceof AwH clip)) return;
            boolean out = action instanceof ClipFadeOutDragAction;
            double start = clip.ie(), end = clip.oiY();
            double handle = Math.max(start, Math.min(end, action.getMouseDownEventTime() + action.mTimeDelta));
            // The lane's top and bottom in the timeline's coordinates; the mouse went down on the
            // fade handle at the clip's top edge, so if that is not inside, go by the mouse instead.
            double top = r[1], bottom = r[1] + r[3];
            dwF lane = dragLane;
            if (lane != null) {
                top = epr.Gef(lane, r[1], action.getWidget()); // y from the lane to the timeline
                bottom = epr.Gef(lane, r[1] + r[3], action.getWidget());
            }
            if (!(downY >= top - 2 && downY <= bottom + 2)) { top = downY - 4; bottom = top + r[3]; }
            if (!loggedPaint) {
                loggedPaint = true;
                TapeStop.MOD.log(String.format(java.util.Locale.ROOT, "red line: top %.1f bottom %.1f (mouse down y %.1f), x %.1f..%.1f",
                        top, bottom, downY, action.timeToX(out ? handle : start), action.timeToX(out ? end : handle)));
            }
            double x1 = action.timeToX(out ? handle : start), x2 = action.timeToX(out ? end : handle);
            g.ZRB(); // save
            g.gNZ(); // new path
            g.Gef(RED); // colour
            g.BBg(2.0); // line width
            if (out) { g.Gef(x1, top); g.beI(x2, bottom); } // move to, line to
            else { g.Gef(x1, bottom); g.beI(x2, top); }
            g.wLf(); // stroke
            g.jTs(); // restore
        } catch (Throwable t) {
            TapeStop.MOD.log("could not draw the red fade line", t);
            primaryHeld = false;
        }
    }

    /** "Cmd: Tape Stop" among the drag's hints in the status bar. */
    @Hook(target = AbstractClipFadeDragAction.class, method = "collectDragModifierToggles", at = At.OVERRIDE_AFTER_SUPER, id = "fade-hints")
    public static void fadeHints(@This AbstractClipFadeDragAction action, @Arg(0) dsD hints) {
        try {
            hints.beI(action instanceof ClipFadeOutDragAction ? "Tape Stop" : "Tape Start", eqw.Gef(eqw.beI)); // label, key
        } catch (Throwable t) {
            TapeStop.MOD.log("could not add the status bar hint", t);
        }
    }

    private static boolean primary(dLc event) {
        try {
            eqw keys = event.ymo(); // the modifier keys held
            return keys != null && (keys.ymo() & eqw.beI) != 0; // the key mask; beI: the primary modifier's bit
        } catch (Throwable t) {
            return false;
        }
    }

    @Hook(target = AbstractFadeDragAction.class, method = "beginEventEditing", at = At.ENTRY, id = "fade-drag-begin")
    public static void fadeDragBegin(@This AbstractFadeDragAction action, @Arg(0) dLi event, @Arg(1) Object reference) {
        primaryHeld = event != null && primary(event);
        dragRect = lastRect;
        dragLane = lastLane;
        loggedPaint = false;
        try {
            downY = epr.Gef(event.MgQ(), event.dvk(), action.getWidget()); // mouse y, from its widget to the timeline
        } catch (Throwable t) {
            downY = Double.NaN;
        }
        try {
            long[] r = dragRect;
            if (r != null && reference instanceof AwH clip)
                TapeStop.MOD.log(String.format(java.util.Locale.ROOT, "fade drag: clip rect x %d y %d w %d h %d; timeToX start %.1f end %.1f",
                        r[0], r[1], r[2], r[3], action.timeToX(clip.ie()), action.timeToX(clip.oiY())));
        } catch (Throwable ignored) {
            // only a log line
        }
    }

    @Hook(target = AbstractEventTimeDragAction.class, method = "updateEditEvents", at = At.ENTRY, id = "drag-move")
    public static void dragMove(@Arg(0) dLk event) {
        if (event != null) primaryHeld = primary(event);
    }

    /** Instead of Bitwig applying the fade at the end of the drag. */
    @Hook(target = AbstractFadeDragAction.class, method = "finishEventEditing", at = At.REPLACE_CALL,
          callOwner = AbstractFadeDragAction.class, call = "adjustFadeTime", occurrence = 1, id = "fade-drag-finish")
    public static void fadeDragFinish(AbstractFadeDragAction action, WSI editor, List events, Object reference, double delta) {
        if (primaryHeld) {
            primaryHeld = false;
            try {
                if (tape(action, editor, reference, delta)) return;
            } catch (Throwable t) {
                TapeStop.MOD.log("Cmd + fade: could not make the tape effect", t);
            }
        }
        action.adjustFadeTime(editor, events, reference, delta); // Bitwig's own fade
    }

    /** True when the drag became a tape effect (and the fade is left as it was). */
    private static boolean tape(AbstractFadeDragAction action, WSI editor, Object reference, double delta) {
        boolean out = action instanceof ClipFadeOutDragAction;
        if (!out && !(action instanceof ClipFadeInDragAction)) {
            TapeStop.MOD.log("Cmd + fade on " + action.getClass().getName() + ": not a clip fade, left to Bitwig");
            return false;
        }
        if (!(reference instanceof AwH clip) || !(reference instanceof Pb event)) {
            TapeStop.MOD.log("Cmd + fade: unexpected clip " + (reference == null ? "null" : reference.getClass().getName()));
            return false;
        }
        double start = clip.ie(), end = clip.oiY(); // the clip's start and end, in beats
        double downEvent = action.getMouseDownEventTime(), downMouse = action.getMouseDownTime();
        // Where the fade handle ends up: where it was at mouse down, moved by the drag.
        double handle = downEvent + delta;
        if (!(handle > start && handle < end)) handle = downMouse + delta; // not a position after all
        TapeStop.MOD.log(String.format(java.util.Locale.ROOT,
                "Cmd + fade %s: clip %.4f..%.4f, down event %.4f, down mouse %.4f, delta %.4f -> handle %.4f",
                out ? "out" : "in", start, end, downEvent, downMouse, delta, handle));
        if (!(handle > start && handle < end)) return false;
        double from = out ? handle : start, to = out ? end : handle;
        if (to - from < 1.0 / 64) return false; // too short to hear: a plain fade then
        PiT track = event.daO(); // its track
        if (track == null) return false;
        try {
            editor.kys().FCy(); // clear the fade preview, as Bitwig does when a drag is cancelled
        } catch (Throwable t) {
            TapeStop.MOD.log("could not clear the fade preview", t);
        }
        // The whole clip is rendered and replaced, the effect only on the fade's part: a new clip
        // for the fade alone would leave a seam inside the audio, and Bitwig's clip edges click there.
        TapeStop.run(new Target(track, start, end), out, from, to);
        return true;
    }
}
