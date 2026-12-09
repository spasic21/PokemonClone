package keyInput;

import framework.Handler;
import framework.SoundManager;
import framework.enums.EntityDirection;
import framework.enums.GameState;
import objects.Entity;
import objects.NPC;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.Random;

public class PlayerKeyInput extends KeyInput {

    private static final Random RANDOM = new Random();

    public PlayerKeyInput(Handler handler) {
        super(handler);
    }

    private EntityDirection oppositeDirection(EntityDirection dir) {
        return switch (dir) {
            case UP    -> EntityDirection.DOWN;
            case DOWN  -> EntityDirection.UP;
            case LEFT  -> EntityDirection.RIGHT;
            case RIGHT -> EntityDirection.LEFT;
        };
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int key = e.getKeyCode();

        if (key == KeyEvent.VK_W && !up) {
            up = true;
        }

        if (key == KeyEvent.VK_S && !down) {
            down = true;
        }

        if (key == KeyEvent.VK_D && !right) {
            right = true;
        }

        if (key == KeyEvent.VK_A && !left) {
            left = true;
        }

        if (key == KeyEvent.VK_SPACE) {
            handler.getGameKeyInput().resetKeys();
            handler.setNextTransition(RANDOM.nextInt(3) + 1, GameState.Battle);
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        int key = e.getKeyCode();

        if (key == KeyEvent.VK_W) {
            up = false;
        }
        if (key == KeyEvent.VK_S) {
            down = false;
        }

        if (key == KeyEvent.VK_D) {
            right = false;
        }

        if (key == KeyEvent.VK_A) {
            left = false;
        }

        if (key == KeyEvent.VK_J) {
            NPC targetNpc = null;

            var player = handler.getWorld().getEntityManager().getPlayer();
            int facingGX = player.getGridX();
            int facingGY = player.getGridY();
            switch (player.getEntityDirection()) {
                case UP    -> facingGY--;
                case DOWN  -> facingGY++;
                case LEFT  -> facingGX--;
                case RIGHT -> facingGX++;
            }

            // Check the cell directly in front of the player
            for (Entity entity : handler.getWorld().getEntityManager().getEntities()) {
                if (entity instanceof NPC npc && npc.getGridX() == facingGX && npc.getGridY() == facingGY) {
                    targetNpc = npc;
                    break;
                }
            }

            // Fallback: interaction zone (e.g. NPC behind a counter, range > 1)
            if (targetNpc == null) {
                Rectangle playerBounds = player.getBounds(false);
                for (Entity entity : handler.getWorld().getEntityManager().getEntities()) {
                    if (entity instanceof NPC npc && npc.getInteractionZone().intersects(playerBounds)) {
                        targetNpc = npc;
                        break;
                    }
                }
            }

            if (targetNpc != null) {
                SoundManager.playSound("ButtonSound");
                targetNpc.setEntityDirection(oppositeDirection(player.getEntityDirection()));
                handler.setCurrentNpc(targetNpc);
                handler.getDialogueScreen().startDialogue(targetNpc);
                handler.getGame().setGameState(GameState.Dialogue);
            }
        }

        if(key == KeyEvent.VK_ENTER) {
            SoundManager.playSound("MenuSound");
            handler.getGame().setGameState(GameState.Menu);
        }
    }
}
