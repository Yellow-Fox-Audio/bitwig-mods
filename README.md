# Yellow Fox Bitwig mods

Mods for [Bitwig Studio](https://www.bitwig.com) that run in [Patchbay](https://github.com/shaboogen-dev/Patchbay), the mod loader for Bitwig.

| Mod | What it does |
|---|---|
| **Arranger: Bounce to Wave** | Right-click clips or a time selection on one or more tracks (MIDI and audio mixed, groups too) → one WAV of all of them, on a new audio track under the selection. Pre-FX, pre-fader or post-fader, with an optional tail. |
| **Arranger: Reverse Reverb** | Right-click clips or a time selection → a reverse reverb swell on the same track, rendered with Bitwig's own bounce. |
| **Arranger: Tape Stop & Start** | Cmd-drag a clip's fade corner → a tape stop (fade-out) or tape start (fade-in) instead of a fade. Also on a time selection. |

Each mod has its own README in its folder.

## Install

**With the [Patchbay Launcher](https://github.com/arius77R/patchbay-launcher):** Sources → Mods → **+ Add**, type the name of this repository (`owner/repository`, as in the address bar), **Check**, then tick the mods under Mods → Arranger and **Install ticked**. The launcher also installs the frameworks they need and tells you about updates.

**By hand:** download `<mod>-<version>.zip` from [Releases](../../releases), then in Patchbay: Mods → **Add Mod…** and pick the zip. The mods need Patchbay's *Action Menu Composition* and *Preferences Composition* frameworks (they ship with Patchbay).

The mods are built against Bitwig Studio 6.1.7 (macOS); Patchbay's maps translate them to other Bitwig versions and platforms. Tested on macOS with Bitwig 6.1.7 – 6.1.10.

## Licence

MIT, see [LICENSE](LICENSE). Not affiliated with Bitwig GmbH.
