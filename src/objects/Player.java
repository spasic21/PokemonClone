package objects;

import framework.Animation;
import framework.Handler;
import framework.SpriteSheet;
import framework.MapTransitionPoint;
import framework.enums.EntityDirection;
import framework.enums.EntityState;
import framework.enums.GameState;
import framework.enums.ObjectId;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class Player extends Entity {

    private static final Random RANDOM = new Random();

    private final Rectangle bounds = new Rectangle();

    private Map<String, Animation> playerAnimations = new HashMap<>();
    private BufferedImage[][] playerActions = new BufferedImage[4][3];
    private SpriteSheet spriteSheet;

    public Player(Handler handler, float x, float y, int width, int height, EntityDirection entityDirection, ObjectId id) {
        super(handler, x, y, width, height, entityDirection, id);

        this.moveSpeed = 0.05f; // 20 frames per tile step — 80px / 20 = 4px/frame

        try {
            spriteSheet = new SpriteSheet("/player_sprite_sheet.png");
        } catch (Exception e) {
            e.printStackTrace();
        }

        loadActions();
        loadAnimations();
    }

    private void loadActions() {
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 3; j++) {
                playerActions[i][j] = spriteSheet.grabImage(j + 1, i + 1, 18, 18);
            }
        }
    }

    private void loadAnimations() {
        playerAnimations.put("playerWalkDown",  new Animation(100, playerActions[0][0], playerActions[0][1], playerActions[0][2], playerActions[0][1]));
        playerAnimations.put("playerWalkUp",    new Animation(100, playerActions[1][0], playerActions[1][1], playerActions[1][2], playerActions[1][1]));
        playerAnimations.put("playerWalkLeft",  new Animation(100, playerActions[2][0], playerActions[2][1], playerActions[2][0], playerActions[2][1]));
        playerAnimations.put("playerWalkRight", new Animation(100, playerActions[3][0], playerActions[3][1], playerActions[3][0], playerActions[3][1]));
    }

    @Override
    public void update() {
        // Only tick the animation for the direction the player is facing
        if (entityState == EntityState.Walking) {
            getActiveAnimation().update();
        }

        if (entityState == EntityState.Standing) {
            EntityDirection requested = getRequestedDirection();
            if (requested != null) {
                entityDirection = requested;
                tryMove(requested, handler.getWorld());
            }
        }

        boolean stepCompleted = updateMovement();

        if (stepCompleted) {
            onStepCompleted();

            // If key is still held, start the next step immediately (continuous walking)
            if (entityState == EntityState.Standing) {
                EntityDirection requested = getRequestedDirection();
                if (requested != null) {
                    entityDirection = requested;
                    tryMove(requested, handler.getWorld());
                }
            }
        }
    }

    @Override
    public void render(Graphics g, int renderX, int renderY) {
        BufferedImage image;

        if (entityState == EntityState.Walking) {
            image = getActiveAnimation().getCurrentFrame();
        } else {
            Animation anim = getActiveAnimation();
            anim.setIndex(1);
            image = anim.getCurrentFrame();
        }

        g.drawImage(image, renderX, renderY, width, height, null);
    }

    @Override
    public Rectangle getBounds(boolean isCollidingEntity) {
        bounds.setBounds(gridX * moveTileW, gridY * moveTileH, moveTileW, moveTileH);
        return bounds;
    }

    private Animation getActiveAnimation() {
        return switch (entityDirection) {
            case UP    -> playerAnimations.get("playerWalkUp");
            case DOWN  -> playerAnimations.get("playerWalkDown");
            case LEFT  -> playerAnimations.get("playerWalkLeft");
            case RIGHT -> playerAnimations.get("playerWalkRight");
        };
    }

    private EntityDirection getRequestedDirection() {
        if (handler.getGameKeyInput().isUp())    return EntityDirection.UP;
        if (handler.getGameKeyInput().isDown())  return EntityDirection.DOWN;
        if (handler.getGameKeyInput().isLeft())  return EntityDirection.LEFT;
        if (handler.getGameKeyInput().isRight()) return EntityDirection.RIGHT;
        return null;
    }

    private void onStepCompleted() {
        World world = handler.getWorld();

        // Check grass encounter — test all 4 base tiles in the 2x2 movement cell
        int baseTileX = gridX * 2;
        int baseTileY = gridY * 2;
        outer:
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                Tile tile = world.getCollisionTile(baseTileX + dx, baseTileY + dy);
                if (tile != null && tile.getId() == ObjectId.GrassTile) {
                    int roll = RANDOM.nextInt(199) + 1;
                    if (roll == 5) {
                        entityState = EntityState.Standing;
                        handler.getGameKeyInput().resetKeys();
                        handler.setNextTransition(RANDOM.nextInt(3) + 1, GameState.Battle);
                        return;
                    }
                    break outer;
                }
            }
        }

        // Check map transitions — fire if the trigger overlaps any part of the player's movement cell.
        // Rectangle.intersects is edge-exclusive, so a trigger only touching a neighbouring cell's edge won't fire.
        Rectangle cellBounds = getBounds(false);

        for (MapTransitionPoint point : world.getTransitionPoints()) {
            if (point.triggerBounds().intersects(cellBounds)) {
                handler.getGameKeyInput().resetKeys();
                handler.setPendingWorld(new World(handler, point.targetLocation(), point.targetPoint(), this.entityDirection));
                handler.setNextTransition(1, GameState.Game);
                return;
            }
        }
    }
}
