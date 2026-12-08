# Changelog

## 0.7.5
No network or config format change.
- LumenBackpacks 0.4.2 size cap (1,000,000 bytes per backpack): filling the shulkers inside a backpack can no longer grow it past that. What does not fit stays in the chest (or goes to another shulker). Topping up stacks already there still works, also in a backpack over the cap.
- Built against LumenBackpacks 0.4.2. Older versions have no cap, so none is checked.
- Tests: closed and open backpack, several shulkers filled in one tick, over-cap backpack.

## 0.7.4
No network or config format change.
- Fixed: a LumenBackpacks backpack sitting in a chest (or a chest item or bundle carrying one) was moved into a shulker. It now stays where it is. Detected by `custom_data` only, LumenBackpacks is not needed.
- LumenMirror mirrors and markers and LumenBackpacks power items are now their own type: separate group in per-item mode, category rules and include/whitelist entries naming the base item do not pick them up (exclude/blacklist still protect them), and they never go into a shulker that holds the ordinary base item.
- Tests: both cases in the server test.

## 0.7.3
- Fix: the keybinds category showed the raw translation key in Controls (the lang key was `key.categories.lumenchesttoshulker`, the game looks up `key.category.lumenchesttoshulker.main`). English and Spanish fixed.
- Docs: README now matches the code (button position, chests opened by others are not skipped, stacked empty shulkers are peeled one at a time, hotbar shulkers are not used).
- Tests: translation files are checked for equal keys and the keys the game looks up; one shared, synchronized Minecraft bootstrap for the unit tests with a fixed class order; the server test gained run 9 (named/coloured shulkers with content, a stack of 16 empty shulkers with 3 free slots, items with components, non-stackable items, an untouched ender chest and placed shulker, counted by item AND components) and run 10 (player walks away mid-job: clean cancel). The server test port can be set with `-Pservertest.port=N` (default 25816).

## 0.7.2
- Compatible with LumenBackpacks 0.4.0 (27/54/81/108 slots with scrolling): shulkers in any slot, including hidden rows, are found and used. The optional dependency is now `>=0.4.0`.
- Tests: new server-test runs with a 108-slot backpack whose shulkers sit only in slots above 54, closed and open (item conservation by count).

## 0.7.1
- Keybinds are now unbound by default; assign them in Controls.

## 0.7.0
- New: if LumenBackpacks is installed, the shulker boxes inside the player's backpacks (worn first, then carried) are also destinations, with the same rules as inventory shulkers (never emptied, nothing lost or duplicated, inventory ones fill first). Works with the backpack open. Stacks of empty shulkers inside a backpack are not split.
- New server option `useBackpackShulkers` (default true); no effect without LumenBackpacks, which stays an optional dependency (only its server API is used).
- Server test now also runs with a worn backpack (closed and open); conservation fuzz extended with backpack bins.

## 0.6.0
- Renamed from ChestToShulker to LumenChestToShulker. Mod id is now `lumenchesttoshulker`, the jar is `lumenchesttoshulker-<version>+26.3.jar`, the Java package is `dev.lumenmc.chesttoshulker`.
- Network channel ids moved to the `lumenchesttoshulker` namespace: client and server must both be 0.6.0; older jars stay inert.
- Config folder moved to `config/lumenchesttoshulker/`. On first start the old `config/chesttoshulker/config.json` and `client.json` are copied once (the old folder is not deleted).
- The operator command is now `/lumenchesttoshulker` (was `/chesttoshulker`). Keybinds are reset, and saved button positions (Screen buttons) are lost because their ids carry the mod id.
- Uses LumenUI 0.3.0 (the renamed LeivurUI); the optional dependency id is now `lumenui`.

## 0.5.3
- Fix: the client crashed on startup without LeivurUI installed (the panel screen was constructed straight from the client class). LeivurUI is optional again, as documented. No change for players who have it. The server side is unchanged.

## 0.5.2
- Network channel ids now end in `_v2`. Clients on an older jar no longer share a channel with the server, so the mod stays inactive for them instead of causing a decode error. Client and server must both be 0.5.2.

## 0.5.1
- The unload button (empty full shulkers into an open chest) moved to StashRange, which is about moving items between your inventory and containers. Nothing else changes.

## 0.5.0
- New unload button on open chests, double chests and barrels: empties up to 2 full shulker boxes from your inventory into the open container, instantly. Whatever does not fit stays in its shulker. Hidden by default: turn it on in LeivurUI, "Screen buttons" (without LeivurUI it is always shown).

## 0.3.0
- New server options `enabled` and `disabledDimensions`.
- New operator commands `/chesttoshulker show|get|set|reload`; changes apply without a restart (categories included).
- A config file that cannot be parsed is no longer silently replaced by defaults: the error is logged and the previous settings are kept.
- Fix: a shulker's "used" state and the group key no longer update when an insert moved nothing.
- Requests from dead or spectating players are ignored.

## 0.2.0
- Panel and options screens rebuilt on a responsive layout (shrinks on small GUI scales), with a keyboard-friendly dropdown (Up/Down/Enter), tooltips on every control and section labels.
- Live filter validation (unknown items, invalid ids/tags, too many entries), a status line with live progress, and Start/Stop enabled only when they make sense.
- The inventory button is now an icon instead of the letter S.
- Screen titles and texts all go through the translation files (English and Spanish).
- Unit tests for the layout and the filter check.
