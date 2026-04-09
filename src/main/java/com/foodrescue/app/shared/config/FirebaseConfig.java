package com.foodrescue.app.shared.config;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "firebase.project-id")
public class FirebaseConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    @Bean
    public FirebaseApp firebaseApp(
        @Value("${firebase.project-id}") String projectId,
        @Value("${firebase.credentials-json:}") String credentialsJson,
        @Value("${firebase.credentials-file:}") String credentialsFile
    ) throws IOException {
        if (!FirebaseApp.getApps().isEmpty()) {
            return FirebaseApp.getInstance();
        }

        GoogleCredentials credentials;

        if (credentialsJson != null && !credentialsJson.isBlank()) {
            log.info("Initializing Firebase with credentials JSON for project: {}", projectId);
            InputStream stream = new ByteArrayInputStream(credentialsJson.getBytes(StandardCharsets.UTF_8));
            credentials = GoogleCredentials.fromStream(stream);
        } else if (credentialsFile != null && !credentialsFile.isBlank()) {
            log.info("Initializing Firebase with credentials file for project: {}", projectId);
            InputStream stream = Files.newInputStream(Path.of(credentialsFile));
            credentials = GoogleCredentials.fromStream(stream);
        } else {
            log.info("Initializing Firebase in token-verification-only mode for project: {}", projectId);
            credentials = GoogleCredentials.create(new AccessToken("", new Date()));
        }

        FirebaseOptions options = FirebaseOptions.builder()
            .setProjectId(projectId)
            .setCredentials(credentials)
            .build();

        return FirebaseApp.initializeApp(options);
    }

    @Bean
    public FirebaseAuth firebaseAuth(FirebaseApp firebaseApp) {
        return FirebaseAuth.getInstance(firebaseApp);
    }
}
