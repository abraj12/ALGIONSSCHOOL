package com.algions.backend.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_preferences")
public class NotificationPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false, unique = true)
    private Teacher teacher;

    @Column(nullable = false)
    private boolean pushEnabled = true;

    @Column(nullable = false)
    private boolean announcementsEnabled = true;

    @Column(nullable = false)
    private boolean attendanceEnabled = true;

    @Column(nullable = false)
    private boolean remindersEnabled = true;

    @Column(nullable = false)
    private Instant updatedAt;

    public NotificationPreference() {
    }

    @PrePersist
    @PreUpdate
    protected void touch() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Teacher getTeacher() {
        return teacher;
    }

    public void setTeacher(Teacher teacher) {
        this.teacher = teacher;
    }

    public boolean isPushEnabled() {
        return pushEnabled;
    }

    public void setPushEnabled(boolean pushEnabled) {
        this.pushEnabled = pushEnabled;
    }

    public boolean isAnnouncementsEnabled() {
        return announcementsEnabled;
    }

    public void setAnnouncementsEnabled(boolean announcementsEnabled) {
        this.announcementsEnabled = announcementsEnabled;
    }

    public boolean isAttendanceEnabled() {
        return attendanceEnabled;
    }

    public void setAttendanceEnabled(boolean attendanceEnabled) {
        this.attendanceEnabled = attendanceEnabled;
    }

    public boolean isRemindersEnabled() {
        return remindersEnabled;
    }

    public void setRemindersEnabled(boolean remindersEnabled) {
        this.remindersEnabled = remindersEnabled;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
