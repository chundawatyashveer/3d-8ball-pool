package com.pool8.models;

import java.util.Map;

/**
 * Network payload for syncing shots and final settled ball coordinates.
 */
public class ShotData {
    public String playerId;
    public float dirX;
    public float dirY;
    public float dirZ;
    public float power;

    // Populated after all balls settle to prevent physics desync between clients
    public Map<Integer, float[]> finalBallPositions;

    public ShotData() {}

    public ShotData(String playerId, float dirX, float dirY, float dirZ, float power) {
        this.playerId = playerId;
        this.dirX = dirX;
        this.dirY = dirY;
        this.dirZ = dirZ;
        this.power = power;
    }
}
