package framework.pokemon;

import objects.pokemon.Pokemon;
import objects.pokemon.PokemonBackSprite;
import objects.pokemon.PokemonBaseStat;
import objects.pokemon.PokemonFrontSprite;
import objects.pokemon.PokemonMove;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class PokemonGenerator {

    private static final Random RANDOM = new Random();

    private final PokemonDatabase pokemonDatabase;

    private final String[] pokemonEncounters = {"Bulbasaur", "Pidgey", "Caterpie", "Weedle", "Zubat", "Chikorita", "Hoothoot", "Ledyba", "Mareep"};

    public PokemonGenerator(PokemonDatabase pokemonDatabase) {
        this.pokemonDatabase = pokemonDatabase;
    }

    public Pokemon generatePokemon(String name) {
        Pokemon pokemon = new Pokemon();
        boolean hasName = name != null;

        if (hasName) {
            pokemon.setName(name);
        } else {
            pokemon.setName(pokemonEncounters[RANDOM.nextInt(pokemonEncounters.length)]);
        }

        generateIndividualValues(pokemon, hasName);

        Pokemon databasePokemon = pokemonDatabase.getPokemon(pokemon.getName());

        for (PokemonBaseStat stat : databasePokemon.getBaseStats()) {
            switch (stat.name()) {
                case "hp" -> {
                    int health = calculateHP(stat.baseStat(), pokemon.getHealthIV(), 0, pokemon.getLevel());
                    pokemon.setCurrentHealth(health);
                    pokemon.setMaxHealth(health);
                }

                case "attack" -> {
                    int attack = calculateStat(stat.baseStat(), pokemon.getAttackIV(), 0, pokemon.getLevel());
                    pokemon.setAttack(attack);
                }

                case "defense" -> {
                    int defense = calculateStat(stat.baseStat(), pokemon.getDefenseIV(), 0, pokemon.getLevel());
                    pokemon.setDefense(defense);
                }

                case "specialAttack" -> {
                    int specialAttack = calculateStat(stat.baseStat(), pokemon.getSpecialAttackIV(), 0, pokemon.getLevel());
                    pokemon.setSpecialAttack(specialAttack);
                }

                case "specialDefense" -> {
                    int specialDefense = calculateStat(stat.baseStat(), pokemon.getSpecialDefenseIV(), 0, pokemon.getLevel());
                    pokemon.setSpecialDefense(specialDefense);
                }

                case "speed" -> {
                    int speed = calculateStat(stat.baseStat(), pokemon.getSpeedIV(), 0, pokemon.getLevel());
                    pokemon.setSpeed(speed);
                }
            }
        }

        pokemon.setDexNumber(databasePokemon.getDexNumber());
        pokemon.setType1(databasePokemon.getType1());

        if (databasePokemon.getType2() != null) pokemon.setType2(databasePokemon.getType2());

        pokemon.setFrontSprite(new PokemonFrontSprite(
                databasePokemon.getDexNumber(),
                databasePokemon.getFrontSprite().getColumn(),
                databasePokemon.getFrontSprite().getRow(),
                databasePokemon.getFrontSprite().getWidth(),
                databasePokemon.getFrontSprite().getHeight()));
        pokemon.setBackSprite(new PokemonBackSprite(
                databasePokemon.getDexNumber(),
                databasePokemon.getBackSprite().getColumn(),
                databasePokemon.getBackSprite().getRow(),
                databasePokemon.getBackSprite().getWidth(),
                databasePokemon.getBackSprite().getHeight()));

        // Copy so the instance never shares the database template's list (PokemonBaseStat is an immutable record).
        pokemon.setBaseStats(List.copyOf(databasePokemon.getBaseStats()));
        pokemon.setExpType(databasePokemon.getExpType());
        pokemon.setExpYield(databasePokemon.getExpYield());
        pokemon.setPokemonMovesList(setMoves(pokemon));

        return pokemon;
    }

    private void generateIndividualValues(Pokemon pokemon, boolean isPlayerPokemon) {
        if (isPlayerPokemon) {
            pokemon.setLevel(15);
            pokemon.setHealthIV(31);
            pokemon.setAttackIV(31);
            pokemon.setDefenseIV(31);
            pokemon.setSpecialAttackIV(31);
            pokemon.setSpecialDefenseIV(31);
            pokemon.setSpeedIV(31);
        } else {
            pokemon.setLevel(RANDOM.nextInt(12) + 5);
            pokemon.setHealthIV(RANDOM.nextInt(32));
            pokemon.setAttackIV(RANDOM.nextInt(32));
            pokemon.setDefenseIV(RANDOM.nextInt(32));
            pokemon.setSpecialAttackIV(RANDOM.nextInt(32));
            pokemon.setSpecialDefenseIV(RANDOM.nextInt(32));
            pokemon.setSpeedIV(RANDOM.nextInt(32));
        }
    }

    private int calculateHP(int baseStat, int iv, int ev, int level) {
        double numerator = (2 * baseStat + iv + ((double) ev / 4)) * level;

        return (int) (numerator / 100) + level + 10;
    }

    private int calculateStat(int baseStat, int iv, int ev, int level) {
        double numerator = (2 * baseStat + iv + ((double) ev / 4)) * level;

        return (int) (numerator / 100) + 5;
    }

    private List<PokemonMove> setMoves(Pokemon pokemon) {
        List<PokemonMove> moves = pokemonDatabase.getPokemon(pokemon.getName()).getPokemonMovesList().stream()
                .filter(move -> pokemon.getLevel() >= move.getLevelLearnedAt())
                .sorted(Comparator.comparingInt(PokemonMove::getLevelLearnedAt))
                .map(move -> new PokemonMove(
                        move.getName(), move.getType(), move.getDamage(), move.getAccuracy(),
                        move.getCurrentPowerPoints(), move.getMaxPowerPoints(), move.getMoveCategory(),
                        move.getPriority(), move.getLevelLearnedAt(), move.getDescription()))
                .toList();

        int size = moves.size();

        return moves.subList(Math.max(0, size - 4), size);
    }

    public Pokemon createMyPokemon(String name) {
        Pokemon pokemon = generatePokemon(name);
        ExperienceCalculator experienceCalculator = new ExperienceCalculator();

        pokemon.setCurrentExp(0);
        pokemon.setExpNextLevel(experienceCalculator.calculateExpNextLevel(pokemon));

        return pokemon;
    }
}
