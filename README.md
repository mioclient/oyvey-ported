![UI Preview](images/ui.jpg)

# OyVey 1.2.1

OyVey is a Fabric client for Minecraft 1.21.11 with ports from Meteor Client and its add-ons and a configurable enabled-module list.

## Modules

| Category | Module | Description |
| --- | --- | --- |
| Misc | AntiVanish | Reports when someone disappears from the visible player list without a standard leave message. This is a local observation, not proof that the player used vanish. |
| Player | AutoExtinguish | Puts out nearby fires and can optionally place and recover water to extinguish the player. |
| Misc | AutoSign | Fills normal and hanging signs with editable templates. Supports separate front and rear text, optional placement and nearby-sign editing, and automatic dye or glow ink. Rear editing still requires access to the other side of the sign. |
| Misc | AutoWither | Assembles a wither from soul sand or soul soil and wither skeleton skulls, with configurable placement delays and a build preview. |
| Render | NewChunks | Highlights potentially new chunks based on observed fluid flow. Can show chunks with pre-existing flow or ordinary block updates separately and play an optional alert. Markers are estimates and are kept in memory for the current world. |
| Player | Scaffold | Places blocks below the player with optional tower movement, hotbar swapping, a block filter and placement highlights. Enter comma-separated block IDs in `Blocks` to use the whitelist or blacklist. |
| Misc | TreeAura | Plants nearby saplings and applies bone meal, with separate delays and nearest/farthest targeting. |
| Player | Velocity | Replaces the old implementation with separate horizontal and vertical controls for knockback, explosions and fluid currents, plus settings for entity collisions, block push, sinking and fishing pulls. |

### ArrayList HUD

Open **HUD Editor** and enable **ArrayList** in the **Hud** panel. Drag the list to move it. Right-click the list itself to open its settings in the editor. Use **Alignment** to align text left or right, **Order** to sort by displayed name width, and **Background** to switch between shaded rows and text only. A module only appears while it is enabled and its **Drawn** setting is on.

### Building

Use Java 21 and run `.\gradlew-safe.bat remapJar` on Windows. The installable mod is `build/libs/oyvey-1.2.1.jar`.

## Credits

- Base client: [OyVey Ported](https://github.com/mioclient/oyvey-ported).
- Velocity and Scaffold: [Meteor Client](https://github.com/MeteorDevelopment/meteor-client), copyright Meteor Development.
- AntiVanish, AutoExtinguish, AutoWither and TreeAura: [Meteor Rejects](https://github.com/AntiCope/meteor-rejects).
- AutoSign and NewChunks: [Trouser Streak](https://github.com/etianl/Trouser-Streak), with upstream work from [Meteor Tweaks](https://github.com/Declipsonator/Meteor-Tweaks) (AutoSign, copyright 2022 Meteor Tweaks) and [BleachHack](https://github.com/BleachDrinker420/BleachHack) (NewChunks).
- Module porting and integration: keplerqq.
