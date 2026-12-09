# Medium Priority Fixes

Per-frame allocations, audio, and architectural issues. Moved out of `CLAUDE.md`; item numbers are kept as-is so existing references (e.g. "#88") still work, which is why numbering is not contiguous.

Per-frame allocations, audio, and architectural issues.

36. `BattleScreen` constructs a full `SpriteSheet` just to call `grabImage` once for `battleBackground` — cache the sheet or use `ImageIO.read()` + `getSubimage()` directly
37. `font.deriveFont()` called in `renderEventText()`, `renderHud()`, `renderBattleOptions()`, and `renderMoveSelectBox()` every frame — derive and cache both sizes (48f and 60f) in the constructor
38. `new Color(90,140,140)`, `new Color(46,58,67)`, and `new BasicStroke(5)` in `BattleScreen.renderTextBox()` created every frame — cache in constructor
39. `AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f)` in `BattleScreen.render():119` is a no-op — remove
40. `renderPokemon()` calls `getBackSprite()` four times and `getFrontSprite()` three times — store each in a local variable
41. `typeSymbolSpriteSheet.grabImage()` called every `render()` frame in `PlayerHud` — cache type symbol images; only re-grab when active Pokemon changes
42. `PlayerHud` creates its own `new TypeTable()` — `BattleManager` already has one; a third instance is in `TrainerHud`; consolidate to a single `static final TypeTable`
43. `new BasicStroke(8)` allocated every `render()` call in `MoveSelectBox` — cache in constructor
44. `MoveSelectBox.renderInfoBox():149` uses `moveCategorySymbol.getWidth() * 4` for type symbol width — should use `typeSymbol.getWidth() * 4`
45. `getTypeSymbol()` and `getCategorySymbol()` call `spriteSheet.grabImage()` every frame in `MoveSelectBox` — cache and invalidate on cursor movement
46. `MoveSelectBox.renderMoveBox():101` calls `pokemonMoves.get(0)` unconditionally — if a Pokemon has 0 moves this throws `IndexOutOfBoundsException`; add a guard
47. `Bag` stores direct references to `Item` objects from `ItemDatabase` — decrementing a quantity would affect the database; copy into new `Item` instances in the `Bag` constructor
48. `Bag` has `addItem()` and `addPokeball()` but no `removeItem()`, `useItem()`, or quantity-decrement — items can be added but never consumed
49. Transition types are raw `int` literals (1, 2, 3) — replace with a `TransitionType` enum (`Fade`, `RadarSweep`, `Pixelated`)
50. `SpawnManager.getInstance()` is not thread-safe — `spawnManager` field is not `volatile`
51. `PokemonMenuTile` creates a new `SpriteSheet`, font, and `hpSymbol` per tile instance — 6 tiles = 3 PNGs decoded + 1 font loaded 6 times; make all `static final` shared fields
52. `PokemonMenuTile.render()` calls `font.deriveFont(48f)` and creates `new BasicStroke(5)` every frame — cache in constructor
53. `PokemonSummaryScreen.update()` allocates two new `String[]` arrays every tick — only recompute when visible Pokemon changes
54. `PokemonSummaryScreen.render()` creates `new BasicStroke(5)`, calls `font.deriveFont(32f)`, and creates `new AffineTransform()` every frame — cache all in constructor
55. `PokemonSummaryScreen.getTypeSymbol()` and `getCategorySymbol()` call `grabImage()` every frame — cache; only change when selected move changes
56. `BagScreen.render()` calls `font.deriveFont(48f)`, `font.deriveFont(32f)`, and creates `new BasicStroke(6)` every frame — cache in constructor
57. `TrainerHud.renderTypeSymbol()` draws `g.drawRect(...)` twice consecutively (lines 125–126) — duplicate; remove one
58. `TrainerHud.renderTypeSymbol()` calls `grabImage()` every render frame — cache type symbol images; refresh when active Pokemon changes
59. OT hardcoded as `"Gugi"`, trainer ID as `"123456"`, Ability as `"Blaze"` in `PokemonSummaryScreen` — placeholders needing real data from save system
60. Player name hardcoded as `"Gugi"` in `MenuScreen.menuList` — read from player profile once save system exists
61. `BattleOptions.loadDimensions()` overwrites all position fields that the constructor just set — the first six constructor assignments are dead code; remove them
62. `PokemonSummaryKeyInput.moveSelect` state and `moveId` persist across Pokemon — navigating to Pokemon 2 stays in move-select with a potentially out-of-bounds `moveId`
63. `MenuKeyInput` wrap bounds `0` and `6` are hardcoded — derive from `menuList.size() - 1`
64. `TypeTable.table` is an instance field — every `new TypeTable()` allocates its own 18×18 double array; make it `static final`
65. `getTypeSymbol()` is duplicated identically in `PokemonSummaryScreen` and `MoveSelectBox`, and similarly in `PlayerHud`/`TrainerHud` — extract to a `TypeSpriteHelper` utility class
66. `TrainerSummonPokemonEvent.loadAnimations()` creates `new SpriteSheet("/pokeballs.png")` per instance — should be `static final`
67. `TrainerSummonPokemonEvent.render()` always draws `"Go! [name]!"` text regardless of `summonState` — gate to `summonState == PokemonSummon`
68. `count == 22` in `TrainerSummonPokemonEvent` is a magic number — derive from animation frame count
69. `SoundManager.playMusic()` loads music from disk on every call — pre-load into a cache like sound effects
70. `SoundManager.stopMusic()` calls `backgroundMusic.close()` forcing a reload every track change — use `stop()` + `setFramePosition(0)` on a cached clip instead
71. Dead fields in `SoundManager`: `sourceDataLine` and `isPlaying` are never read or set — safe to remove
72. `PokemonFrontSprite` and `PokemonBackSprite` each call `new SpriteSheet(...)` per instance — 6-Pokemon party = 12 full PNG decodes; make the four sheets `static final` shared class-level fields
73. `TrainerBackSprite` creates `new SpriteSheet(...)` per instance — should be a `static final` field
74. `NPC.java` loads a new `SpriteSheet` per NPC instance — make it `static final`
75. HP drain animation decrements by a fixed 3 HP per frame — scale the step by `max(3, totalDamage / 20)` to keep animation snappy for large hits
76. `System.currentTimeMillis()` called twice per `Animation.update()` — call once and store
77. `Integer.parseInt(String.valueOf(...))` used to parse JSON numbers — cast directly from `Long` instead
78. `gainExperience()` creates a new `ExperienceCalculator` instance every call — make it a field on `BattleManager`
79. Dead code in `BattleManager.init()`: null check + `.clear()` immediately before `new LinkedList<>()` — the clear never takes effect
80. Double sound on Run: `RunningAwaySound` then `ButtonSound` both play on the same keypress (`BattleKeyInput.java:78-83`)
81. `Tile.getBounds()` creates `new Rectangle(...)` on every call — not called anywhere; remove if unused
82. `BattleEvent.setIsFinished(boolean)` is a public setter while subclasses set `isFinished` directly as a protected field — the setter is redundant; remove or make package-private
127. Game loop busy-spins at 100% of a CPU core (`Game.run()`) — nothing sleeps between ticks; also `render()` sits inside the `while (delta >= 1)` catch-up loop so a slow frame renders multiple times; move `render()` outside the catch-up loop and park until the next tick (e.g. `LockSupport.parkNanos`)
128. `TileMapLoader` decodes `pokemon_crystal_tileset.png` and `CollisionLayer.png` with `new SpriteSheet(...)` on every map load — every door transition re-decodes both PNGs on the game thread (visible hitch); make the sheets `static final`
129. One `getSubimage()` view per map tile (~16k `Tile` objects for `first_town`) and every visible tile is scaled ×5 in `drawImage()` each frame (~1,800 scaled draws/frame) — cache one pre-scaled, display-compatible image per tile id and share it across tiles
130. `PokemonFont.ttf` is loaded with `Font.createFont()` ~11 times (`DialogueScreen`, `MenuScreen`, `BattleScreen`, `BagScreen`, `PokemonSummaryScreen`, each `PokemonMenuTile`) — load once and share the base font
131. `DialogueScreen.render()` re-wraps the current page every frame (`split`, `StringBuilder`, new `List`) — wrap once when the page changes and cache the lines
132. `TransitionScreen.fadeOutRender()` allocates `new Color(0, 0, 0, alpha)` every frame — cache the 52 alpha steps or use `AlphaComposite` with a cached black
