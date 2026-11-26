# Arranger: Bounce to Wave

Select clips or a time range and bounce them to **one WAV file**.

Right-click one or more arranger clips, or a time selection, on **one or more tracks** (audio and MIDI may be mixed) and choose **Bounce to Wave**. Or give it a key in **Settings > Shortcuts > Arranger**: the shortcut uses the arranger's active selection (the time selection if you just made one, else the selected clips). The mod:

1. renders the selected time range of every track with Bitwig's own bounce, at the bounce point you chose in the settings;
2. sums the renders into one stereo 32-bit float file;
3. saves it in the project's `bounce` folder as `<first track>[-plus-n]-bounce-to-wave.wav`;
4. puts it on a **new audio track right under the lowest selected track** (in the same group; under a selected group track, outside it), starting where the selection starts, as one Undo step.

With selected clips the range runs from the first clip's start to the last clip's end, on every track that has a selected clip. The tracks you bounced are not changed; Undo removes the new track again.

## Settings

**Settings > Mods > Bounce to Wave**:

| Setting | What it does |
|---|---|
| Bounce point | **Pre-FX**: the instrument or clip output, before the track's effects. **Pre-fader**: after the effects, before the fader and pan. **Post-fader** (default): after the fader and pan, as the track sounds. |
| Tail (s) | Extra time after the end of the selection, so reverb and delay tails ring out. 0 by default. |

## Notes

- The sum is plain addition, so it can go over full scale. The file is 32-bit float, so nothing clips; the notification says when the peak is over 0 dB.
- Sends, return tracks and the master channel are not part of the file. A group's block in the arranger (the row of the group track) bounces the whole group, with its group effects; tracks inside a selected group are skipped, so nothing is counted twice.
- A track that is silent at the chosen bounce point adds nothing; a selection that is silent everywhere writes no file.

## Needs

Framework: Actions and Menus and Framework: Settings. Written for Bitwig Studio 6.1.7 on macOS; works on 6.1.10 through Patchbay's map.
