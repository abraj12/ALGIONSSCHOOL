package com.algions.backend.service;

import com.algions.backend.dto.classes.ClassResponse;
import com.algions.backend.dto.classes.ScheduleSlotResponse;
import com.algions.backend.entity.ClassSchedule;
import com.algions.backend.entity.SchoolClass;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.ClassScheduleRepository;
import com.algions.backend.repository.SchoolClassRepository;
import com.algions.backend.repository.StudentRepository;
import com.algions.backend.repository.TeacherRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ClassService {

    private final SchoolClassRepository schoolClassRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final ClassScheduleRepository classScheduleRepository;

    public ClassService(
            SchoolClassRepository schoolClassRepository,
            StudentRepository studentRepository,
            TeacherRepository teacherRepository,
            ClassScheduleRepository classScheduleRepository) {

        this.schoolClassRepository = schoolClassRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.classScheduleRepository = classScheduleRepository;
    }

    @Transactional(readOnly = true)
    public List<ClassResponse> getTeacherClasses(String email) {

        Teacher teacher = teacherRepository.findByEmailIgnoreCase(email)
                .filter(Teacher::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Teacher account not found or inactive"
                ));

        List<SchoolClass> classes = schoolClassRepository.findByTeacher_Id(teacher.getId());
        if (classes.isEmpty()) {
            return List.of();
        }

        List<UUID> classIds = classes.stream().map(SchoolClass::getId).toList();
        Map<UUID, Long> countsByClass = studentRepository.countActiveByClassIds(classIds)
                .stream()
                .collect(Collectors.toMap(row -> (UUID) row[0], row -> (Long) row[1]));
        Map<UUID, List<ClassSchedule>> schedulesByClass = classScheduleRepository
                .findBySchoolClass_IdInOrderByDayOfWeekAscStartTimeAsc(classIds)
                .stream()
                .collect(Collectors.groupingBy(s -> s.getSchoolClass().getId()));

        return classes.stream()
                .sorted(Comparator
                        .comparing(SchoolClass::getGrade, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(SchoolClass::getSection, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(SchoolClass::getSubject, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(SchoolClass::getId))
                .map(schoolClass -> new ClassResponse(
                        schoolClass.getId(),
                        schoolClass.getGrade(),
                        schoolClass.getSection(),
                        schoolClass.getSubject(),
                        schoolClass.getRoom(),
                        countsByClass.getOrDefault(schoolClass.getId(), 0L),
                        schedulesByClass.getOrDefault(schoolClass.getId(), List.of())
                                .stream()
                                .map(slot -> new ScheduleSlotResponse(
                                        slot.getDayOfWeek().name(),
                                        slot.getStartTime().toString(),
                                        slot.getEndTime().toString()
                                ))
                                .toList()
                ))
                .toList();
    }
}
