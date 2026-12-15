package hei.school;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import hei.school.application.StudentService;
import hei.school.application.TranscriptService;
import hei.school.domain.StandardPenaltyPolicy;
import hei.school.infrastructure.JdbcStudentRepository;

class StudentControllerTest {

    private StubJdbc jdbc;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        jdbc = new StubJdbc();
        JdbcTemplate jdbcTemplate = StubJdbc.template(jdbc);
        JdbcStudentRepository studentRepository = new JdbcStudentRepository(jdbcTemplate);
        StudentController controller = new StudentController();
        ReflectionTestUtils.setField(controller, "studentService", new StudentService(studentRepository));
        ReflectionTestUtils.setField(controller, "transcriptService",
                new TranscriptService(studentRepository, new StandardPenaltyPolicy()));
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build();
    }

    private void stubStudent() {
        jdbc.on("FROM student WHERE id = ?", List.of(StubJdbc.row(
                "id", 1L, "reference", "ETU-001", "full_name", "Alice Rakoto",
                "email", "alice@etu.kilasy.test", "phone", "+261 34 00 000 01", "cohort", "L3")));
    }

    @Test
    void listMapsEveryColumn() throws Exception {
        jdbc.on("FROM student ORDER BY", List.of(StubJdbc.row(
                "id", 1L, "reference", "ETU-001", "full_name", "Alice Rakoto",
                "email", "alice@etu.kilasy.test", "phone", "+261 34 00 000 01", "cohort", "L3")));

        mvc.perform(get("/students"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].reference").value("ETU-001"))
                .andExpect(jsonPath("$[0].full_name").value("Alice Rakoto"))
                .andExpect(jsonPath("$[0].email").value("alice@etu.kilasy.test"))
                .andExpect(jsonPath("$[0].phone").value("+261 34 00 000 01"))
                .andExpect(jsonPath("$[0].cohort").value("L3"));
    }

    @Test
    void transcriptRejectsUnknownStudent() throws Exception {
        mvc.perform(get("/students/404/transcript"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Étudiant introuvable"));
    }

    @Test
    void transcriptWithoutExercisesHasEmptyLinesAndNullAverage() throws Exception {
        stubStudent();

        mvc.perform(get("/students/1/transcript"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference").value("ETU-001"))
                .andExpect(jsonPath("$.student").value("Alice Rakoto"))
                .andExpect(jsonPath("$.email").value("alice@etu.kilasy.test"))
                .andExpect(jsonPath("$.cohort").value("L3"))
                .andExpect(jsonPath("$.exercises").isEmpty())
                .andExpect(jsonPath("$.average").value(nullValue()));
    }

    @Test
    void transcriptPinsEveryStatus() throws Exception {
        stubStudent();
        jdbc.on("LEFT JOIN submission s", List.of(
                StubJdbc.row("title", "Non rendu", "deadline", StubJdbc.date("2020-01-01"),
                        "duration_minutes", null, "max_points", new BigDecimal("20"),
                        "submission_id", null),
                StubJdbc.row("title", "À rendre", "deadline", StubJdbc.date("2099-01-01"),
                        "duration_minutes", null, "max_points", new BigDecimal("20"),
                        "submission_id", null),
                StubJdbc.row("title", "En attente", "deadline", StubJdbc.date("2099-01-01"),
                        "duration_minutes", null, "max_points", new BigDecimal("20"),
                        "submission_id", 5L, "submitted_at", StubJdbc.timestamp("2099-01-02 09:00:00"),
                        "raw_points", null, "feedback", null)));

        mvc.perform(get("/students/1/transcript"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercises[0].status").value("NON RENDU"))
                .andExpect(jsonPath("$.exercises[0].grade").value(nullValue()))
                .andExpect(jsonPath("$.exercises[0].submittedAt").doesNotExist())
                .andExpect(jsonPath("$.exercises[1].status").value("À RENDRE"))
                .andExpect(jsonPath("$.exercises[1].grade").value(nullValue()))
                .andExpect(jsonPath("$.exercises[2].status").value("EN ATTENTE DE CORRECTION"))
                .andExpect(jsonPath("$.exercises[2].grade").value(nullValue()))
                .andExpect(jsonPath("$.exercises[2].late").value(true))
                .andExpect(jsonPath("$.exercises[2].submittedAt").exists())
                .andExpect(jsonPath("$.average").value(nullValue()));
    }

    @Test
    void transcriptComputesPenalizedGradeAndAverage() throws Exception {
        stubStudent();
        jdbc.on("LEFT JOIN submission s", List.of(
                StubJdbc.row("title", "Corrigé", "deadline", StubJdbc.date("2020-01-01"),
                        "duration_minutes", null, "max_points", new BigDecimal("20"),
                        "submission_id", 5L, "submitted_at", StubJdbc.timestamp("2020-01-02 10:00:00"),
                        "raw_points", new BigDecimal("15"), "feedback", "Bien"),
                StubJdbc.row("title", "Corrigé sans retard", "deadline", StubJdbc.date("2099-01-01"),
                        "duration_minutes", null, "max_points", new BigDecimal("20"),
                        "submission_id", 6L, "submitted_at", StubJdbc.timestamp("2099-01-01 10:00:00"),
                        "raw_points", new BigDecimal("7.5"), "feedback", null)));

        mvc.perform(get("/students/1/transcript"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercises[0].status").value("CORRIGÉ"))
                .andExpect(jsonPath("$.exercises[0].late").value(true))
                .andExpect(jsonPath("$.exercises[0].grade").value(13.5))
                .andExpect(jsonPath("$.exercises[0].feedback").value("Bien"))
                .andExpect(jsonPath("$.exercises[1].late").value(false))
                .andExpect(jsonPath("$.exercises[1].grade").value(7.5))
                .andExpect(jsonPath("$.average").value(10.5));
    }

    @Test
    void transcriptAddsDurationAndTimeUsedOnlyForTimedExercises() throws Exception {
        stubStudent();
        jdbc.on("LEFT JOIN submission s", List.of(
                StubJdbc.row("title", "Minuté", "deadline", null, "duration_minutes", 30,
                        "max_points", new BigDecimal("20"), "submission_id", 5L,
                        "submitted_at", StubJdbc.timestamp("2026-01-01 10:20:00"),
                        "started_at", StubJdbc.timestamp("2026-01-01 10:00:00"),
                        "raw_points", null, "feedback", null),
                StubJdbc.row("title", "Sans durée", "deadline", StubJdbc.date("2099-01-01"),
                        "duration_minutes", null, "max_points", new BigDecimal("20"),
                        "submission_id", null)));

        mvc.perform(get("/students/1/transcript"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercises[0].durationMinutes").value(30))
                .andExpect(jsonPath("$.exercises[0].timeUsedMinutes").value(20))
                .andExpect(jsonPath("$.exercises[0].late").value(false))
                .andExpect(jsonPath("$.exercises[1].durationMinutes").doesNotExist())
                .andExpect(jsonPath("$.exercises[1].timeUsedMinutes").doesNotExist());
    }

    @Test
    void transcriptMarksLateOnTheDayAfterTheDeadline() throws Exception {
        stubStudent();
        Map<String, Object> row = StubJdbc.row("title", "Bord", "deadline", StubJdbc.date("2020-01-01"),
                "duration_minutes", null, "max_points", new BigDecimal("20"), "submission_id", 5L,
                "submitted_at", StubJdbc.timestamp("2020-01-01 23:59:00"), "raw_points", new BigDecimal("10"),
                "feedback", null);
        jdbc.on("LEFT JOIN submission s", List.of(row));

        mvc.perform(get("/students/1/transcript"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercises[0].late").value(false))
                .andExpect(jsonPath("$.exercises[0].grade").value(10.0));
    }
}
