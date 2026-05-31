package com.wokejanta.backend.service;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.jackson2.JacksonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.youtube.YouTube;
import com.google.api.services.youtube.model.Caption;
import com.google.api.services.youtube.model.CaptionListResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Collections;
import java.util.List;

@Service
public class YouTubeTranscriptService {

    private static final String APPLICATION_NAME = "YouTube Transcript Fetcher";
    private static final JsonFactory JSON_FACTORY = JacksonFactory.getDefaultInstance();
    private static final List<String> SCOPES = Collections.singletonList("https://www.googleapis.com/auth/youtube.force-ssl");

    @Value("${youtube.client-secret-path:client_secret.json}")
    private String clientSecretPath;

    @Value("${youtube.tokens-dir-path:tokens}")
    private String tokensDirPath;

    private YouTube youtubeService;

    private synchronized YouTube getYoutubeService() throws GeneralSecurityException, IOException {
        if (youtubeService == null) {
            final NetHttpTransport httpTransport = GoogleNetHttpTransport.newTrustedTransport();
            youtubeService = new YouTube.Builder(httpTransport, JSON_FACTORY, getCredentials(httpTransport))
                    .setApplicationName(APPLICATION_NAME)
                    .build();
        }
        return youtubeService;
    }

    public String getVideoTranscript(String videoId) throws IOException, GeneralSecurityException {
        YouTube service = getYoutubeService();

        YouTube.Captions.List request = service.captions()
                .list(Collections.singletonList("snippet"), videoId);

        CaptionListResponse response = request.execute();
        List<Caption> captions = response.getItems();

        if (captions == null || captions.isEmpty()) {
            return "No captions found for this video.";
        }

        Caption caption = captions.get(0);
        String captionId = caption.getId();

        YouTube.Captions.Download downloadRequest = service.captions().download(captionId);
        downloadRequest.getMediaHttpDownloader().setDirectDownloadEnabled(true);

        try (InputStream inputStream = downloadRequest.executeMediaAsInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private Credential getCredentials(final NetHttpTransport httpTransport) throws IOException {
        File clientSecretsFile = new File(clientSecretPath);
        GoogleClientSecrets clientSecrets;
        try (FileReader reader = new FileReader(clientSecretsFile, StandardCharsets.UTF_8)) {
            clientSecrets = GoogleClientSecrets.load(JSON_FACTORY, reader);
        }

        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                httpTransport, JSON_FACTORY, clientSecrets, SCOPES)
                .setDataStoreFactory(new FileDataStoreFactory(new File(tokensDirPath)))
                .setAccessType("offline")
                .build();

        LocalServerReceiver receiver = new LocalServerReceiver.Builder()
                .setPort(8888)
                .setCallbackPath("/oauth2callback")
                .build();

        return new AuthorizationCodeInstalledApp(flow, receiver).authorize("user");
    }
}
