package com.algions.backend.repository;

import com.algions.backend.entity.ClassSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ClassScheduleRepository extends JpaRepository<ClassSchedule, UUID> {

    List<ClassSchedule> findBySchoolClass_IdOrderByDayOfWeekAscStartTimeAsc(UUID classId);

    List<ClassSchedule> findBySchoolClass_IdInOrderByDayOfWeekAscStartTimeAsc(Collection<UUID> classIds);
}
