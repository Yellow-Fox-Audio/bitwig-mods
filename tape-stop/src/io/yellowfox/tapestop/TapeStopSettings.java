package io.yellowfox.tapestop;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/** Settings > Mods > Tape Stop. */
public final class TapeStopSettings implements PreferenceProvider {
    @Override
    public void declare(Preferences preferences) {
        Page mods = preferences.page("mods", "Mods"); // the shared page: same ID and label in every mod
        Section mine = preferences.section(mods, "tape_stop", "Tape Stop");
        preferences.slider("depth", "Pitch depth (semitones)", Settings.DEPTH_MIN, Settings.DEPTH_MAX).wholeNumbers()
                   .in(mine)
                   .value(Settings::depth, Settings::setDepth);
    }
}
