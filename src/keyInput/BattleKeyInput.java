package keyInput;

import battle.BattleManager;
import battle.event.BattleEvent;
import battle.event.ExpAnimationEvent;
import battle.event.PokemonFaintEvent;
import framework.Handler;
import framework.SoundManager;
import framework.enums.GameState;
import objects.pokemon.Pokemon;

import java.awt.event.KeyEvent;

public class BattleKeyInput extends KeyInput {

    private int battleOptionId;
    private int moveOptionId;

    private final BattleManager battleManager;

    public BattleKeyInput(Handler handler, BattleManager battleManager) {
        super(handler);
        this.battleManager = battleManager;
    }

    public void keyPressed(KeyEvent e) {
    }

    public void keyReleased(KeyEvent e) {
        if (battleManager.getBattleScreenState() == BattleManager.BattleScreenState.Introduction) {
            introductionControls(e.getKeyCode());
        } else if (battleManager.getBattleScreenState() == BattleManager.BattleScreenState.BattleOptionSelect) {
            battleControls(e.getKeyCode());
        } else if (battleManager.getBattleScreenState() == BattleManager.BattleScreenState.MoveSelect) {
            moveSelectControls(e.getKeyCode());
        } else if (battleManager.getBattleScreenState() == BattleManager.BattleScreenState.Battle) {
            progressControls(e.getKeyCode());
        } else if (battleManager.getBattleScreenState() == BattleManager.BattleScreenState.BattleWin) {
            handler.getGame().getMusicManager().resumeLocationMusic();
            handler.setNextTransition(1, GameState.Game);
        } else if (battleManager.getBattleScreenState() == BattleManager.BattleScreenState.BattleLoss) {
            // TEMPORARY: heal in place and return to the overworld.
            // Replace with a whiteout to the last Pokemon Center once one exists (see docs/fixes_high.md).
            for (Pokemon pokemon : handler.getPokemonParty()) {
                pokemon.fullHeal();
            }

            handler.getGame().getMusicManager().resumeLocationMusic();
            handler.setNextTransition(1, GameState.Game);
        }
    }

    private void introductionControls(int keyCode) {
        if (keyCode == KeyEvent.VK_J) {
            battleManager.getCurrentEvent().advance();
            if (battleManager.getCurrentEvent().isFinished() && battleManager.getBattleEventQueue().peek() != null) {
                battleManager.setCurrentEvent(battleManager.getBattleEventQueue().poll());
                SoundManager.playSound("ButtonSound");
            } else if (battleManager.getCurrentEvent().isFinished() && battleManager.getBattleEventQueue().peek() == null) {
                battleManager.setCurrentEvent(null);
                battleManager.setBattleScreenState(BattleManager.BattleScreenState.BattleOptionSelect);
            }
        }
    }

    private void battleControls(int keyCode) {
        this.battleOptionId = battleManager.getBattleOptionId();

        if (keyCode == KeyEvent.VK_A || keyCode == KeyEvent.VK_D) {
            if (battleOptionId == 1 || battleOptionId == 3) {
                ++battleOptionId;
            } else {
                --battleOptionId;
            }

            SoundManager.playSound("ButtonSound");
        } else if (keyCode == KeyEvent.VK_W || keyCode == KeyEvent.VK_S) {
            if (battleOptionId == 1 || battleOptionId == 2) {
                battleOptionId += 2;
            } else {
                battleOptionId -= 2;
            }

            SoundManager.playSound("ButtonSound");
        } else if (keyCode == KeyEvent.VK_J) {
            if (battleOptionId == 1) {
                if (battleManager.playerHasUsableMove()) {
                    battleManager.setBattleScreenState(BattleManager.BattleScreenState.MoveSelect);
                } else {
                    // No PP left on any move: skip the move menu and Struggle (mainline behaviour).
                    startTurn();
                }
            } else if (battleOptionId == 4) {
                SoundManager.playSound("RunningAwaySound");
                handler.getGame().setBattleStarted(false);
                handler.getGame().getMusicManager().resumeLocationMusic();
                handler.getGame().setGameState(GameState.Game);
            }

            SoundManager.playSound("ButtonSound");
        }

        battleManager.setBattleOptionId(battleOptionId);
    }

