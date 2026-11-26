# Arranger: Reverse Reverb

One click for a reverse reverb swell into a clip.

Right-click one or more arranger clips on one track (audio or MIDI), or a time selection on one track, and choose **Reverse Reverb**. Or give it a key in **Settings > Shortcuts > Arranger**: the shortcut uses the arranger's active selection (the time selection if you just made one, else the selected clips). The mod:

1. renders the clips' time range of that track **pre-FX** with Bitwig's own bounce (for an instrument track: the instrument's output, before the track's effects);
2. reverses that audio, runs it through its reverb (wet only), and reverses the tail back, so it swells up into the clip;
3. places the swell on the **same track**, ending exactly where the selection starts.

**Choose the length by selecting.** Start a time selection where the swell should begin, before the note, and drag it to the end of the note. The silent part at the start becomes the swell: it fills that space and ends exactly on the grid line (1/16 beat) just before the first sound, so it joins the clip; with no grid line within 15 ms before the sound it ends 5 ms before it (instruments sound a little after the note starts). It never reaches into the sound. The Swell length setting is then not used. A selection that starts with sound gets a swell before it, as long as the setting.

Placing the swell is one Undo step. It plays through the track's effects, fader and sends like the clip itself, so nothing changes in the mix. Whatever is on the track in the swell's time range is replaced, as when you drop a file there.

The swell is saved in the project's `bounce` folder as `<track>-reverse-reverb.wav`.

## Settings

**Settings > Mods > Reverse Reverb**:

| Setting | What it does |
|---|---|
| Swell length | 1 beat, 2 beats, 1 bar (default), 2 bars or 4 bars, for a selection that starts with sound. Shorter when it starts closer to the project start. |
| Decay (s) | The reverb's decay time (RT60), default 4 s. |
| Size | Room size, 0.5 to 2 (default 1). |
| Brightness (%) | High-frequency damping: low is dark, high is bright (default 60 %). |
| Level | The swell's peak relative to the clip's peak (default -3 dB). |

## Needs

Framework: Actions and Menus and Framework: Settings. Written for Bitwig Studio 6.1.7 on macOS.
