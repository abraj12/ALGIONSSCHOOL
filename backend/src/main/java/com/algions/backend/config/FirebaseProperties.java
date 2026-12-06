package com.algions.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.firebase")
public class FirebaseProperties {

    private boolean enabled = false;
    private String serviceAccountJsonBase64 = "";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getServiceAccountJsonBase64() {
        return serviceAccountJsonBase64;
    }

    public void setServiceAccountJsonBase64(String serviceAccountJsonBase64) {
        this.serviceAccountJsonBase64 = serviceAccountJsonBase64;
    }
}
