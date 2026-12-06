package com.algions.backend.service;

import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.TeacherRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Shared active-teacher resolver keyed from the JWT principal or committed
 * event teacher ID.
 */
@Service
public class TeacherLookupService {

    private final TeacherRepository teacherRepository;

    public TeacherLookupService(TeacherRepository teacherRepository) {
        this.teacherRepository = teacherRepository;
    }

    public Teacher requireActiveTeacherByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Teacher account not found or inactive");
        }
        return teacherRepository.findByEmailIgnoreCase(email.trim())
                .filter(Teacher::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Teacher account not found or inactive"
                ));
    }

    public Teacher requireActiveTeacherById(UUID teacherId) {
        if (teacherId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Teacher account not found or inactive");
        }
        return teacherRepository.findById(teacherId)
                .filter(Teacher::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Teacher account not found or inactive"
                ));
    }
}
