package io.yellowfox.reversereverb;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/** Settings > Mods > Reverse Reverb. */
public final class ReverseReverbSettings implements PreferenceProvider {
    @Override
    public void declare(Preferences preferences) {
        Page mods = preferences.page("mods", "Mods"); // the shared page: same ID and label in every mod
        Section mine = preferences.section(mods, "reverse_reverb", "Reverse Reverb");
        preferences.dropdown("length", "Swell length", Settings.LENGTH_LABELS)
                   .in(mine)
                   .value(Settings::lengthIndex, Settings::setLengthIndex);
        preferences.slider("decay", "Decay (s)", 0.3, 30)
                   .in(mine)
                   .value(Settings::decay, Settings::setDecay);
        preferences.slider("size", "Size", 0.5, 2.0)
                   .in(mine)
                   .value(Settings::size, Settings::setSize);
        preferences.slider("brightness", "Brightness (%)", 0, 100).wholeNumbers()
                   .in(mine)
                   .value(Settings::brightness, Settings::setBrightness);
        preferences.slider("level", "Level", -24, 6).decibels()
                   .in(mine)
                   .value(Settings::level, Settings::setLevel);
    }
}
