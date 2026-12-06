package com.algions.backend;

import com.algions.backend.repository.SchoolClassRepository;
import com.algions.backend.repository.StudentRepository;
import com.algions.backend.repository.TeacherRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "SPRING_DATASOURCE_URL=jdbc:h2:mem:algions_prod_sim",
        "APP_DEMO_DATA_ENABLED=false",
        "BOOTSTRAP_TEACHER_EMAIL=principal@algions.edu",
        "BOOTSTRAP_TEACHER_PASSWORD=ProdStrongPass2026!",
        "BOOTSTRAP_TEACHER_NAME=Principal Teacher"
})
class DeploymentConfigTests {

    @Autowired private WebApplicationContext context;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private SchoolClassRepository schoolClassRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private Environment environment;

    @Test
    void demoSeedingDisabledWhenAppDemoDataEnabledIsFalse() {
        assertEquals("false", environment.getProperty("app.demo-data.enabled"));
        assertEquals(0L, schoolClassRepository.count());
        assertEquals(0L, studentRepository.count());
        assertTrue(teacherRepository.existsByEmail("principal@algions.edu"));
        assertFalse(teacherRepository.existsByEmail("teacher@algions.edu"));
    }

    @Test
    void datasourceEnvVarOverridesAndPostgresClassesResolveCleanly() throws ClassNotFoundException {
        assertEquals("jdbc:h2:mem:algions_prod_sim", environment.getProperty("spring.datasource.url"));
        Class.forName("org.postgresql.Driver");
        Class.forName("org.hibernate.dialect.PostgreSQLDialect");
    }

    @Test
    void healthEndpointIsPublicAndExposesNoSensitiveInfo() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.application").value("Algions AI Labs Pvt Ltd School Backend"))
                .andExpect(content().string(not(containsStringIgnoringCase("password"))))
                .andExpect(content().string(not(containsStringIgnoringCase("secret"))))
                .andExpect(content().string(not(containsStringIgnoringCase("jdbc:"))));
    }
}
