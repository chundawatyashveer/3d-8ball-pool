package com.pool8.models;

/**
 * Stores authenticated player profile data retrieved via Google OAuth 2.0.
 */
public class PlayerProfile {
    private final String uid;
    private final String name;
    private final String email;
    private int wins;
    private int losses;

    public PlayerProfile(String uid, String name, String email, int wins, int losses) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.wins = wins;
        this.losses = losses;
    }

    public String getUid() { return uid; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public int getWins() { return wins; }
    public int getLosses() { return losses; }

    public void incrementWins() { this.wins++; }
    public void incrementLosses() { this.losses++; }
}
