package com.pool8.core;

import com.pool8.models.BallType;

import java.util.ArrayList;
import java.util.List;

/**
 * State machine for standard 8-Ball Pool rules:
 * - Open table vs. assigned Solids/Stripes
 * - Foul & scratch detection
 * - Turn switching
 * - Win/Loss evaluation on 8-ball pocket
 */
public class PoolRulesEngine {

    public enum GameState {
        AIMING,
        BALLS_MOVING,
        BALL_IN_HAND,
        GAME_OVER
    }

    private GameState currentState = GameState.AIMING;
    private int currentPlayer = 1; // 1 or 2
    private BallType player1Group = null; // null = Open Table
    private BallType player2Group = null;
    private int winner = 0; // 0 = none, 1 or 2

    private final List<Integer> pocketedThisTurn = new ArrayList<>();
    private final List<Integer> allPocketedBalls = new ArrayList<>();
    private boolean cueBallScratched = false;

    public void onShotStarted() {
        pocketedThisTurn.clear();
        cueBallScratched = false;
        currentState = GameState.BALLS_MOVING;
    }

    public void onBallPocketed(int ballNumber) {
        if (ballNumber == 0) {
            cueBallScratched = true;
            return;
        }
        if (!allPocketedBalls.contains(ballNumber)) {
            allPocketedBalls.add(ballNumber);
            pocketedThisTurn.add(ballNumber);
        }
    }

    /**
     * Evaluates the turn once all balls have come to rest.
     */
    public void evaluateTurn() {
        if (currentState == GameState.GAME_OVER) return;

        // 1. Check if 8-ball was pocketed
        if (pocketedThisTurn.contains(8)) {
            boolean clearedGroup = hasClearedAssignedGroup(currentPlayer);
            if (clearedGroup && !cueBallScratched) {
                winner = currentPlayer;
            } else {
                // Early 8-ball or scratch on 8-ball = loss
                winner = (currentPlayer == 1) ? 2 : 1;
            }
            currentState = GameState.GAME_OVER;
            return;
        }

        // 2. Assign Solids/Stripes if table is still open and a valid ball was pocketed
        if (player1Group == null && !pocketedThisTurn.isEmpty() && !cueBallScratched) {
            int firstPocketed = pocketedThisTurn.get(0);
            BallType assigned = getBallType(firstPocketed);
            if (assigned == BallType.SOLID || assigned == BallType.STRIPE) {
                if (currentPlayer == 1) {
                    player1Group = assigned;
                    player2Group = (assigned == BallType.SOLID) ? BallType.STRIPE : BallType.SOLID;
                } else {
                    player2Group = assigned;
                    player1Group = (assigned == BallType.SOLID) ? BallType.STRIPE : BallType.SOLID;
                }
            }
        }

        // 3. Handle Scratch / Foul
        if (cueBallScratched) {
            switchTurn();
            currentState = GameState.BALL_IN_HAND;
            return;
        }

        // 4. Keep turn if player pocketed at least one of their own group (or any on open table)
        BallType activeGroup = (currentPlayer == 1) ? player1Group : player2Group;
        boolean pocketedOwn = false;
        for (int ball : pocketedThisTurn) {
            BallType type = getBallType(ball);
            if (activeGroup == null || type == activeGroup) {
                pocketedOwn = true;
                break;
            }
        }

        if (!pocketedOwn) {
            switchTurn();
        }
        currentState = GameState.AIMING;
    }

    private boolean hasClearedAssignedGroup(int player) {
        BallType group = (player == 1) ? player1Group : player2Group;
        if (group == null) return false;
        int start = (group == BallType.SOLID) ? 1 : 9;
        int end = (group == BallType.SOLID) ? 7 : 15;
        for (int i = start; i <= end; i++) {
            if (!allPocketedBalls.contains(i)) {
                return false;
            }
        }
        return true;
    }

    private void switchTurn() {
        currentPlayer = (currentPlayer == 1) ? 2 : 1;
    }

    public static BallType getBallType(int ballNumber) {
        if (ballNumber == 0) return BallType.CUE;
        if (ballNumber == 8) return BallType.EIGHT_BALL;
        return (ballNumber >= 1 && ballNumber <= 7) ? BallType.SOLID : BallType.STRIPE;
    }

    public GameState getCurrentState() { return currentState; }
    public int getCurrentPlayer() { return currentPlayer; }
    public BallType getPlayerGroup(int player) { return (player == 1) ? player1Group : player2Group; }
    public int getWinner() { return winner; }
}
