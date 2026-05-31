package com.wokejanta.backend.controller;

import com.wokejanta.backend.data.SearchResult;
import com.wokejanta.backend.service.YouTubeTranscriptService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.GeneralSecurityException;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "http://localhost:3000")
@Slf4j
public class SearchController {

    @Autowired
    private YouTubeTranscriptService youTubeTranscriptService;

    @GetMapping("/search")
    public SearchResult search(@RequestParam String q) throws GeneralSecurityException, IOException {
        log.info("Search request received");

        if (q.trim().isEmpty()) {
            throw new IllegalArgumentException("Input cannot be empty");
        }

        String youtubeRegex = "^(https?://)?(www\\.)?(youtube\\.com|youtu\\.be)/.+";
        if (!q.matches(youtubeRegex)) {
            throw new IllegalArgumentException("Invalid YouTube URL");
        }

        String videoId = extractVideoId(q);
        if (videoId.isEmpty() || videoId.length() != 11 || !videoId.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid YouTube video ID");
        }

        String transcript = youTubeTranscriptService.getVideoTranscript(videoId);

        SearchResult result = new SearchResult();
        result.setId(1);
        result.setTitle("AI Discovers Cure for " + q);
        result.setSummary("Dummy summary for " + q + ". This is a test response from the backend.");
        result.setTranscript(transcript);
        result.setFake(true);
        return result;
    }

    private String extractVideoId(String url) {
        try {
            URI uri = new URI(url);
            String host = uri.getHost() != null ? uri.getHost() : "";

            if (host.contains("youtu.be")) {
                String path = uri.getPath();
                return (path != null && path.length() > 1) ? path.substring(1) : "";
            }

            String path = uri.getPath() != null ? uri.getPath() : "";
            String[] segments = path.split("/");
            for (int i = 0; i < segments.length - 1; i++) {
                if (segments[i].equals("shorts") || segments[i].equals("embed")) {
                    return segments[i + 1];
                }
            }

            String query = uri.getQuery();
            if (query != null) {
                for (String param : query.split("&")) {
                    if (param.startsWith("v=")) {
                        return param.substring(2);
                    }
                }
            }
        } catch (URISyntaxException e) {
            // URL was already validated above; this path is not reachable
        }
        return "";
    }
}
