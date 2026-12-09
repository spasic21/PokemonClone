package battle;

import battle.event.*;
import framework.TypeTable;
import framework.enums.MoveCategory;
import framework.enums.Type;
import framework.pokemon.ExperienceCalculator;
import framework.pokemon.PokemonDatabase;
import framework.pokemon.PokemonGenerator;
import objects.Sprite;
import objects.TrainerBackSprite;
import objects.pokemon.Pokemon;
import objects.pokemon.PokemonMove;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Random;

public class BattleManager {

    private static final Random RANDOM = new Random();

    private static BattleManager battleManager;

    private List<Pokemon> playerParty;

    private List<Pokemon> trainerParty;

    private Pokemon playerPokemon;

    private Pokemon trainerPokemon;

    private Sprite playerSprite;

    public Queue<BattleEvent> battleEventQueue;

    private BattleEvent currentEvent = null;

    private boolean battleOver;

    // Battle outcome, kept separate from battleScreenState so input handling can't overwrite it mid-turn.
    private boolean playerLost;

    private BattleScreenState battleScreenState;

    private int battleOptionId;

    private int moveSelectId;

    private int trainerPartyIndex = 0;

    private boolean isWildBattle;

    private boolean lowHealthSoundPlayed = false;

    private final TypeTable typeTable = new TypeTable();

    // Gen 4+ Struggle: typeless, 50 power, physical, never misses, uses no PP, recoil = 1/4 of user's max HP.
    // Identified by reference; never mutated (battleTurn skips the PP decrement for it).
    private final PokemonMove struggle = new PokemonMove("Struggle", Type.Normal, 50, 100, 1, 1, MoveCategory.Physical);

    // HP each active Pokemon will have once this turn's queued HP animations play out.
    // Used for faint checks while setting up a turn, since real HP only changes during the animations.
    private int playerProjectedHealth;
    private int trainerProjectedHealth;

    public enum BattleScreenState {
        Introduction,
        Dialogue,
        BattleOptionSelect,
        MoveSelect,
        Battle,
        PlayerFainted,
        TrainerFainted,
        BattleWin,
        BattleLoss
    }

    private BattleManager() {
    }

    public static BattleManager getInstance() {
        if (battleManager == null) {
            battleManager = new BattleManager();
        }

        return battleManager;
    }

    public void init(PokemonDatabase pokemonDatabase, List<Pokemon> playerParty) {
        PokemonGenerator pokemonGenerator = new PokemonGenerator(pokemonDatabase);
        this.playerParty = playerParty;
        this.trainerParty = Collections.singletonList(pokemonGenerator.generatePokemon(null));

        this.playerPokemon = playerParty.get(0);
        this.trainerPokemon = this.trainerParty.get(0);

        this.battleOptionId = 1;
        this.moveSelectId = 1;

        this.playerSprite = new TrainerBackSprite(1, 1, 58, 58);

        this.playerPokemon.getBackSprite().resetBattlePosition();
        this.trainerPokemon.getFrontSprite().setAlpha(1.0f);
        this.trainerPokemon.getFrontSprite().setStartX(-trainerPokemon.getFrontSprite().getWidth());
        this.trainerPokemon.getFrontSprite().setEndY(100);

        if(battleEventQueue != null) {
            battleEventQueue.clear();
        }

        battleEventQueue = new LinkedList<>();

        battleEventQueue.add(new BattleIntroductionEvent(playerSprite, trainerPokemon));
        battleEventQueue.add(new TrainerSummonPokemonEvent(playerSprite, playerPokemon));

        currentEvent = battleEventQueue.poll();

        battleScreenState = BattleScreenState.Introduction;

        battleOver = false;
        playerLost = false;
        isWildBattle = true;
        trainerPartyIndex = 0;
        lowHealthSoundPlayed = false;
    }

