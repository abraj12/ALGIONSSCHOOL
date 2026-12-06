package com.algions.backend.service;

import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.TeacherRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

@Configuration
public class TeacherBootstrap {

    @Value("${app.demo-data.enabled:true}")
    private boolean demoDataEnabled;

    // Synthetic demo fallback is only used when app.demo-data.enabled=true (local dev).
    // In production (APP_DEMO_DATA_ENABLED=false), explicit env vars are required.
    @Value("${BOOTSTRAP_TEACHER_EMAIL:}")
    private String bootstrapEmail;

    @Value("${BOOTSTRAP_TEACHER_PASSWORD:}")
    private String bootstrapPassword;

    @Value("${BOOTSTRAP_TEACHER_NAME:}")
    private String bootstrapName;

    @Bean
    @Order(1)
    CommandLineRunner createInitialTeacher(
            TeacherRepository teacherRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {
            String email = resolveSetting(bootstrapEmail, "teacher@algions.edu");
            String password = resolveSetting(bootstrapPassword, "AlgionsDemo@2026");
            String name = resolveSetting(bootstrapName, "Demo Teacher");

            if (email == null || password == null || name == null
                    || email.isBlank() || password.isBlank() || name.isBlank()) {
                System.out.println(
                    "Teacher bootstrap skipped: credentials not configured."
                );
                return;
            }

            email = email.trim().toLowerCase(Locale.ROOT);

            if (teacherRepository.existsByEmailIgnoreCase(email)) {
                System.out.println("Initial teacher already exists.");
                return;
            }

            if (password.length() < 12) {
                throw new IllegalStateException(
                    "Initial teacher password must contain at least 12 characters."
                );
            }

            Teacher teacher = new Teacher();
            teacher.setFullName(name.trim());
            teacher.setEmail(email);
            teacher.setPasswordHash(passwordEncoder.encode(password));
            teacher.setRole("TEACHER");
            teacher.setActive(true);

            teacherRepository.save(teacher);

            System.out.println("Initial teacher account created successfully.");
        };
    }

    private String resolveSetting(String configured, String localDemoDefault) {
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        return demoDataEnabled ? localDemoDefault : null;
    }
}

