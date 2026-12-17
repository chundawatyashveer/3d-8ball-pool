package com.pool8.network;

import com.google.gson.Gson;
import com.pool8.models.ShotData;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import java.net.URI;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Lightweight WebSocket client for 2-player Room Code matchmaking and turn-based shot syncing.
 * Syncs only shot direction + power on strike, and final (x, y, z) ball coordinates after settling.
 */
public class MultiplayerSyncService {

    // TODO: Replace with your deployed WebSocket relay server URL (or Firebase Realtime DB REST/SDK endpoint)
    private static final String SERVER_URL = "wss://your-pool-relay-server.example.com/ws";

    private final Gson gson = new Gson();
    private WebSocketClient client;
    private String currentRoomCode;
    private Consumer<ShotData> onShotReceived;

    /**
     * Generates a 6-digit room code and connects as Host (Player 1).
     */
    public String createRoom(Consumer<ShotData> onShotReceived) {
        this.currentRoomCode = String.format("%06d", new Random().nextInt(1_000_000));
        this.onShotReceived = onShotReceived;
        connectToRoom(currentRoomCode, "CREATE");
        return currentRoomCode;
    }

    /**
     * Joins an existing 6-digit room as Guest (Player 2).
     */
    public void joinRoom(String roomCode, Consumer<ShotData> onShotReceived) {
        this.currentRoomCode = roomCode;
        this.onShotReceived = onShotReceived;
        connectToRoom(roomCode, "JOIN");
    }

    private void connectToRoom(String roomCode, String action) {
        try {
            URI uri = new URI(SERVER_URL + "?room=" + roomCode + "&action=" + action);
            client = new WebSocketClient(uri) {
                @Override
                public void onOpen(ServerHandshake handshakedata) {
                    System.out.println("Connected to room: " + roomCode);
                }

                @Override
                public void onMessage(String message) {
                    ShotData shot = gson.fromJson(message, ShotData.class);
                    if (onShotReceived != null && shot != null) {
                        onShotReceived.accept(shot);
                    }
                }

                @Override
                public void onClose(int code, String reason, boolean remote) {
                    System.out.println("Disconnected from room: " + reason);
                }

                @Override
                public void onError(Exception ex) {
                    System.err.println("WebSocket error: " + ex.getMessage());
                }
            };
            client.connect();
        } catch (Exception e) {
            throw new RuntimeException("Failed to connect to multiplayer server", e);
        }
    }

    /**
     * Broadcasts shot vector + power, or final settled ball positions.
     */
    public void sendShotSync(ShotData shotData) {
        if (client != null && client.isOpen()) {
            client.send(gson.toJson(shotData));
        }
    }

    public String getCurrentRoomCode() {
        return currentRoomCode;
    }
}
