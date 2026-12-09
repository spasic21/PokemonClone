package objects;

import framework.Animation;
import framework.EventFlagManager;
import framework.Handler;
import framework.SpriteSheet;
import framework.enums.EntityDirection;
import framework.enums.EntityState;
import framework.enums.ObjectId;
import framework.npc.NpcData;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NPC extends Entity {

    private static SpriteSheet spriteSheet;

    private final Map<String, Animation> animations = new HashMap<>();
    private final BufferedImage[][] actions = new BufferedImage[4][3];

    private final NpcData npcData;

    private final Rectangle bounds = new Rectangle();

    // Constructor used by data-driven spawn system
    public NPC(Handler handler, float x, float y, int width, int height, NpcData npcData, ObjectId id) {
        super(handler, x, y, width, height, npcData.getDirection(), id);
        this.npcData = npcData;
        init();
    }

    // Legacy constructor — kept for compatibility, no data model
    public NPC(Handler handler, float x, float y, int width, int height, EntityDirection entityDirection, ObjectId id) {
        super(handler, x, y, width, height, entityDirection, id);
        this.npcData = null;
        init();
    }

    // Legacy constructor with explicit state
    public NPC(Handler handler, float x, float y, int width, int height, EntityDirection entityDirection, EntityState entityState, ObjectId id) {
        super(handler, x, y, width, height, entityDirection, entityState, id);
        this.npcData = null;
        init();
    }

    private void init() {
        if (spriteSheet == null) {
            spriteSheet = new SpriteSheet("/npc_sprite_sheet.png");
        }
        loadActions();
        loadAnimations();
    }

    private void loadActions() {
        int startCol = (npcData != null) ? npcData.getSpriteStartCol() : 1;
        int startRow = (npcData != null) ? npcData.getSpriteStartRow() : 1;
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 3; j++) {
                actions[i][j] = spriteSheet.grabImage(startCol + j, startRow + i, 18, 18);
            }
        }
    }

    private void loadAnimations() {
        animations.put("walkDown",  new Animation(83, actions[0][0], actions[0][1], actions[0][2], actions[0][1]));
        animations.put("walkUp",    new Animation(83, actions[1][0], actions[1][1], actions[1][2], actions[1][1]));
        animations.put("walkLeft",  new Animation(83, actions[2][0], actions[2][1], actions[2][0], actions[2][1]));
        animations.put("walkRight", new Animation(83, actions[3][0], actions[3][1], actions[3][0], actions[3][1]));
    }

    /**
     * Returns the correct dialogue lines for this NPC based on current event flags.
     * Falls back to a placeholder if this NPC has no data model.
     */
    public List<String> resolveDialogue(EventFlagManager efm) {
        if (npcData == null) return List.of("...");
        return npcData.resolveDialogue(efm);
    }

    public String getName() {
        return npcData != null ? npcData.getName() : "NPC";
    }

    @Override
    public void update() {
        // Only tick the active animation; NPCs are currently static
        if (entityState == EntityState.Walking) {
            getActiveAnimation().update();
            updateMovement();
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

    public Rectangle getInteractionZone() {
        int range = (npcData != null) ? npcData.getInteractionRange() : 1;
        int cellX = gridX * moveTileW;
        int cellY = gridY * moveTileH;
        return switch (entityDirection) {
            case DOWN  -> new Rectangle(cellX, cellY + moveTileH, moveTileW, moveTileH * range);
            case UP    -> new Rectangle(cellX, cellY - moveTileH * range, moveTileW, moveTileH * range);
            case LEFT  -> new Rectangle(cellX - moveTileW * range, cellY, moveTileW * range, moveTileH);
            case RIGHT -> new Rectangle(cellX + moveTileW, cellY, moveTileW * range, moveTileH);
        };
    }

    @Override
    public Rectangle getBounds(boolean isCollidingEntity) {
        bounds.setBounds(gridX * moveTileW, gridY * moveTileH, moveTileW, moveTileH);
        return bounds;
    }

    private Animation getActiveAnimation() {
        return switch (entityDirection) {
            case UP    -> animations.get("walkUp");
            case DOWN  -> animations.get("walkDown");
            case LEFT  -> animations.get("walkLeft");
            case RIGHT -> animations.get("walkRight");
        };
    }
}
