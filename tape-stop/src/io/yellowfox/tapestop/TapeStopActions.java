package io.yellowfox.tapestop;

import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.actions.Menu;

/**
 * Tape Stop and Tape Start: in the right-click menu of the arranger's time selection and of
 * selected clips, and as actions for a shortcut (Settings > Shortcuts > Arranger), which use the
 * arranger's active selection.
 */
public final class TapeStopActions implements ActionProvider {
    @Override
    public void declare(Actions actions) {
        declare(actions, "tape_stop_make", "Tape Stop", true);
        declare(actions, "tape_start_make", "Tape Start", false);
    }

    private static void declare(Actions actions, String id, String label, boolean stop) {
        actions.action(id, label)
               .in(Menu.selection("arranger_clip_time_selection"), Menu.selection("arranger_note_time_selection"),
                   Menu.selection("arranger_note_lane_time_selection"),
                   Menu.selection("arranger_clip"), Menu.selection("arranger_audio_note"))
               .category("arranger")
               .visibleWhen(context -> Target.of(context, false) != null)
               .onRun(context -> TapeStop.run(Target.of(context, true), stop));
    }
}
