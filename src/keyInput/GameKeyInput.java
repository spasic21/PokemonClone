package keyInput;

import battle.BattleManager;
import framework.Handler;
import framework.enums.GameState;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.concurrent.ConcurrentLinkedQueue;

public class GameKeyInput extends KeyAdapter {

    private final Handler handler;

    private final PlayerKeyInput playerKeyInput;

    private final BattleKeyInput battleKeyInput;

    private final MenuKeyInput menuKeyInput;

    private final PokemonMenuKeyInput pokemonMenuKeyInput;

    private final PokemonSummaryKeyInput pokemonSummaryKeyInput;

    private final BagKeyInput bagKeyInput;

    private final DialogueKeyInput dialogueKeyInput;

    public GameKeyInput(Handler handler, BattleManager battleManager) {
        this.handler = handler;
        this.playerKeyInput = new PlayerKeyInput(handler);
        this.battleKeyInput = new BattleKeyInput(handler, battleManager);
        this.menuKeyInput = new MenuKeyInput(handler);
        this.pokemonMenuKeyInput = new PokemonMenuKeyInput(handler);
        this.pokemonSummaryKeyInput = new PokemonSummaryKeyInput(handler);
        this.bagKeyInput = new BagKeyInput(handler);
        this.dialogueKeyInput = new DialogueKeyInput(handler);
    }

    // AWT delivers key events on the Event Dispatch Thread, but all game state is owned by the
    // game loop thread. Events are queued here and dispatched from Game.update() via processInput(),
    // so key handlers never race with update()/render().
    private final ConcurrentLinkedQueue<KeyEvent> pendingEvents = new ConcurrentLinkedQueue<>();

    @Override
    public void keyPressed(KeyEvent e) {
        pendingEvents.offer(e);
    }

    @Override
    public void keyReleased(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            System.exit(0);
        }

        pendingEvents.offer(e);
    }

    /**
     * Dispatches all key events queued since the last call. Must only be called from the game loop thread.
     */
    public void processInput() {
        KeyEvent e;
        while ((e = pendingEvents.poll()) != null) {
            if (e.getID() == KeyEvent.KEY_PRESSED) {
                dispatchKeyPressed(e);
            } else if (e.getID() == KeyEvent.KEY_RELEASED) {
                dispatchKeyReleased(e);
            }
        }
    }

    private void dispatchKeyPressed(KeyEvent e) {
        if (handler.getGame().getGameState() == GameState.Game) {
            playerKeyInput.keyPressed(e);
        }
    }

    private void dispatchKeyReleased(KeyEvent e) {
        switch (handler.getGame().getGameState()) {
            case Game -> playerKeyInput.keyReleased(e);
            case Battle -> battleKeyInput.keyReleased(e);
            case Menu -> menuKeyInput.keyReleased(e);
            case PokemonMenu -> pokemonMenuKeyInput.keyReleased(e);
            case PokemonSummary -> pokemonSummaryKeyInput.keyReleased(e);
            case Bag -> bagKeyInput.keyReleased(e);
            case Dialogue -> dialogueKeyInput.keyReleased(e);
        }
    }

    public boolean isUp() {
        return movementCooldown <= 0 && playerKeyInput.up;
    }

    public boolean isDown() {
        return movementCooldown <= 0 && playerKeyInput.down;
    }

    public boolean isRight() {
        return movementCooldown <= 0 && playerKeyInput.right;
    }

    public boolean isLeft() {
        return movementCooldown <= 0 && playerKeyInput.left;
    }

    private int movementCooldown = 0;

    public void tickCooldown() {
        if (movementCooldown > 0) movementCooldown--;
    }

    public void resetKeys() {
        playerKeyInput.up = false;
        playerKeyInput.down = false;
        playerKeyInput.left = false;
        playerKeyInput.right = false;
        movementCooldown = 20;
    }

    public int getMenuOptionId() {
        return menuKeyInput.getMenuOptionId();
    }

    public int getPokemonMenuOptionId() {
        return pokemonMenuKeyInput.getPokemonOptionId();
    }

    public int getPokemonSummaryPageId() {
        return pokemonSummaryKeyInput.getPageId();
    }

    public int getPokemonId() {
        return pokemonSummaryKeyInput.getPokemonId();
    }

    public void setPokemonId(int pokemonId) {
        pokemonSummaryKeyInput.setPokemonId(pokemonId);
    }

    public boolean isMoveSelect() {
        return pokemonSummaryKeyInput.isMoveSelect();
    }

    public int getMoveId() {
        return pokemonSummaryKeyInput.getMoveId();
    }

    public int getPocketId() {
        return bagKeyInput.getPocketId();
    }

    public int getItemId() {
        return bagKeyInput.getItemId();
    }

    public int getStartIndex() {
        return bagKeyInput.getStartIndex();
    }
}
