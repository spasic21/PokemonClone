package battle.event;

import objects.pokemon.Pokemon;

import java.awt.*;

public class HPAnimationEvent extends BattleEvent {

    private final Pokemon pokemon;

    private final int damage;

    private int newHealth;

    private boolean started = false;

    public HPAnimationEvent(Pokemon pokemon , int damage) {
        this.pokemon = pokemon;
        this.damage = damage;
    }

    @Override
    public void update() {
        // Target HP is resolved when the animation starts, not when the event is queued,
        // so multiple hits on the same Pokemon in one turn (e.g. Struggle recoil) chain correctly.
        if (!started) {
            newHealth = Math.max(0, pokemon.getCurrentHealth() - damage);
            started = true;
        }

        if (pokemon.getCurrentHealth() <= 0) {
            pokemon.setCurrentHealth(0);
            pokemon.setFainted(true);
            isFinished = true;
        } else if (pokemon.getCurrentHealth() > newHealth) {
            pokemon.setCurrentHealth(pokemon.getCurrentHealth() - 3);
        } else if (pokemon.getCurrentHealth() <= newHealth) {
            pokemon.setCurrentHealth(newHealth);
            isFinished = true;
        }
    }

    @Override
    public void render(Graphics g, int x, int y) {

    }
}