    private void moveSelectControls(int keyCode) {
        Pokemon playerPokemon = battleManager.getPlayerPokemon();
        int numMove = playerPokemon.getPokemonMovesList().size();
        this.moveOptionId = battleManager.getMoveSelectId();

        if (keyCode == KeyEvent.VK_A || keyCode == KeyEvent.VK_D) {
            if (moveOptionId == 1 || moveOptionId == 3) {
                ++moveOptionId;

                if ((moveOptionId == 2 && numMove == 1) || (moveOptionId == 4 && numMove == 3)) {
                    --moveOptionId;
                }
            } else {
                --moveOptionId;
            }

            SoundManager.playSound("ButtonSound");
        } else if (keyCode == KeyEvent.VK_W || keyCode == KeyEvent.VK_S) {
            if (moveOptionId == 1 || moveOptionId == 2) {
                moveOptionId += 2;

                if ((moveOptionId == 3 && numMove == 2) || (moveOptionId == 4 && numMove == 2) || (moveOptionId == 4 && numMove == 3)) {
                    moveOptionId -= 2;
                }
            } else {
                moveOptionId -= 2;
            }

            SoundManager.playSound("ButtonSound");
        } else if (keyCode == KeyEvent.VK_J) {
            int selectedMove = Math.min(moveOptionId - 1, numMove - 1);

            if (playerPokemon.getMove(selectedMove).getCurrentPowerPoints() > 0) {
                startTurn();
            } else {
                battleManager.showMessage("There's no PP left for this move!");
            }

            SoundManager.playSound("ButtonSound");
        } else if (keyCode == KeyEvent.VK_K) {
            battleManager.setBattleScreenState(BattleManager.BattleScreenState.BattleOptionSelect);
            SoundManager.playSound("ButtonSound");
        }

        battleManager.setMoveSelectId(moveOptionId);
    }

    private void startTurn() {
        battleManager.setupBattleTurns();
        battleManager.setCurrentEvent(battleManager.getBattleEventQueue().poll());
        battleManager.setBattleScreenState(BattleManager.BattleScreenState.Battle);
    }

    private void progressControls(int keyCode) {
        if (keyCode == KeyEvent.VK_J) {
            BattleEvent finishedEvent = battleManager.getCurrentEvent();
            battleManager.getCurrentEvent().advance();
            if (battleManager.getCurrentEvent().isFinished() && battleManager.getBattleEventQueue().peek() != null) {
                if (battleManager.getBattleEventQueue().peek() instanceof PokemonFaintEvent)
                    SoundManager.playSound("FaintedSound");

                if (finishedEvent instanceof ExpAnimationEvent && battleManager.isBattleOver())
                    handler.getGame().getMusicManager().playVictoryFanfare();

                battleManager.setCurrentEvent(battleManager.getBattleEventQueue().poll());
            } else if (battleManager.getCurrentEvent().isFinished() && battleManager.getBattleEventQueue().peek() == null) {
                battleManager.setCurrentEvent(null);
            }

            if (battleManager.getBattleScreenState() == BattleManager.BattleScreenState.Battle) {
                if (battleManager.getBattleEventQueue().isEmpty() && battleManager.getCurrentEvent() == null) {
                    if (battleManager.isBattleOver()) {
                        battleManager.setBattleScreenState(battleManager.isPlayerLost()
                                ? BattleManager.BattleScreenState.BattleLoss
                                : BattleManager.BattleScreenState.BattleWin);
                    } else {
                        battleManager.setBattleScreenState(BattleManager.BattleScreenState.BattleOptionSelect);
                    }
                }
            }

            SoundManager.playSound("ButtonSound");
        }
    }
}
