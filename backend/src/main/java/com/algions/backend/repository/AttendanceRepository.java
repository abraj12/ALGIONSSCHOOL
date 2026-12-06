package com.algions.backend.repository;

import com.algions.backend.entity.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRepository extends JpaRepository<Attendance, UUID> {

    List<Attendance> findByStudent_SchoolClass_IdAndStudent_ActiveTrueAndAttendanceDate(
        UUID classId, LocalDate date
    );

    List<Attendance> findByStudent_SchoolClass_IdAndStudent_ActiveTrueAndAttendanceDateBetween(
        UUID classId, LocalDate start, LocalDate end
    );

    Optional<Attendance> findByStudent_IdAndAttendanceDate(
        UUID studentId, LocalDate date
    );
}
