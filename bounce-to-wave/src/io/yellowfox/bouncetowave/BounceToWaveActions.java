package io.yellowfox.bouncetowave;

import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.actions.Menu;

/**
 * Bounce to Wave: in the right-click menu of arranger clips and of the arranger's time selection,
 * and as an action for a shortcut (Settings > Shortcuts > Arranger), which uses the arranger's
 * active selection.
 */
public final class BounceToWaveActions implements ActionProvider {
    @Override
    public void declare(Actions actions) {
        actions.action("bounce_to_wave_make", "Bounce to Wave")
               .in(Menu.selection("arranger_clip"), Menu.selection("arranger_audio_note"),
                   Menu.selection("arranger_clip_time_selection"), Menu.selection("arranger_note_time_selection"),
                   Menu.selection("arranger_note_lane_time_selection"))
               .category("arranger")
               .icon("bounce_icon")
               .visibleWhen(context -> Target.of(context, false) != null)
               .onRun(context -> BounceToWave.run(Target.of(context, true)));
    }
}
