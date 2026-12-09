# High Priority Fixes

**Part of claude.md instructions for Sonnet/Opus**

**Focus on core Pokemon game basics first. Proc gen (see `planned_features.md`) comes later.**

## Core Game Basics

Work through these in order. Each step unblocks the next. They are also the prerequisites for proc gen when that work starts.

### Foundations
*Trainers, healing, and progression can't work without these.*

1. **EventFlags class** — `Set<String>` boolean flags + `Map<String, Integer>` integer variables; centralize all flag ID strings as constants; needed by trainer defeat tracking and every story trigger; build this first — it's cheap and painful to retrofit
   - `src/framework/EventFlags.java` (new file)
   - Example constants: `ROUTE_30_BUG_CATCHER_1`, `SUDOWOODO_BLOCKED`, `GYM_1_BADGE`

2. **NPC data model + TrainerDatabase** — `NPC` currently has no identity (no name, no trainerId, no dialogue, no defeated flag); add a `trainerId` field and a `TrainerDatabase` that loads `trainer_database.json`; proc gen picks trainer IDs from zone pools — those IDs need somewhere to resolve to
   - `resources/trainer_database.json` (new file) — trainer id, name, class, dialogue before/after, party (species + level)
   - `src/framework/TrainerDatabase.java` (new file)
   - Update `src/objects/NPC.java` with `trainerId`, `name`, `defeatFlag` fields

3. **MapEntitySpawn pipeline** — replace hardcoded NPC pixel coords with a data-driven spawn system; Tiled's Object Layer exports NPC markers with custom properties (`trainerId`, `facing`) in the map JSON; `TileMapLoader` reads the object layer and returns `List<MapEntitySpawn>`; `World` creates NPCs from that list using tile coords converted to pixels; proc gen outputs the same `MapEntitySpawn` format so the downstream pipeline is identical for both static and generated maps
   - `src/framework/MapEntitySpawn.java` (new record: `tileX`, `tileY`, `facing`, `trainerId`, `roaming`)
   - Update `TileMapLoader` to read the object layer
   - Update `World` to create NPCs from the spawn list

4. **Static town with Pokemon Center** — routes need to connect to something; Nurse Joy NPC restores all HP and PP across the party; without healing, multi-route exploration and proc gen routes with trainers are untestable
   - Add a town map (Tiled) with a Pokemon Center building
   - Nurse Joy: special NPC type, no trainerId, triggers heal dialogue + full party restore on J-press
   - Healing: iterate `handler.getPokemonParty()` and call `Pokemon.fullHeal()` (already exists — restores HP, PP, clears fainted)
   - **Also replace the battle-loss stopgap**: losing currently heals in place (`BattleLoss` branch in `BattleKeyInput.keyReleased()`); change it to whiteout → warp to last-visited Pokemon Center (needs a "last Pokemon Center" location saved on each visit)

### Core Loop
*Without these the game can't be meaningfully played through.*

5. **Save system** — without saves, proc gen maps either need a fixed seed or regenerate every launch; trainer defeat flags become meaningless across sessions; spec already in `CLAUDE.md`
   - `src/framework/SaveManager.java` (singleton)
   - Save file: `%APPDATA%/PokemonClone/save.json`
   - Load order: player position → party → bag → event flags

6. **Pokemon catching (Pokeball mechanic)** — proc gen routes with grass tiles but no way to catch feels broken; needed before encounter rate and wild Pokemon pool tuning makes sense
   - Pokeball item action in `BagScreen` / `BagKeyInput` during battle
   - Catch rate formula (Gen 3+): `catchValue = (3 * maxHP - 2 * currentHP) * catchRate / (3 * maxHP)`
   - On catch: add to party or PC box, save to file

### Next Basics
- Starter selection screen
- Gym + badge progression
- Shops / item usage in battle
- Pokedex

### Later
- Procedural map generation, undecided whether to do it at all (see `planned_features.md` → Procedural World Generation)

---

## Group 1 High Priority Fixes— Deferred (blocked on other systems)

1. `Game.getPlayerParty()` hardcodes Charmander and Totodile (`Game.java:257-267`) — `PokemonGenerator.createMyPokemon("Charmander")` and `createMyPokemon("Totodile")` are called directly; **fix**: replace with a starter selection screen (see `docs/FEATURES.md` Starter Selection), or as a short-term fix, load party from save file via `SaveManager`; either way, remove the hardcoded species names; **blocked on**: save system or starter selection screen