    private int calculateDamage(PokemonMove pokemonMove, Pokemon attacker, Pokemon defender) {
        int damage;
        double attackDefenseRatio = 1.0;
        int targets = 1;
        double parentalBond = 1.0;
        double weather = 1.0;
        double critical = 1.0;
        double random = 0.85 + (RANDOM.nextDouble() * 0.15);
        double stab = 1.0;

        int movePower = pokemonMove.getDamage();

        if (pokemonMove.getMoveCategory() == MoveCategory.Physical) {
            attackDefenseRatio = (double) attacker.getAttack() / (double) defender.getDefense();
        } else if (pokemonMove.getMoveCategory() == MoveCategory.Special) {
            attackDefenseRatio = (double) attacker.getSpecialAttack() / (double) defender.getSpecialDefense();
        }

        double levelPowerRatio = ((((2 * (double) attacker.getLevel() / 5) + 2) * movePower * attackDefenseRatio) / 50) + 2;

        // Struggle is typeless: no STAB and no type effectiveness.
        boolean typeless = pokemonMove == struggle;

        if (!typeless && (attacker.getType1().equals(pokemonMove.getType()) || (attacker.getType2() != null && attacker.getType2().equals(pokemonMove.getType())))) {
            stab = 1.5;
        }

        double effectiveValue = typeless ? 1.0 : getEffectiveRatio(pokemonMove, defender);

        if (effectiveValue >= 2) {
            battleEventQueue.add(new TextEvent("It's a super effective move!"));
        }else if (effectiveValue == 0) {
            battleEventQueue.add(new TextEvent("It doesn't affect " + defender.getName() + "!"));
        } else if(effectiveValue < 1){
            battleEventQueue.add(new TextEvent("It's not an effective move!"));
        }

        damage = (int) Math.round(levelPowerRatio * targets * parentalBond * weather * critical * random * stab * effectiveValue);

        return damage;
    }

    public void setupBattleTurns() {
        playerProjectedHealth = playerPokemon.getCurrentHealth();
        trainerProjectedHealth = trainerPokemon.getCurrentHealth();

        PokemonMove playerMove = getPlayerMove();
        PokemonMove trainerMove = getTrainerMove();

        // The second mover only acts if neither Pokemon fainted (Struggle recoil can faint the first mover).
        if (isFirstTurn()) {
            battleTurn(playerMove, playerPokemon, trainerPokemon);

            if(!trainerPokemon.isFainted() && !playerPokemon.isFainted()) battleTurn(trainerMove, trainerPokemon, playerPokemon);
        } else {
            battleTurn(trainerMove, trainerPokemon, playerPokemon);

            if(!playerPokemon.isFainted() && !trainerPokemon.isFainted()) battleTurn(playerMove, playerPokemon, trainerPokemon);
        }
    }

    private PokemonMove getPlayerMove() {
        if (!hasUsableMove(playerPokemon)) return struggle;

        int clampedMoveId = Math.min(moveSelectId - 1, playerPokemon.getPokemonMovesList().size() - 1);

        return playerPokemon.getMove(clampedMoveId);
    }

    private void battleTurn(PokemonMove move, Pokemon attacker, Pokemon defender) {
        boolean isStruggle = move == struggle;

        if (isStruggle) {
            battleEventQueue.add(new TextEvent(attacker.getName() + " has no moves left!"));
        } else {
            move.setCurrentPowerPoints(Math.max(0, move.getCurrentPowerPoints() - 1));
        }

        battleEventQueue.add(new TextEvent(attacker.getName() + " used " + move.getName() + "!"));

        if(move.getMoveCategory() == MoveCategory.Physical || move.getMoveCategory() == MoveCategory.Special) {
            int damage = calculateDamage(move, attacker, defender);

            battleEventQueue.add(new HPAnimationEvent(defender, damage));
            boolean defenderFaints = applyProjectedDamage(defender, damage) <= 0;
            boolean attackerFaints = false;

            if (isStruggle) {
                int recoil = Math.max(1, attacker.getMaxHealth() / 4);

                battleEventQueue.add(new TextEvent(attacker.getName() + " is hit with recoil!"));
                battleEventQueue.add(new HPAnimationEvent(attacker, recoil));
                attackerFaints = applyProjectedDamage(attacker, recoil) <= 0;
            }

            // Show every faint first, then resolve outcomes. Marking the attacker fainted before
            // resolving means a user that faints from recoil gains no exp from the KO.
            if (defenderFaints) queueFaint(defender);
            if (attackerFaints) queueFaint(attacker);

            // Defender first: if both last Pokemon faint, the first resolved faint decides the
            // outcome, so the Struggle user wins (Gen 5+ rule).
            if (defenderFaints) resolveFaint(defender);
            if (attackerFaints) resolveFaint(attacker);
        } else {
            battleEventQueue.add(new TextEvent(attacker.getName() + " did nothing!"));
        }
    }

