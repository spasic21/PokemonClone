# Foundation Work

**Do before Medium bugs or any new features.** Moved out of `CLAUDE.md`. These are prerequisites for most of the codebase to work correctly.

These are prerequisites for most of the codebase to work correctly.

## Pokemon Database & Instance Fix
- **Problem**: `PokemonDatabase` stores mutable `Pokemon` objects as templates; `PokemonGenerator` shallow-copies them, sharing `PokemonMove` and sprite references between the database and live instances
- **Fix 1 — deep copy moves**: in `PokemonGenerator.setMoves()`, construct a `new PokemonMove(...)` for each move; each instance owns its own PP state
- **Fix 2 — new sprites per instance**: in `PokemonGenerator.generatePokemon()`, construct `new PokemonFrontSprite(...)` and `new PokemonBackSprite(...)` instead of assigning database references; underlying `BufferedImage` pixel data is still shared through `SpriteSheet` — no memory waste
- **Long-term**: consider splitting `Pokemon` into `PokemonData` (immutable template) and `Pokemon` (mutable instance)

## Save System
- **Format**: JSON file at `%APPDATA%/PokemonClone/save.json`
- **Save file structure**:
  ```json
  {
    "player": { "x": 1200, "y": 840, "location": "World", "money": 0 },
    "party": [
      {
        "species": "Chikorita", "level": 14, "currentHp": 38, "currentExp": 420,
        "ivs": { "hp": 24, "attack": 18, "defense": 31, "specialAttack": 20, "specialDefense": 28, "speed": 15 },
        "moves": [ { "name": "Tackle", "currentPP": 31 }, { "name": "Growl", "currentPP": 38 } ]
      }
    ],
    "bag": {
      "items": [ { "name": "Potion", "quantity": 3 } ],
      "pokeballs": [ { "name": "Poke Ball", "quantity": 5 } ]
    },
    "pc": {
      "boxes": [ { "name": "Box 1", "slots": [ { "species": "Pidgey" }, null, null ] } ]
    },
    "flags": {
      "trainersDefeated": ["ROUTE_30_BUG_CATCHER_1"],
      "legendariesCaught": [],
      "eventsCompleted": [],
      "variables": { "teamRocketStage": 0 }
    }
  }
  ```
- **Load flow**: read species name → `pokemonDatabase.getPokemon(species)` for base data + sprite → create new instance → override with saved level, HP, IVs, moves/PP; database is never modified
- **Build order**: (1) party + player position, (2) bag, (3) event flag system, (4) trainer defeat flags, (5) PC box
- **Security / robustness** (save files are user-editable — treat `save.json` as untrusted input):
  - Validate on load: species exists in `PokemonDatabase`, level 1–100, `0 ≤ currentHp ≤ maxHp`, IVs 0–31, ≤ 4 moves with known names and `0 ≤ currentPP ≤ maxPP`, ≤ 6 party slots, non-negative item quantities, known location names; reject or clamp invalid values instead of crashing
  - Write atomically: write to `save.json.tmp`, then rename over `save.json`, so a crash mid-save can't corrupt the existing save
  - Never use Java serialization (`ObjectInputStream`) for save data
- **`SaveManager`**: singleton; serializes/deserializes full save; called on menu→save and on load from title menu

## Event Flag System
- **Purpose**: tracks everything that happened in the world — trainer defeats, legendary encounters, story progression, one-time events
- **Two types**: boolean flags (`Set<String>`) and integer variables (`Map<String, Integer>`)
- **`EventFlags` class**: centralize all flag ID strings as constants:
  ```java
  public class EventFlags {
      public static final String TEAM_ROCKET_GOLDENROD = "TEAM_ROCKET_GOLDENROD";
      public static final String SUDOWOODO_BLOCKED     = "SUDOWOODO_BLOCKED";
      public static final String LUGIA_CAUGHT          = "LUGIA_CAUGHT";
  }
  ```
- **Build this early** — cheap to set up and painful to retrofit; every NPC interaction, trainer battle, and story trigger depends on it
