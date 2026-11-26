# Arranger: Tape Stop & Start

A tape stop or tape start in one click, like Logic's Slow Down / Speed Up fades.

## Cmd + fade handle

Hold **Cmd** (Ctrl on Windows and Linux) while you drag a clip's **fade-out** or **fade-in** handle. While you drag you see the usual fade; when you let go, that part of the clip becomes a **Tape Stop** (fade-out) or **Tape Start** (fade-in) instead, and the clip keeps no volume fade. While Cmd is held the fade line turns red, as in Logic, and the status bar shows **Cmd: Tape Stop** (or **Tape Start**) next to Bitwig's own drag hints. Without Cmd the handle works as always; Shift (no snapping) and Alt (fine adjustment) still work with Cmd. The whole clip is rendered and replaced by one new clip: the original audio up to the fade, then the tape effect, with no seam in between (a separate clip for the fade alone clicked at the join). Warps and edits in the clip are baked into the new audio. To change the length, Undo and drag again.

Start from a clip without a fade: an existing fade is in the audio that gets slowed down.

## Time selection

Make a time selection on one track (or select clips on one track), right-click it and choose **Tape Stop** or **Tape Start**. Or give them keys in **Settings > Shortcuts > Arranger**. The mod:

1. renders the selection of that track **pre-FX** with Bitwig's own bounce (for an instrument track: the instrument's output, before the track's effects);
2. plays it at a speed that runs down (**Tape Stop**) or up (**Tape Start**), so pitch and time move together, as on a tape machine. The pitch moves evenly, 36 semitones (to 1/8 speed) along a smooth curve that leaves and lands gently; an equal-power volume fade over the slow half takes it to silence (stop) or out of it (start);
3. puts the result back in place of the selection, as one Undo step.

Tape Stop begins exactly like the original, and Tape Start ends exactly like it, so the side that joins the rest of the clip carries on without a jump. After a Tape Stop, whatever follows the selection on the track still plays: select up to the end of the clip for a full stop.

The result plays through the track's effects, fader and sends like the clip itself. Whatever is on the track in the selection is replaced, as when you drop a file there. It is saved in the project's `bounce` folder as `<track>-tape-stop.wav` or `<track>-tape-start.wav`.

## Needs

Framework: Actions and Menus. Written for Bitwig Studio 6.1.7 on macOS (runs on 6.1.8 with the map from `bitwig-mods/mapmaker`).
