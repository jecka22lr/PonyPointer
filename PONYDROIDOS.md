# C9 for PonyDroidOS

A fork of [C9 by Austin Auyeung](https://github.com/austinauyeung/C9) (Apache-2.0),
tuned for PonyDroidOS R on the Kyocera KYF42. All credit for C9 itself goes upstream.

**Licence:** C9 stays Apache-2.0 (`LICENSE`). Our changes are Copyright (C) 2026 Jecka and the PonyDroidOS
contributors, GPL-3.0-or-later (`LICENSE-PONYDROIDOS`), so Pony Pointer as a whole may only be shared under the GPL, with its source.

Changes in this fork:

- **System input injection.** When installed platform-signed as a system app it holds
  `INJECT_EVENTS` and injects straight into InputManager. Shizuku is not needed.
  On any other phone it behaves exactly like upstream C9.
- **Cursor shapes:** arrow, crosshair, dot, ring.
- **Highlight ring:** the soft yellow circle from old screen-recording tutorials.
  Colour, size, opacity, and an "only while moving" option. Off by default.
- **Click flash:** a quick ring where each click lands.
- **Hide when idle:** the cursor disappears after N seconds without movement.
- Application id `org.ponydroidos.c9`, so it can sit next to upstream C9.