    private int applyProjectedDamage(Pokemon target, int damage) {
        if (target == playerPokemon) {
            playerProjectedHealth = Math.max(0, playerProjectedHealth - damage);
            return playerProjectedHealth;
        }

        trainerProjectedHealth = Math.max(0, trainerProjectedHealth - damage);
        return trainerProjectedHealth;
    }

    /** Marks the Pokemon fainted and queues its faint animation and message. */
    private void queueFaint(Pokemon faintedPokemon) {
        faintedPokemon.setFainted(true);

        if(faintedPokemon == playerPokemon) {
            int playerFaintLine = 580;

            battleEventQueue.add(new PokemonFaintEvent(faintedPokemon.getBackSprite(), playerFaintLine));
        } else {
            int trainerFaintLine = 400;

            battleEventQueue.add(new PokemonFaintEvent(faintedPokemon.getFrontSprite(), trainerFaintLine));
        }

        battleEventQueue.add(new TextEvent(faintedPokemon.getName() + " has fainted!"));
    }

    /** Applies the consequences of a faint: exp, next trainer Pokemon, or the battle outcome. */
    private void resolveFaint(Pokemon faintedPokemon) {
        // Outcome already decided earlier this turn (double faint from Struggle recoil).
        if (battleOver) return;

        if(faintedPokemon == playerPokemon) {
            if(allPokemonFainted(playerParty)) {
                battleOver = true;
                playerLost = true;
                battleEventQueue.add(new TextEvent("You have no more Pokemon that can fight!"));
            }
        } else {
            gainExperience();

            if(allPokemonFainted(trainerParty)) {
                battleOver = true;
                battleEventQueue.add(new TextEvent(playerPokemon.getName() + " wins!"));
            } else {
                trainerPartyIndex++;
                battleEventQueue.add(new TextEvent("Trainer sent out " + trainerParty.get(trainerPartyIndex).getName() + "!"));
                battleEventQueue.add(new ChangeSpriteEvent(battleManager, trainerParty.get(trainerPartyIndex)));
            }
        }
    }

    private void gainExperience() {
        // A Pokemon that fainted (e.g. from Struggle recoil) gains no exp.
        if (playerPokemon.isFainted()) return;

        ExperienceCalculator calculator = new ExperienceCalculator();
        calculator.setIsWild(isWildBattle);
        int exp = calculator.calculateExp(trainerPokemon);

        battleEventQueue.add(new TextEvent(playerPokemon.getName() + " gained " + exp + " EXP. Points!"));
        battleEventQueue.add(new ExpAnimationEvent(playerPokemon, exp));
    }

    private PokemonMove getTrainerMove() {
        double effectiveRatio;
        int highestMovePower = 0;
        PokemonMove highestDamageMove = null;
        PokemonMove firstUsableMove = null;

        for (PokemonMove move : trainerPokemon.getPokemonMovesList()) {
            if(move.getCurrentPowerPoints() > 0) {
                if (firstUsableMove == null) firstUsableMove = move;

                effectiveRatio = getEffectiveRatio(move, playerPokemon);

                if(effectiveRatio > 1) {
                    return move;
                } else if(effectiveRatio > 0 && move.getDamage() > highestMovePower) {
                    highestMovePower = move.getDamage();
                    highestDamageMove = move;
                }
            }
        }

        // Struggle only when no move has PP left (mainline rule), not when the remaining moves are weak/ineffective.
        if (highestDamageMove != null) return highestDamageMove;
        if (firstUsableMove != null) return firstUsableMove;

        return struggle;
    }