2. Battle menu options 2 (Pokemon) and 3 (Bag) have no J-key confirm handler yet — `BattleKeyInput.battleControls()` (`BattleKeyInput.java:74-81`) only handles `battleOptionId == 1` (Fight) and `battleOptionId == 4` (Run); **not a bug** — these are unimplemented features; **when ready**: add `else if (battleOptionId == 2) { /* switch to PokemonMenu with return-to-battle context */ }` and `else if (battleOptionId == 3) { /* switch to Bag with return-to-battle context */ }`; PokemonMenu and Bag screens will need a way to return to `Battle` state instead of `Game` state; **blocked on**: Pokemon switching and bag-in-battle features


---

## Group 2 High Priority Fixes — Battle bugs (code review 2026-12-08)

Fix these when next working on the battle system. Each is a small, targeted change.

1. ~~**Battle loss is treated as a win**~~ — **FIXED with a stopgap (2026-12-08)**: outcome now tracked in `BattleManager.playerLost` (separate from `BattleScreenState`); on loss the party is fully healed in place (`Pokemon.fullHeal()`) and the player returns to the overworld where they stood. **⚠ TEMPORARY — replace once the Pokemon Center exists (Core Game Basics #4)**: whiteout should warp to the last-visited Pokemon Center; the stopgap is the `BattleLoss` branch in `BattleKeyInput.keyReleased()`. Original issue: `handleFaint()` sets `BattleScreenState.BattleLoss` during `setupBattleTurns()`, but `BattleKeyInput.moveSelectControls()` (`BattleKeyInput.java:124`) overwrites it with `Battle` right after; when the queue drains, `isBattleOver()` is true so the state becomes `BattleWin` and the player returns to the overworld with a fainted (0 HP) lead that starts the next battle
   - **Fix**: only set `Battle` if `setupBattleTurns()` didn't already end the battle; add a real `BattleLoss` flow (whiteout / heal / return to Pokemon Center)
   - **Test**: level-5 Pokemon vs level-16 wild Pokemon, let it faint — must not reach `BattleWin`

2. ~~**Stats never increase on level-up**~~ — **FIXED (2026-12-08)**: `PokemonGenerator.generatePokemon()` now copies base stats onto the instance. Original issue: `PokemonGenerator.generatePokemon()` reads `databasePokemon.getBaseStats()` but never copies them onto the instance, so `Pokemon.recalculateStats()` exits early (`baseStats == null`)
   - **Fix**: `pokemon.setBaseStats(List.copyOf(databasePokemon.getBaseStats()))` (`PokemonBaseStat` is a record, so a list copy is enough)
   - **Formula impact**: none — enables the existing Gen 3+ stat formula on level-up
   - **Test**: gain a level, confirm max HP / Attack / etc. increase and current HP rises by the max HP delta

3. ~~**0-PP moves can still be used**~~ — **FIXED (2026-12-08)**: 0-PP moves are blocked with "There's no PP left for this move!"; Fight with no PP left goes straight to Struggle. Struggle is Gen 4+ for both sides (typeless, 50 power, physical, no PP, recoil = 1/4 user's max HP; double faint → Struggle user wins, Gen 5+). Side fixes: `HPAnimationEvent` resolves target HP when it starts (multiple hits per turn chain correctly); faint checks use projected HP; trainer AI only Struggles when no move has PP. Follow-up: the no-PP message returns to the battle options menu instead of the move menu. Original issue: `BattleManager.setupBattleTurns()` / `battleTurn()` never check the player's move PP; `currentPowerPoints` goes negative (trainer AI already checks PP)
   - **Fix**: block selection of 0-PP moves in `BattleKeyInput.moveSelectControls()`; fall back to Struggle when all moves are at 0 PP
   - **Test**: drain a move's PP, confirm it can't be selected and PP never goes below 0

4. ~~**Fainted sprite stays displaced in later battles**~~ — **FIXED (2026-12-08)**: `PokemonBackSprite.resetBattlePosition()` called from `BattleManager.init()`. Original issue: `PokemonFaintEvent` moves the back sprite's `endY` down; `BattleManager.init()` resets `alpha` but not `endY`/position, so a Pokemon that fainted once renders off-position in every later battle
   - **Fix**: reset the player back sprite's position fields in `BattleManager.init()` (same way the trainer front sprite is reset)

5. **Fainted lead keeps battling if another party member is healthy** — `BattleManager.resolveFaint()` only ends the battle when the whole party has fainted, but nothing ever sends out the next Pokemon; with the default 2-Pokemon party, a fainted lead returns to `BattleOptionSelect` at 0 HP and can keep attacking. This also means the battle-loss path is unreachable with the current hardcoded party
   - **Decision (2026-12-08)**: no auto-send. When the lead faints, the player chooses which party Pokemon to send out (mainline behaviour). **Blocked on** the in-battle party selection screen (shared with Group 1 #2, battle menu option 2 / Pokemon switching); also make sure the next battle doesn't lead with a fainted Pokemon
   - **Test**: 2-Pokemon party, let the lead faint — must not be able to select Fight with the fainted Pokemon
