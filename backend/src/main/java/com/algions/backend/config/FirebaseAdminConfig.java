package com.algions.backend.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;

@Configuration
@EnableConfigurationProperties(FirebaseProperties.class)
public class FirebaseAdminConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseAdminConfig.class);
    private static final String APP_NAME = "algions-school";

    @Bean
    @ConditionalOnProperty(prefix = "app.firebase", name = "enabled", havingValue = "true")
    public synchronized FirebaseApp firebaseApp(FirebaseProperties properties) {
        String encoded = properties.getServiceAccountJsonBase64();
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalStateException(
                    "FIREBASE_SERVICE_ACCOUNT_JSON_BASE64 must be configured when FIREBASE_ENABLED=true.");
        }

        for (FirebaseApp existing : FirebaseApp.getApps()) {
            if (APP_NAME.equals(existing.getName())) {
                return existing;
            }
        }

        byte[] jsonBytes;
        try {
            String normalized = encoded.replaceAll("\\s+", "");
            jsonBytes = Base64.getDecoder().decode(normalized);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "FIREBASE_SERVICE_ACCOUNT_JSON_BASE64 is not valid Base64.", ex);
        }

        try (ByteArrayInputStream stream = new ByteArrayInputStream(jsonBytes)) {
            GoogleCredentials credentials = GoogleCredentials.fromStream(stream);
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(credentials)
                    .build();
            FirebaseApp app = FirebaseApp.initializeApp(options, APP_NAME);
            log.info("FirebaseApp initialized for ALGIONS push showcase.");
            return app;
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Failed to initialize Firebase Admin credentials from FIREBASE_SERVICE_ACCOUNT_JSON_BASE64.",
                    ex);
        }
    }

    @Bean
    @ConditionalOnBean(FirebaseApp.class)
    public FirebaseMessaging firebaseMessaging(FirebaseApp firebaseApp) {
        return FirebaseMessaging.getInstance(firebaseApp);
    }
}
