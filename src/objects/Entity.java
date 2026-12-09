package objects;

import framework.Handler;
import framework.enums.EntityDirection;
import framework.enums.EntityState;
import framework.enums.ObjectId;

import java.awt.*;

public abstract class Entity {

    protected Handler handler;
    protected float x;
    protected float y;
    protected int width;
    protected int height;
    protected ObjectId id;

    protected EntityDirection entityDirection;
    protected EntityState entityState;

    // Grid position — logical source of truth for movement
    protected int gridX;
    protected int gridY;

    // Movement cell size in pixels (2x base tile = 80x80); set by initGrid
    protected int moveTileW;
    protected int moveTileH;

    // Movement interpolation state
    protected float moveProgress = 0f;  // 0.0 = at source, 1.0 = at destination
    protected float moveSpeed = 0.05f;  // progress increment per frame (0.05 = 20 frames/step)
    protected int moveSourcePixelX;
    protected int moveSourcePixelY;
    protected int moveTargetPixelX;
    protected int moveTargetPixelY;

    public Entity(Handler handler, float x, float y, int width, int height, EntityDirection entityDirection, ObjectId id) {
        this.handler = handler;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.id = id;
        this.entityDirection = entityDirection;
        this.entityState = EntityState.Standing;
    }

    public Entity(Handler handler, float x, float y, int width, int height, EntityDirection entityDirection, EntityState entityState, ObjectId id) {
        this.handler = handler;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.entityDirection = entityDirection;
        this.entityState = entityState;
        this.id = id;
    }

    // -------------------------------------------------------------------------
    // Grid / pixel conversion
    // -------------------------------------------------------------------------

    /**
     * Converts a grid cell coordinate to the pixel X used for rendering.
     * The sprite is horizontally centered within the movement cell.
     */
    protected int gridToPixelX(int gx) {
        return gx * moveTileW + (moveTileW - width) / 2;
    }

    /**
     * Converts a grid cell coordinate to the pixel Y used for rendering.
     * The sprite is bottom-aligned within the movement cell.
     */
    protected int gridToPixelY(int gy) {
        return (gy + 1) * moveTileH - height;
    }

    /**
     * Initialises grid position from the entity's current pixel coordinates.
     * Must be called by World after construction, once scaledTileWidth/Height are known.
     * Each movement cell spans 2x2 base tiles (80x80 pixels).
     */
    public void initGrid(int tileW, int tileH) {
        moveTileW = tileW * 2;
        moveTileH = tileH * 2;
        gridX = (int) (x / moveTileW);
        gridY = (int) (y / moveTileH);
        // Snap pixel position to the movement cell
        x = gridToPixelX(gridX);
        y = gridToPixelY(gridY);
        entityState = EntityState.Standing;
        moveProgress = 0f;
    }

    // -------------------------------------------------------------------------
    // Tile-based movement
    // -------------------------------------------------------------------------

    /**
     * Attempts to start a move in the given direction.
     * Returns true if the move was initiated, false if blocked or already moving.
     */
    protected boolean tryMove(EntityDirection direction, World world) {
        if (entityState == EntityState.Walking) return false;

        int targetGX = gridX;
        int targetGY = gridY;

        switch (direction) {
            case UP    -> targetGY--;
            case DOWN  -> targetGY++;
            case LEFT  -> targetGX--;
            case RIGHT -> targetGX++;
        }

        // Collision check — each movement cell spans 2x2 base tiles
        if (!world.isMoveCellWalkable(targetGX, targetGY)) return false;

        // Entity occupancy check
        for (Entity e : world.getEntityManager().getEntities()) {
            if (e == this) continue;
            if (e.gridX == targetGX && e.gridY == targetGY) return false;
        }

        // Commit the move
        entityDirection = direction;
        entityState = EntityState.Walking;
        moveSourcePixelX = (int) x;
        moveSourcePixelY = (int) y;
        gridX = targetGX;
        gridY = targetGY;
        moveTargetPixelX = gridToPixelX(gridX);
        moveTargetPixelY = gridToPixelY(gridY);
        moveProgress = 0f;
        return true;
    }

    /**
     * Advances the movement interpolation. Call from update() every frame.
     * Returns true if a step completed this frame, false otherwise.
     */
    protected boolean updateMovement() {
        if (entityState != EntityState.Walking) return false;

        moveProgress += moveSpeed;
        if (moveProgress >= 1.0f) {
            moveProgress = 1.0f;
            x = moveTargetPixelX;
            y = moveTargetPixelY;
            entityState = EntityState.Standing;
            return true;
        }

        x = moveSourcePixelX + (moveTargetPixelX - moveSourcePixelX) * moveProgress;
        y = moveSourcePixelY + (moveTargetPixelY - moveSourcePixelY) * moveProgress;
        return false;
    }

    // -------------------------------------------------------------------------
    // Abstract interface
    // -------------------------------------------------------------------------

    protected abstract void update();

    protected abstract void render(Graphics g, int renderX, int renderY);

    protected abstract Rectangle getBounds(boolean isCollidingEntity);

    // -------------------------------------------------------------------------
    // Getters / setters
    // -------------------------------------------------------------------------

    public float getX() { return x; }
    public void setX(float x) { this.x = x; }

    public float getY() { return y; }
    public void setY(float y) { this.y = y; }

    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }

    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }

    public ObjectId getId() { return id; }

    public int getGridX() { return gridX; }
    public int getGridY() { return gridY; }

    public EntityDirection getEntityDirection() { return entityDirection; }
    public void setEntityDirection(EntityDirection entityDirection) { this.entityDirection = entityDirection; }

    public EntityState getEntityState() { return entityState; }
    public void setEntityState(EntityState entityState) { this.entityState = entityState; }
}
