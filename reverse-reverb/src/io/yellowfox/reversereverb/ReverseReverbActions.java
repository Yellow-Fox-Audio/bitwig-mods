package io.yellowfox.reversereverb;

import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.actions.Menu;

/**
 * Reverse Reverb: in the right-click menu of arranger clips and of the arranger's time selection,
 * and as an action for a shortcut (Settings > Shortcuts > Arranger), which uses the arranger's
 * active selection.
 */
public final class ReverseReverbActions implements ActionProvider {
    @Override
    public void declare(Actions actions) {
        actions.action("reverse_reverb_make", "Reverse Reverb")
               .in(Menu.selection("arranger_clip"), Menu.selection("arranger_audio_note"),
                   Menu.selection("arranger_clip_time_selection"), Menu.selection("arranger_note_time_selection"),
                   Menu.selection("arranger_note_lane_time_selection"))
               .category("arranger")
               .icon("reverse_icon")
               .visibleWhen(context -> Target.of(context, false) != null)
               .onRun(context -> ReverseReverb.run(Target.of(context, true)));
    }
}
