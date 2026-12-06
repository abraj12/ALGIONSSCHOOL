package com.algions.backend;

import com.algions.backend.entity.Attendance;
import com.algions.backend.entity.AttendanceStatus;
import com.algions.backend.entity.SchoolClass;
import com.algions.backend.entity.Student;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.AttendanceRepository;
import com.algions.backend.repository.SchoolClassRepository;
import com.algions.backend.repository.StudentRepository;
import com.algions.backend.repository.TeacherRepository;
import com.algions.backend.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class AttendanceAndSecurityTests {

    @Autowired private WebApplicationContext context;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private SchoolClassRepository schoolClassRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private AttendanceRepository attendanceRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private MockMvc mockMvc;
    private Teacher teacher;
    private SchoolClass ownedClass;
    private Student activeStudent;
    private Student inactiveStudent;
    private String token;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        teacher = teacherRepository.findByEmail("teacher@algions.edu").orElseThrow();
        ownedClass = schoolClassRepository.findByTeacher_Id(teacher.getId()).get(0);

        var students = studentRepository.findBySchoolClass_IdAndActiveTrueOrderByRollNumberAsc(ownedClass.getId());
        activeStudent = students.get(0);

        String inactiveRoll = "INACT-" + UUID.randomUUID().toString().substring(0, 6);
        inactiveStudent = new Student();
        inactiveStudent.setSchoolClass(ownedClass);
        inactiveStudent.setName("Inactive Test Student");
        inactiveStudent.setRollNumber(inactiveRoll);
        inactiveStudent.setQrCode("QR-INACT-" + UUID.randomUUID());
        inactiveStudent.setActive(false);
        inactiveStudent = studentRepository.save(inactiveStudent);

        token = jwtService.generateToken(teacher.getEmail(), teacher.getRole());
    }

    @Test
    void unauthenticatedAndInvalidTokenReturn401Not403() throws Exception {
        mockMvc.perform(get("/api/v1/classes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/classes")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void invalidUuidAndMalformedJsonReturn400Not403() throws Exception {
        mockMvc.perform(get("/api/v1/classes/not-a-uuid/roster")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"records\":[{\"studentId\":\"" + activeStudent.getId() + "\",\"status\":\"INVALID_STATUS\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void submitAttendanceRejectsInactiveStudentAndSummaryExcludesInactiveRows() throws Exception {
        // Attempting to submit attendance for an inactive student must be rejected
        String body = "{\"records\":[{\"studentId\":\"" + inactiveStudent.getId() + "\",\"status\":\"PRESENT\"}]}";
        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        // Even if an attendance row exists for an inactive student, summary/history must exclude it
        Attendance stray = new Attendance();
        stray.setStudent(inactiveStudent);
        stray.setAttendanceDate(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")));
        stray.setStatus(AttendanceStatus.PRESENT);
        stray.setRecordedBy(teacher);
        attendanceRepository.save(stray);

        long activeCount = studentRepository.countBySchoolClass_IdAndActiveTrue(ownedClass.getId());
        String validBody = "{\"records\":[{\"studentId\":\"" + activeStudent.getId() + "\",\"status\":\"PRESENT\"}]}";
        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value((int) activeCount))
                .andExpect(jsonPath("$.present").value(1));
    }

    @Test
    void qrCheckInRespectsClientDateWhenProvided() throws Exception {
        LocalDate customDate = LocalDate.now().minusDays(1);
        String body = "{\"qrCode\":\"" + activeStudent.getQrCode() + "\",\"date\":\"" + customDate + "\"}";

        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance/qr-checkin")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.date").value(customDate.toString()))
                .andExpect(jsonPath("$.summary.present").value(1));
    }

    @Test
    void teacherCannotAccessAnotherTeachersClass() throws Exception {
        String otherEmail = "other-" + UUID.randomUUID() + "@algions.edu";
        Teacher other = new Teacher();
        other.setFullName("Other Teacher");
        other.setEmail(otherEmail);
        other.setPasswordHash(passwordEncoder.encode("StrongPass1234"));
        other.setRole("TEACHER");
        other.setActive(true);
        teacherRepository.save(other);

        String otherToken = jwtService.generateToken(otherEmail, "TEACHER");

        mockMvc.perform(get("/api/v1/classes/" + ownedClass.getId() + "/roster")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void loginSupportsMixedCaseEmailRejectsBadCredentialsAndInactiveTeacher() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"  TEACHER@ALGIONS.EDU \",\"password\":\"AlgionsDemo@2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.email").value("teacher@algions.edu"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"teacher@algions.edu\",\"password\":\"WrongPassword123\"}"))
                .andExpect(status().isUnauthorized());

        String inactiveEmail = "inactive-" + UUID.randomUUID() + "@algions.edu";
        Teacher inactiveTeacher = new Teacher();
        inactiveTeacher.setFullName("Inactive Teacher");
        inactiveTeacher.setEmail(inactiveEmail);
        inactiveTeacher.setPasswordHash(passwordEncoder.encode("StrongPass1234"));
        inactiveTeacher.setRole("TEACHER");
        inactiveTeacher.setActive(false);
        teacherRepository.save(inactiveTeacher);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + inactiveEmail + "\",\"password\":\"StrongPass1234\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void manualAttendanceRejectsDuplicatesAndPersistsAcrossRosterAndHistory() throws Exception {
        LocalDate targetDate = LocalDate.now().minusDays(2);
        String duplicateBody = "{\"date\":\"" + targetDate + "\",\"records\":["
                + "{\"studentId\":\"" + activeStudent.getId() + "\",\"status\":\"PRESENT\"},"
                + "{\"studentId\":\"" + activeStudent.getId() + "\",\"status\":\"ABSENT\"}"
                + "]}";

        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateBody))
                .andExpect(status().isBadRequest());

        String validBody = "{\"date\":\"" + targetDate + "\",\"records\":["
                + "{\"studentId\":\"" + activeStudent.getId() + "\",\"status\":\"LATE\"}"
                + "]}";

        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.late").value(1));

        mockMvc.perform(get("/api/v1/classes/" + ownedClass.getId() + "/roster")
                        .param("date", targetDate.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("LATE"));

        mockMvc.perform(get("/api/v1/classes/" + ownedClass.getId() + "/attendance/history")
                        .param("days", "7")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.date == '" + targetDate + "')].late").value(1));
    }

    @Test
    void qrCheckInRejectsUnknownAndInactiveAndPreventsDuplicates() throws Exception {
        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance/qr-checkin")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qrCode\":\"UNKNOWN-CODE\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance/qr-checkin")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qrCode\":\"" + inactiveStudent.getQrCode() + "\"}"))
                .andExpect(status().isNotFound());

        LocalDate scanDate = LocalDate.now().minusDays(3);
        String body = "{\"qrCode\":\"" + activeStudent.getQrCode() + "\",\"date\":\"" + scanDate + "\"}";

        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance/qr-checkin")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyMarked").value(false));

        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance/qr-checkin")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyMarked").value(true))
                .andExpect(jsonPath("$.summary.present").value(1));

        // Whitespace-padded QR payload trims cleanly to match student
        LocalDate trimDate = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(4);
        String paddedBody = "{\"qrCode\":\"  " + activeStudent.getQrCode() + "  \",\"date\":\"" + trimDate + "\"}";
        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance/qr-checkin")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paddedBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyMarked").value(false))
                .andExpect(jsonPath("$.summary.present").value(1));

        // Unsupported HTTP method returns 405 JSON instead of 500
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/classes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isMethodNotAllowed());
    }
}
