# DonutSMP Streamer Tool (Fabric, client-side)

Toggleable stream overlay: money tracker + bid/auction tracker. It only reads what your client
already shows (sidebar scoreboard + chat) and draws a HUD. It never sends packets, clicks, or
automates anything on the server.

## Use
- Press **J** (rebindable in Controls) to turn the whole overlay on/off.
- Money: reads "Money/Balance" from the sidebar scoreboard automatically.
  - `/dst money reset`  restart session gain + $/hr
  - `/dst money set 1.5m`  set it by hand if the scoreboard isn't read
  - `/dst money auto`  go back to scoreboard reading
- Bidding:
  - `/dst bid start <seconds> <startingBid> <item>`   (seconds 0 = no timer), e.g. `/dst bid start 120 100k Elytra`
  - Anyone's chat line containing `!bid 250k` is picked up automatically
  - `/dst bid add <name> <amount>`  add one manually (for Twitch/YouTube viewers, etc.)
  - `/dst bid undo`, `/dst bid end`, `/dst bid clear`
- `/dst toggle` does the same as the key.

Amounts accept 1500, 1.5k, 2m, 1b, $3,200.

## Build
Needs JDK 21 and Gradle (or open the folder in IntelliJ IDEA, it imports automatically).
    gradle build
The jar is in `build/libs/donut-streamer-tool-1.0.0.jar` (not the `-sources` one).

## Install with CurseForge
1. In the CurseForge app create a **Fabric** profile for the same Minecraft version as DonutSMP
   (default here is 1.21.4; change `minecraft_version`, `yarn_mappings`, `fabric_version` in gradle.properties if different).
2. Add **Fabric API** to the profile.
3. Profile -> three dots -> Open Folder -> `mods`, drop the jar in.
