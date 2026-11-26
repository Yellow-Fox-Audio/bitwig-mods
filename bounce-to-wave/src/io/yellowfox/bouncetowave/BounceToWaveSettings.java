package io.yellowfox.bouncetowave;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/** Settings > Mods > Bounce to Wave. */
public final class BounceToWaveSettings implements PreferenceProvider {
    @Override
    public void declare(Preferences preferences) {
        Page mods = preferences.page("mods", "Mods"); // the shared page: same ID and label in every mod
        Section mine = preferences.section(mods, "bounce_to_wave", "Bounce to Wave");
        preferences.dropdown("point", "Bounce point", Settings.POINT_LABELS)
                   .in(mine)
                   .value(Settings::pointIndex, Settings::setPointIndex);
        preferences.slider("tail", "Tail (s)", 0, 30)
                   .in(mine)
                   .value(Settings::tail, Settings::setTail);
    }
}
