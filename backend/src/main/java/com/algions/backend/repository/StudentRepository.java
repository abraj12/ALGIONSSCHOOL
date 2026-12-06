package com.algions.backend.repository;

import com.algions.backend.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudentRepository extends JpaRepository<Student, UUID> {

    List<Student> findBySchoolClass_IdAndActiveTrue(UUID classId);

    List<Student> findBySchoolClass_IdAndActiveTrueOrderByRollNumberAsc(UUID classId);

    long countBySchoolClass_IdAndActiveTrue(UUID classId);

    @Query("SELECT s.schoolClass.id, COUNT(s) FROM Student s WHERE s.active = true AND s.schoolClass.id IN :classIds GROUP BY s.schoolClass.id")
    List<Object[]> countActiveByClassIds(@Param("classIds") Collection<UUID> classIds);

    boolean existsBySchoolClass_IdAndRollNumber(
            UUID classId,
            String rollNumber
    );

    Optional<Student> findByQrCodeAndSchoolClass_IdAndActiveTrue(
            String qrCode,
            UUID classId
    );
}
