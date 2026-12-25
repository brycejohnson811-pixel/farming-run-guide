# Farming Run Guide for RuneLite

Version 1.4.1 — a read-only farming-run planner for Old School RuneScape.

## Quick start on Windows

1. Install [Eclipse Temurin JDK 11](https://adoptium.net/temurin/releases/?version=11), or a compatible JDK (the project targets Java 11).
2. Extract the ZIP. Open PowerShell in the `farming-run-guide` folder containing `gradlew.bat`.
3. Run:

   ```powershell
   .\gradlew.bat run
   ```

   The initial run downloads Gradle and RuneLite dependencies.
4. In the separate RuneLite development client, log in. Enable **Farming Run Guide** in the plugins list if necessary, then click its green sprout sidebar icon.
5. Open your personal bank and the Farming Guild seed vault once during this login so the plugin can detect stored supplies, teleport items and both seed inventories. Each snapshot updates while its respective interface is open.
6. Pick **Herbs + allotments**, **Herbs only**, or **Allotments only**. Leave **Herb crop** on **Auto (highest level)** for the best eligible seeds you actually own, or explicitly select one herb. Choose your allotment crop, compost method and starting location.
7. Open **Teleports**. Keep automatic detection on for items you own, manually confirm built house features and other known unlocks, and turn off unavailable or exhausted options.
8. Return to **Run plan**. While your bank is open, click the Farming skill icon near its top-right corner to filter and highlight the outstanding supplies. Manually withdraw the displayed amounts and click the icon again to return to the normal bank. Carried rune pouch contents are counted automatically; inspect any locked or unrouted patches. Hit **Start run** to lock the route, then check off stops as you manually farm them. **End / replan** unlocks the controls and builds a new route.

For macOS/Linux use `./gradlew run`. If using a Jagex Account, follow the official [RuneLite development-client login instructions](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts). Do not put authentication credentials in the project.

This is an unpublished local development plugin. It cannot simply be dropped into a normal RuneLite installation. A public release requires the RuneLite Plugin Hub submission and review process.

## Publishing to the RuneLite Plugin Hub

Version 1.4.1 replaces the previous direct Bank Tags configuration cleanup with its public BankTagsService close operation. The plugin only checks the remembered tag read-only, and never closes an unrelated active or remembered tag. The build defaults to the official template's `latest.release` dependency; the verified 1.13.10 build can be reproduced with `-PruneliteVersion=1.13.10`.

1. Edit the `author=` entry in `runelite-plugin.properties` to your chosen public author name, and adjust the LICENSE copyright attribution if appropriate. This project includes a BSD 2-Clause license.
2. Run `./gradlew clean build` (Windows: `.\gradlew.bat clean build`) using the currently published RuneLite release. Run `./gradlew run` and manually exercise the bank and seed vault, account switching, logout, crop choices, and the route guide. Check with another bank tag active and with Bank Tags' remember-tab feature enabled.
3. Create a public, empty GitHub repository, then commit/push the files from this project directory (not the ZIP, and not generated build/cache output).
4. Fork https://github.com/runelite/plugin-hub and create a branch. Add one extensionless file called `plugins/farming-run-guide` containing exactly two entries: `repository=https://github.com/YOUR_USER/farming-run-guide.git` and `commit=FULL_40_CHARACTER_HASH` (one entry per line).
5. Submit a pull request from the fork branch to `runelite/plugin-hub` master. Describe the route planning, crop selection, and client-side filters honestly; explicitly note that all withdrawals and farming interactions remain manual. Check the build and reviewer feedback, and update the referenced commit in the same pull request if needed.

Official instructions: https://github.com/runelite/plugin-hub#submitting-a-plugin

The automated checks and code review cannot substitute for live testing. Approval is not guaranteed; the new seed-vault filter changes native widget visibility and must be reviewed. Do not describe the plugin as officially approved until it is actually accepted.

## Farming seed-vault view (new in 1.4.0)

- Open the Farming Guild seed vault with a run planned. Click the Farming skill icon near the upper-right of the vault. Click again to return to normal.
- The view uses native vault item widgets: needed seed sprites have green outlines and quantity badges; unrelated item sprites are hidden, along with associated labels when the association can be identified safely.
- Vault badges show the amount you still need and can obtain from that vault stack. Even if the bank could supply the same seed, you may withdraw it from the vault instead; once carried, the packing list and bank filter recalculate. Already packed seeds are excluded.
- This is a display filter, **not** a permanent sort or rearrangement. Original slot positions, category headings, favourites, scroll positions and native withdrawal actions are retained. Empty gaps can remain. The plugin does not turn the vault into a Bank Tags layout.
- If native search or category selection narrows the visible native list, the farming view only filters items in that list. Exit the farming view or clear the native search as needed. If no outstanding seeds are present, the icon offers “No needed seeds here - show entire vault.”
- The filter restores its own hidden widgets before the vault's native build script and reapplies to the new widgets afterward. It resets on vault close/logout and restores on plugin disable. Unknown/non-item UI controls are left untouched.
- No withdrawals, clicks, favourite changes, item movements, or search inputs are automated. The feature is compiled and covered by stock and widget-lifecycle tests, but live UI positioning, native widget visibility and interaction must still be tested in the real client.

## Automatic herb selection (since 1.3.0)

- **Auto (highest level)** is the default. It uses your base Farming level and the observed seed quantities from inventory, bank, and Farming Guild seed vault.
- It ranks eligible herbs by required Farming level (XP-oriented, not a profit calculation). It uses your highest-level eligible seeds first and mixes lower-level eligible seeds if needed. For example, with 3 torstol seeds, 4 dwarf weed seeds and 5 lantadyme seeds, a ten-patch run would allocate 3, 4 and 3 respectively.
- Each route stop displays the herb to plant at that patch. The route optimizer maximizes the number of plantable patches given known seed stock, then minimizes its modeled travel time. If stock is insufficient, it does not plan to plant more herbs than you own; manual allotments remain independent. A zero-patch stop may be retained as a useful walking connection.
- The checklist shows **Bank**, **Seed vault**, and **Unaccounted** quantities for seeds, after subtracting what is actually carried. Bank stock is preferred before vault stock. The existing farming bank filter highlights only the bank portion when vault stock is known. Withdraw vault seeds manually before starting the run; the guide does not automatically route you to gather them. The separate Farming icon in the seed vault can highlight and filter required seeds stored there.
- Incomplete scans are explicitly shown. Open the bank and vault to refresh them. Both snapshots are session-only and cleared on logout/account change. The plugin does not guess unseen stock or fetch account data externally. It counts carried unnoted seeds; it does not scan seed boxes or other nested storage.
- To force one herb, pick it in the same dropdown. Manual mode can plan for seed quantities you have not acquired yet. Your Auto/manual preference is saved per character; the allotment crop remains manually selected. Start Run locks the route and the chosen seed mix.

## Farming bank view (since 1.2.0)

- Open your personal bank, choose a farming run in the sidebar, then click the Farming icon near the top-right of the bank. The icon uses the game's existing Farming skill sprite.
- RuneLite's built-in Bank Tags plugin is a dependency. A transient registered filter shows only currently outstanding items; no permanent item tags or custom layouts are created.
- Matching items receive a green sprite outline. The small number is the **total still needed** across the route (for crop seeds when the vault has been scanned, it is the bank withdrawal portion); “ch” means charges, not jewelry pieces. For example, a necklace with four charges can satisfy a three-charge deficit. Daily-use items and refillable tools are highlighted until one is carried; verify their available charges or fill level yourself.
- As you withdraw items, the filter updates on the next game tick. Items already in your inventory/equipment, including usable runes in either type of carried rune pouch, are excluded. If a useful pouch is banked, the filter shows the appropriate pouch and any remaining loose rune deficit, not redundant stacks covered by that pouch.
- Click the icon again to restore the normal bank. Search or select another bank tag to leave the farming view. An empty filtered bank can mean everything is packed **or** the needed items are not in the bank; check the sidebar.
- Withdraw unnoted items, and manually equip wearable items and confirm charges. This plugin does not click, withdraw, equip, use items, or operate the game for you. It does not reserve inventory slots or bank space. A locked run retains its original packing requirements; the bank uses current carried items rather than the frozen sidebar stock.

## What the guide covers

The data model includes 10 herb and 17 allotment patches grouped at 11 locations:

| Location | Herb | Allotments | Additional patch access |
|---|---:|---:|---|
| South Falador | 1 | 2 | None |
| Catherby | 1 | 2 | None |
| North Ardougne | 1 | 2 | None |
| Port Phasmatys | 1 | 2 | Priest in Peril |
| Hosidius | 1 | 2 | None |
| Ortus Farm | 1 | 2 | Children of the Sun; first visit or Twilight's Promise |
| Troll Stronghold | 1 | 0 | My Arm's Big Adventure |
| Weiss | 1 | 0 | Making Friends with My Arm and confirmed Fire of Nourishment |
| Harmony Island | 1 | 1 | The Great Brain Robbery; elite Morytania diary for herb only |
| Prifddinas | 0 | 2 | Song of the Elves |
| Farming Guild | 1 | 2 | Farming 45 for allotments, 65 for herb |

Herb seed choices range from Guam at level 9 through Torstol at level 85, including Huasca. Gout tubers are not included because they are an atypical non-herb-seed crop. Allotment crops range from potato at level 1 through snape grass at level 61.

The planner uses **base** Farming/Magic/Agility levels rather than assuming temporary boosts. Guild tier eligibility and Harmony herb/allotment eligibility are independent. It intentionally does not assume grown patches, disease protection, flower planting, or gardener payments. Use RuneLite's Farming Tracker for live/known growth information.

## Travel settings

- **Auto:** item-based routes are enabled only when the supporting item is detected in your current inventory/equipment or last bank scan. Normal spells are enabled when your current spellbook, base Magic level and required quest permit them; the required runes are listed even if you need to obtain them.
- **Confirmed:** use this if you can access the option even though it could not be detected. For **Teleport tablets** this means you can supply any supported tablet that is otherwise quest-eligible. For **Stony / icy basalt**, it means you can supply both kinds when eligible. For the skills necklace it means plan to bring sufficient charges.
- **Off:** exclude the method completely, for example if your diary reward or jewelry has no charges available.
- Manual-only methods include POH portals, spirit trees, a house fairy ring, and the minigame teleports. Confirm a specific built house destination; the route will add the relevant house tablets. Fairy-ring use also requires confirmation of permission if Fairytale II is not yet completed. The guide adds a dramen/lunar staff unless the Elite Lumbridge diary is completed.
- Confirm the Weiss Fire of Nourishment separately. It is not reliably inferred from completion of Making Friends with My Arm alone.
- The skills necklace's visible charge count is constraining for detected items. Diary cloak, talisman, whistle, memoirs, bottomless bucket, and similar unobservable charge states are **verify** items. Check actual remaining charges and daily use/cooldown before departing.
- The planner covers common alternatives for each patch area (standard/lunar/ancient/Arceuus spells, tablets, jewelry, quest items, configured house transports and supported minigame teleports). It does not claim to cover every teleport/item or every possible walking, sailing, minecart, charter, or house configuration.

## Optimization model

Among the routes represented in the local catalog, the exact subset search maximizes the number of eligible requested patches reached, then minimizes **estimated travel seconds**. It considers direct teleport legs from any ordinary safe location and the modeled walking/boat connections between Catherby/Ardougne and Port Phasmatys/Harmony. It balances detected skills-necklace charges (or confirmed supply), uses at most one minigame teleport, and favors a Farming Guild finish on ties for convenient banking. Choosing an already-reached patch as the starting point saves its teleport, but the starting patch must really be where you are.

Teleport legs include estimated movement to a farm, not measured in-game route timing, obstacles or latency; travel times are authored approximations, not official RuneLite/OSRS pathfinder data. Independent point-to-point teleports often have the same total travel time in any order. No movement prediction or game input is automated.

A route may omit an unlocked patch when no supported enabled transport can reach it. These omissions appear separately from level/quest locks, rather than being silently skipped. Other item or rune shortages are shown in the packing list; confirmed methods and spells assume you can obtain the missing supplies. A bank scan is not a guarantee of current stock or exact pouch/diary charges.

## Packing list

- One herb seed per herb patch; three allotment seeds per allotment patch.
- One compost dose per planted patch; choose ultracompost, supercompost, compost, a bottomless compost bucket, or no compost.
- Spade, rake and seed dibber are included conservatively unless you have stocked the leprechaun tools. Optional watering can for allotments.
- Check **Compost stocked at leprechaun** if you have stocked your chosen compost there. The guide lists the number of doses needed to verify rather than treating them as carry inventory.
- Teleport charges, consumable tablets/basalt, runes and reusable travel items are totaled across the route. The spell list assumes normal rune costs (not combination-rune substitution, elemental staff discounts, or infinite rune items). Standard and divine rune pouch contents are included in packed totals when the matching pouch is actually carried. Trouver-locked variants are supported; combinations are read as their actual rune type, not substituted for base runes.
- Full-run supplies are not necessarily all intended to fit into 28 inventory spaces at once. Use a charged bottomless compost bucket or stock shared leprechaun compost, note harvests and replenish supplies. Bring food/stamina as appropriate for the route.

Settings persist per RuneScape profile through RuneLite's ConfigManager. The current plan's checklist is session-only. During a locked run, inventory spending cannot reshuffle the route; the pack list is an original reference until you end/replan.

## Build and verify

Pinned to official RuneLite **1.13.10**, Java 11 target, Gradle 8.10.

```powershell
.\gradlew.bat clean build
```

To override the dependency following a RuneLite update:

```powershell
.\gradlew.bat -PruneliteVersion=latest.release clean build
.\gradlew.bat -PruneliteVersion=latest.release run
```

Tests cover complete patch coverage and packing, Farming Guild tiers, quest/diary/manual gates, crop levels, spell/teleport detection, charge limits, minigame cooldowns, starting location and walking links, aggregated supplies, empty/offline plans, and a headless Swing sidebar smoke test.

## Manual live-client smoke test

1. On a low-level account, confirm displayed base Farming level and the herb/allotment crop choices.
2. Verify the guild allotments unlock at 45 and the herb patch at 65, and the Harmony patches show separate requirements.
3. Open your bank with charged jewelry and a relevant teleport tablet. Check whether Auto reveals the supported methods and the packing list distinguishes packed versus banked items.
4. Confirm a real house portal and disable an unavailable teleport. Check the route and supply totals update.
5. Select Herb only, Allotment only, and Both. Verify seed quantities are correct. Put required runes into a standard or divine rune pouch and verify that the packing list identifies them. Remove the pouch to the bank and ensure those contents are no longer marked Packed. Test the divine fourth slot and loose + pouch rune counts.
6. Click the Farming bank icon and verify unrelated items disappear, actual needed sprites have green outlines and the quantity badges reflect remaining amounts. Withdraw a partial quantity, then the rest; check updates on the next game tick. Repeat with charged jewelry, both banked pouch types and a missing bank item. Click the button off, change bank tabs/search, close and reopen the bank, resize the bank, and disable/re-enable the plugin. Check that normal bank usage still works and that the transient tag does not persist.
7. Open the Farming Guild seed vault, then the bank, with several herb seed types. Check Auto chooses the highest level the character can grow, mixes types if there are insufficient top-tier seeds, and shows correct bank/vault withdrawal quantities. Test an empty vault, unavailable Farming levels, vault-only stock, partial bank stock, and manual herb selection. With the bank filter active, only the bank portion should appear. Close/reopen storage and switch accounts to validate the session cache.
8. Open the seed vault and click its Farming icon. Verify needed seed sprites remain visible and green, unrelated sprites are hidden, and the required counts update after partial/full manual withdrawals. Check native search, categories, favourites, placeholders, viewport resize, and close/reopen. Toggle off and disable/re-enable the plugin to confirm all native items return without changing their original slots.
9. Start a run, manually use a teleport, and check off a stop. Ensure the route stays locked. End and replan.
10. Verify a second account does not inherit the first account's manually confirmed unlocks.
11. Compare the approximate travel times and directions with the actual routes you take. Report any mismatch before relying on it.

No gameplay, live login, input injection, or network data collection is performed by this plugin. The live-client integration still requires your manual test.

## Data references

Factual patch, crop, teleport and unlock requirements were checked against the OSRS Wiki:
- https://oldschool.runescape.wiki/w/Herb_patch
- https://oldschool.runescape.wiki/w/Allotment_patch
- https://oldschool.runescape.wiki/w/Teleportation
- https://oldschool.runescape.wiki/w/Fire_of_Nourishment
- https://oldschool.runescape.wiki/w/Farming_Guild
- https://oldschool.runescape.wiki/w/Fairy_ring
- https://oldschool.runescape.wiki/w/Minigame_Teleport
- https://oldschool.runescape.wiki/w/Stony_basalt
- https://oldschool.runescape.wiki/w/Varlamore
- https://github.com/runelite/runelite/wiki/Rune-Pouch (RuneLite API integration model)

Seed vault integration follows the official RuneLite BankPlugin use of InventoryID.SEED_VAULT; RuneLite’s Item Identification plugin also supports item overlays in the vault: https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/bank/BankPlugin.java

https://github.com/runelite/runelite/wiki/Item-Identification

Client integration uses RuneLite's public API and the official example-plugin Gradle wrapper. No copyrighted game sprites, map images, or external game data files are bundled.

### Verification result

The final source compiled against the real RuneLite 1.13.10 client/API using Java 11 target bytecode. Gradle 8.10 clean build using the pinned test dependency 1.13.10 passed all 48 JUnit tests: the prior 46 tests and two new tests for selecting only the plugin’s own remembered bank tag for cleanup. The default latest-release dependency must also be built and live-tested before submitting. These tests verify outstanding quantities, alternate storage sources, withdrawal updates, unknown/unscanned stock, preservation of native-hidden widgets, and restoring/replacing filtered widgets. The native bank/vault buttons, live seed-vault filtering and actual game travel have not been exercised in a logged-in RuneLite session. The vault display is a visibility filter and preserves the original slot layout.
