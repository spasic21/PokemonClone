# Lower Priority Fixes

Code quality, organization, and minor cleanup. Moved out of `CLAUDE.md`; item numbers are kept as-is so existing references still work.

Code quality, organization, and minor cleanup.

83. Wire up accuracy, critical hits, and nature modifiers (scaffolding already exists)
84. Status moves need implementation
85. Speed ties always favor the trainer — should be randomized
86. `battleEventQueue` recreated with `new LinkedList<>()` each battle — just call `.clear()`
87. All 4 player animations updated every frame regardless of active direction (`Player.java:59-62`)
88. Entity list sorted every frame — only sort when positions change (`EntityManager.render()`); the sort also runs inside `render()`, which breaks "render() must not mutate state" and applies the new order one frame late — move it to `update()`
89. Magic number coordinates throughout `BattleScreen`, `TileMapLoader`, `PlayerHud`
90. Magic numbers `3265`, `3266`, `3267` for collision tile IDs — use named constants
91. `BattleWin` state exits on any key release — should only fire on J (`BattleKeyInput.java:36-40`)
92. `BagKeyInput` allows navigating to pocket index 2 but `getPocketSize()` returns 0 — cap at 1 or implement third pocket
93. Move data duplicated per-Pokemon in `pokemon_base_stats.json` — a separate `move_database.json` would eliminate duplication
94. `shiny`, `gender`, `ability`, and `nature` fields exist on `Pokemon` but are never set or used
95. `ExperienceCalculator` modifier flags (`isTraded`, `hasLuckyEgg`, etc.) are unreachable — no setters; dead code
96. `ExperienceCalculator` growth curve methods are `public` — should be `private`
97. `restrictedTiles` in `PokemonMenuKeyInput` computed once at construction — re-evaluate on screen entry
98. `pokemonOptionId` in `PokemonMenuKeyInput` never resets on re-entry — cursor stays on last selected slot
99. `TypeTable` instantiated as `new TypeTable()` inside `BattleManager` — make it `static final`
100. `PokemonDatabase.initDatabase()` is separate from constructor — two-step init; if never called, all `getPokemon()` return null silently
101. `BattleManager` is a singleton — stale state can linger; consider creating fresh per battle
102. `Handler` is a god object — every class receives the full `Handler` and can reach everything; refactor by passing only what each class needs through its constructor (e.g. `BattleScreen` gets `screenWidth`, `screenHeight`, `BattleManager` instead of `Handler`); shrink `Handler` into a small `GameContext` holding only truly global state (screen dimensions, current world, game state); do this incrementally — each time you touch a class for a bug fix, replace its `Handler` usage with direct dependencies
103. `playMusicIfNeeded()` in `Game.java` is redundant — `SoundManager.playMusic()` already guards against restarting a playing track
104. Pixelated transition `tileOrder` only shuffled once at construction — never re-shuffles on reuse
105. Game state change happens in `render()` at `Game.java:210-216` — should be in `update()`
106. `SpawnManager` spawn points are hardcoded pixel coordinates — should be data-driven
107. World state resets on every map transition (`new World(...)` reconstructed each time)
108. `Game.gameState` is a public static field — should be an instance variable
109. ESC calls `System.exit(0)` immediately with no confirmation (`GameKeyInput.java:47`)
110. Tile selector logic in `TileMapLoader.loadTiles()` has unnecessary branch — simplify to `((tileId-1) % ratioX) + 1` and `((tileId-1) / ratioX) + 1`
111. Unused `path` field stored in `TileMapLoader` after construction
112. Empty `Tile.update()` and `World.getSpawnPoints()` — dead methods, safe to remove
113. `NPC` has no data model (no name, no dialogue, no trainer flag) — currently just a moving sprite with no identity
114. `BattleScreen.playerSprite` is named `playerSprite`, typed as `TrainerBackSprite`, populated from `getTrainerBackSprite()` — three different names for the same concept; rename consistently
115. `framework/DialogueScreen.java` is misplaced — should be in `screen/`
116. `objects/TrainerBackSprite.java` belongs with other sprite classes
117. `ui/` vs `screen/` boundary is blurry — `PlayerHud`, `TrainerHud`, `BattleOptions`, `MoveSelectBox` could move to a `battle/ui/` subpackage
118. `map1.json` and `map1.tmx` in resources appear unused — verify and remove
119. Tileset files and battle backgrounds are loose in `resources/` root — organize into subfolders
120. `EntityState.Running` enum value is never used — no run button, speed, or animation
121. `GameState` enum will need new values: `TitleScreen`, `TitleMenu`, `Settings`; adding them early and leaving `update()`/`render()` cases empty is better than retrofitting later
122. `Entity.setEntityCollision(false)` at line 105 can silently override a `true` set earlier in the same collision resolution pass — if two conditions both try to set the flag the second write wins; should use `OR`-assignment (`entityCollision |= newValue`) or restructure so the flag is set exactly once
123. `SpawnManager.spawnMap` is not declared `final` despite never being reassigned — mark it `final` to make intent clear
124. Window size is hardcoded as `1200×800` in `GameDriver` with no support for fullscreen or resize — all HUD layout depends on `handler.getWidth/Height()` which is correct, but a future fullscreen toggle will require passing a resize event through `handler` to all screens that cache layout coordinates in their constructors
125. `SpriteSheet.grabImage()` uses `getSubimage()` which returns a view sharing the parent's pixel data — efficient but the sub-image is invalidated if the parent is garbage collected; in practice fine since `SpriteSheet` holds the reference, but be aware if sprite sheets are ever unloaded
126. `BattleManager.battleEventQueue` is a public field — any class can add, remove, or clear events without going through `BattleManager`; make it private and expose only `addEvent()` / `pollEvent()` methods so the queue is controlled
133. Screen UI state lives in the `*KeyInput` classes (menu cursor, summary page/move, bag pocket/item/scroll) and screens read it through ~12 pass-through getters on `GameKeyInput`; battle is the exception (`BattleManager` owns its cursors) — move UI state into each screen so input only issues commands
134. Two inconsistent ways to change state — some flows use `handler.setNextTransition()` (fade), others call `setGameState()` directly (battle Run, menu Exit, dialogue); battle Run also resets `battleStarted` manually even though `Game.update()` already does — pick one rule (e.g. transition for screen changes, direct set for overlays) and apply it consistently
135. `Handler` has grown again (`EventFlagManager`, `NpcDatabase`, `DialogueScreen`, `Bag`) despite the "do not expand Handler" guardrail — relocate these as part of #102 when the owning classes are touched
136. Three object-sharing styles coexist: singleton (`BattleManager`), static state (`SoundManager`, `Game.gameState`), and `Handler` references — pick one style for new code (see #101, #108)
137. `ItemDatabase.sortItems()` assigns a random quantity to each item template — per-playthrough data stored in the database; quantities belong in `Bag` / the save file (related to #47)
138. `PokemonGenerator.setMoves()` builds the move list with `.toList()` (unmodifiable) and returns a `subList` of it — learning or replacing a move later will throw `UnsupportedOperationException`; return a mutable `ArrayList`
139. Failures are swallowed instead of surfaced — `World` constructors catch `Exception` and continue with a null `entityManager` (NPE on first render); `PokemonDatabase`/`NpcDatabase`/`ItemDatabase` print and continue; an exception on the database-loading thread leaves the game on the loading screen forever with no on-screen message
140. Input streams are never closed in `TileMapLoader.loadLevel()`, `NpcDatabase.initDatabase()`, and every `Font.createFont(...getResourceAsStream(...))` call — use try-with-resources
141. Debug key: `SPACE` starts a wild battle anywhere (`PlayerKeyInput.keyPressed`) — remove or gate behind a debug flag before release
142. `NPC.getInteractionZone()` fallback ignores which way the player is facing — the player can talk to Nurse Joy / the merchant while facing away; require the player to face the NPC
143. `Window`/`JFrame` is created on the game loop thread instead of the Swing EDT — harmless in practice, but Swing requires EDT creation (`SwingUtilities.invokeAndWait`)
144. `json-simple 1.1.1` is unmaintained (last release 2012) — no known vulnerabilities, but consider Gson or Jackson when building the save system
145. `docs/tile_based_movement_plan.md` still describes a 40px movement grid; the code uses 80px cells (2×2 base tiles) — update the doc
