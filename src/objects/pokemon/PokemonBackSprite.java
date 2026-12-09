package objects.pokemon;

import framework.SpriteSheet;
import objects.Sprite;

import java.awt.image.BufferedImage;

public class PokemonBackSprite extends Sprite {

    // Resting on-screen position of the player's Pokemon in battle.
    private static final int BATTLE_X = 167;
    private static final int BATTLE_Y = 313;

    private BufferedImage sprite;

    public PokemonBackSprite(int id, int column, int row, int width, int height) {
        super(column, row, width, height);
        resetBattlePosition();

        SpriteSheet spriteSheet;

        if(id < 151) {
            spriteSheet = new SpriteSheet("/sprites/kanto_pokemon_back_sprites.png");
        } else {
            spriteSheet = new SpriteSheet("/sprites/johto_pokemon_back_sprites.png");
        }

        sprite = spriteSheet.grabImage(column, row, width, height);
    }

    /** Restores the resting battle position and full opacity (undoes PokemonFaintEvent's slide/fade). */
    public void resetBattlePosition() {
        this.endX = BATTLE_X;
        this.endY = BATTLE_Y;
        this.alpha = 1.0f;
    }

    public BufferedImage getSprite() {
        return sprite;
    }

    public int getSpriteWidth() {
        return sprite.getWidth() * 5;
    }

    public int getSpriteHeight() {
        return sprite.getHeight() * 5;
    }
}
