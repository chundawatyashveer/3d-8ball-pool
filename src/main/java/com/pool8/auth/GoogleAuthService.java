package com.pool8.auth;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.oauth2.Oauth2;
import com.google.api.services.oauth2.model.Userinfo;
import com.pool8.models.PlayerProfile;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.List;

/**
 * Handles Google OAuth 2.0 Desktop Flow with a local HTTP callback server.
 * Retrieves the player's Gmail profile (UID, Name, Email).
 */
public class GoogleAuthService {

    // TODO: Replace with your Google Cloud Console OAuth 2.0 Desktop Client JSON
    // Or load from src/main/resources/client_secret.json
    private static final String CLIENT_SECRETS_JSON = """
            {
              "installed": {
                "client_id": "YOUR_GOOGLE_CLIENT_ID.apps.googleusercontent.com",
                "project_id": "your-project-id",
                "auth_uri": "https://accounts.google.com/o/oauth2/auth",
                "token_uri": "https://oauth2.googleapis.com/token",
                "client_secret": "YOUR_GOOGLE_CLIENT_SECRET",
                "redirect_uris": ["http://localhost"]
              }
            }
            """;

    private static final List<String> SCOPES = List.of(
            "https://www.googleapis.com/auth/userinfo.profile",
            "https://www.googleapis.com/auth/userinfo.email"
    );

    public PlayerProfile signInWithGoogle() throws Exception {
        var httpTransport = GoogleNetHttpTransport.newTrustedTransport();
        var jsonFactory = GsonFactory.getDefaultInstance();

        GoogleClientSecrets clientSecrets = GoogleClientSecrets.load(
                jsonFactory, new InputStreamReader(
                        new java.io.ByteArrayInputStream(CLIENT_SECRETS_JSON.getBytes())
                )
        );

        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                httpTransport, jsonFactory, clientSecrets, SCOPES)
                .setAccessType("offline")
                .build();

        // Starts a local HTTP callback server on an available port
        LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(8888).build();
        Credential credential = new AuthorizationCodeInstalledApp(flow, receiver).authorize("user");

        Oauth2 oauth2 = new Oauth2.Builder(httpTransport, jsonFactory, credential)
                .setApplicationName("3D-8Ball-Pool")
                .build();

        Userinfo userInfo = oauth2.userinfo().get().execute();

        // TODO: Fetch wins/losses from your backend or Firebase Realtime Database using userInfo.getId()
        return new PlayerProfile(
                userInfo.getId(),
                userInfo.getName(),
                userInfo.getEmail(),
                0,
                0
        );
    }
}