    private boolean hasUsableMove(Pokemon pokemon) {
        for (PokemonMove move : pokemon.getPokemonMovesList()) {
            if (move.getCurrentPowerPoints() > 0) return true;
        }

        return false;
    }

    public boolean playerHasUsableMove() {
        return hasUsableMove(playerPokemon);
    }

    /** Shows a single message, then returns to the battle options once it's dismissed. */
    public void showMessage(String text) {
        battleEventQueue.add(new TextEvent(text));
        currentEvent = battleEventQueue.poll();
        battleScreenState = BattleScreenState.Battle;
    }

    private double getEffectiveRatio(PokemonMove move, Pokemon defender) {
        double effectiveRatio;

        if (defender.getType2() != null) {
            double typeRatio1 = typeTable.getMoveEffectiveValue(move.getType(), defender.getType1());
            double typeRatio2 = typeTable.getMoveEffectiveValue(move.getType(), defender.getType2());
            effectiveRatio = typeRatio1 * typeRatio2;
        } else {
            effectiveRatio = typeTable.getMoveEffectiveValue(move.getType(), defender.getType1());
        }

        return effectiveRatio;
    }

    public int getBattleOptionId() {
        return battleOptionId;
    }

    public void setBattleOptionId(int battleOptionId) {
        this.battleOptionId = battleOptionId;
    }

    public BattleScreenState getBattleScreenState() {
        return battleScreenState;
    }

    public void setBattleScreenState(BattleScreenState battleScreenState) {
        this.battleScreenState = battleScreenState;
    }

    public int getMoveSelectId() {
        return moveSelectId;
    }

    public void setMoveSelectId(int moveSelectId) {
        this.moveSelectId = moveSelectId;
    }

    public Queue<BattleEvent> getBattleEventQueue() {
        return battleEventQueue;
    }

    public BattleEvent getCurrentEvent() {
        return currentEvent;
    }

    public void setCurrentEvent(BattleEvent currentEvent) {
        this.currentEvent = currentEvent;
    }

    public boolean isBattleOver() {
        return battleOver;
    }

    public boolean isPlayerLost() {
        return playerLost;
    }

    public boolean allPokemonFainted(List<Pokemon> pokemonParty) {
        return pokemonParty.stream().allMatch(Pokemon::isFainted);
    }

    public boolean isFirstTurn() {
        return playerPokemon.getSpeed() > trainerPokemon.getSpeed();
    }

    public Pokemon getPlayerPokemon() {
        return playerPokemon;
    }

    public void setPlayerPokemon(Pokemon playerPokemon) {
        this.playerPokemon = playerPokemon;
        this.lowHealthSoundPlayed = false;
    }

    public Pokemon getTrainerPokemon() {
        return trainerPokemon;
    }

    public void setTrainerPokemon(Pokemon trainerPokemon) {
        this.trainerPokemon = trainerPokemon;
    }

    public Sprite getTrainerBackSprite() {
        return playerSprite;
    }

    public boolean isLowHealthSoundPlayed() {
        return lowHealthSoundPlayed;
    }

    public void setLowHealthSoundPlayed(boolean lowHealthSoundPlayed) {
        this.lowHealthSoundPlayed = lowHealthSoundPlayed;
    }

    public boolean isPlayerPokemonLowHealth() {
        double healthRatio = (double) playerPokemon.getCurrentHealth() / playerPokemon.getMaxHealth();

        return  healthRatio > 0.0 && healthRatio <= 0.25;
    }
}
