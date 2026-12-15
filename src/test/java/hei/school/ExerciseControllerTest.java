package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import hei.school.service.ExerciseService;
import hei.school.infrastructure.JdbcExerciseRepository;
import hei.school.infrastructure.JdbcStudentRepository;
import hei.school.web.ApiExceptionHandler;
import hei.school.web.ExerciseController;

class ExerciseControllerTest {

    private StubJdbc jdbc;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        jdbc = new StubJdbc();
        JdbcTemplate jdbcTemplate = StubJdbc.template(jdbc);
        Clock clock = Clock.systemDefaultZone();
        ExerciseController controller = new ExerciseController(new ExerciseService(
                new JdbcExerciseRepository(jdbcTemplate), new JdbcStudentRepository(jdbcTemplate), clock), clock);
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build();
    }

    // --- POST /exercises ---

    @Test
    void createRejectsBlankTitle() throws Exception {
        mvc.perform(post("/exercises").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  \",\"deadline\":\"2099-03-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Le titre est obligatoire"));
    }

    @Test
    void createRejectsMissingDeadlineAndDuration() throws Exception {
        mvc.perform(post("/exercises").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Tri\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("Il faut une échéance (format AAAA-MM-JJ), une durée en minutes, ou les deux"));
    }

    @Test
    void createRejectsMalformedDeadline() throws Exception {
        mvc.perform(post("/exercises").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Tri\",\"deadline\":\"2099-13-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("L'échéance doit être au format AAAA-MM-JJ"));
    }

    @Test
    void createRejectsPastDeadline() throws Exception {
        mvc.perform(post("/exercises").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Tri\",\"deadline\":\"2020-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("L'échéance doit être dans le futur"));
    }

    @Test
    void createRejectsNonPositiveDuration() throws Exception {
        mvc.perform(post("/exercises").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Tri\",\"durationMinutes\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La durée doit être positive"));
    }

    @Test
    void createRejectsNonPositiveScale() throws Exception {
        mvc.perform(post("/exercises").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Tri\",\"deadline\":\"2099-03-01\",\"maxPoints\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Le barème doit être positif"));
    }

    @Test
    void createReturnsCreatedExerciseWithDefaultScale() throws Exception {
        jdbc.on("RETURNING id", 5L);

        mvc.perform(post("/exercises").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Tri\",\"deadline\":\"2099-03-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Tri"))
                .andExpect(jsonPath("$.maxPoints").value(20.0))
                .andExpect(jsonPath("$.deadline").value("2099-03-01"))
                .andExpect(jsonPath("$.durationMinutes").value(nullValue()));

        assertThat(jdbc.updates).hasSize(1);
    }

    @Test
    void createKeepsCustomScaleAndDuration() throws Exception {
        jdbc.on("RETURNING id", 6L);

        mvc.perform(post("/exercises").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Pile\",\"maxPoints\":40,\"durationMinutes\":60,\"teacherId\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.maxPoints").value(40.0))
                .andExpect(jsonPath("$.durationMinutes").value(60))
                .andExpect(jsonPath("$.deadline").value(nullValue()));
    }

    // --- GET /exercises ---

    @Test
    void listMapsEveryColumn() throws Exception {
        jdbc.on("FROM exercise ORDER BY", List.of(StubJdbc.resultSet(
                "id", 7L, "teacher_id", 2L, "title", "Tri", "description", "Description",
                "max_points", 20.0, "deadline", StubJdbc.date("2099-01-01"), "duration_minutes", 30)));

        mvc.perform(get("/exercises"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].teacherId").value(2))
                .andExpect(jsonPath("$[0].title").value("Tri"))
                .andExpect(jsonPath("$[0].description").value("Description"))
                .andExpect(jsonPath("$[0].maxPoints").value(20.0))
                .andExpect(jsonPath("$[0].deadline").value("2099-01-01"))
                .andExpect(jsonPath("$[0].durationMinutes").value(30));
    }

    @Test
    void listSerializesAnUntimedExerciseWithoutDuration() throws Exception {
        jdbc.on("FROM exercise ORDER BY", List.of(StubJdbc.resultSet(
                "id", 8L, "teacher_id", 1L, "title", "Tri", "max_points", 20.0,
                "deadline", StubJdbc.date("2099-01-01"), "duration_minutes", null)));

        mvc.perform(get("/exercises"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].durationMinutes").value(nullValue()));
    }

    @Test
    void getReturnsNotFound() throws Exception {
        mvc.perform(get("/exercises/42"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Exercice introuvable"));
    }

    @Test
    void getReturnsExercise() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 3L, "teacher_id", 1L, "title", "Pile", "max_points", 10.0,
                "deadline", null, "duration_minutes", 45)));

        mvc.perform(get("/exercises/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.title").value("Pile"))
                .andExpect(jsonPath("$.maxPoints").value(10.0))
                .andExpect(jsonPath("$.durationMinutes").value(45))
                .andExpect(jsonPath("$.deadline").value(nullValue()));
    }

    // --- POST /exercises/{id}/start ---

    @Test
    void startRejectsMissingStudentId() throws Exception {
        mvc.perform(post("/exercises/1/start").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("studentId est obligatoire"));
    }

    @Test
    void startRejectsUnknownExercise() throws Exception {
        mvc.perform(post("/exercises/99/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Exercice introuvable"));
    }

    @Test
    void startRejectsUntimedExercise() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "title", "Tri", "max_points", 20.0,
                "deadline", StubJdbc.date("2099-01-01"), "duration_minutes", null)));

        mvc.perform(post("/exercises/1/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Cet exercice n'est pas minuté"));
    }

    @Test
    void startRejectsUnknownStudent() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "title", "Tri", "max_points", 20.0, "deadline", null, "duration_minutes", 30)));

        mvc.perform(post("/exercises/1/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":99}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Étudiant introuvable"));
    }

    @Test
    void startRecordsFirstStart() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "title", "Tri", "max_points", 20.0, "deadline", null, "duration_minutes", 30)));
        jdbc.on("FROM student WHERE id", List.of(StubJdbc.row("id", 2L)));

        mvc.perform(post("/exercises/1/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.exerciseId").value(1))
                .andExpect(jsonPath("$.studentId").value(2))
                .andExpect(jsonPath("$.durationMinutes").value(30))
                .andExpect(jsonPath("$.startedAt").exists())
                .andExpect(jsonPath("$.endsAt").exists());

        assertThat(jdbc.updates).hasSize(1);
    }

    @Test
    void startReturnsExistingStartWithoutInserting() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "title", "Tri", "max_points", 20.0, "deadline", null, "duration_minutes", 30)));
        jdbc.on("FROM student WHERE id", List.of(StubJdbc.row("id", 2L)));
        jdbc.on("SELECT started_at FROM exercise_start",
                List.of(StubJdbc.resultSet("started_at", StubJdbc.timestamp("2026-01-01 10:00:00"))));

        mvc.perform(post("/exercises/1/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startedAt").value("2026-01-01T10:00:00"))
                .andExpect(jsonPath("$.durationMinutes").value(30));

        assertThat(jdbc.updates).isEmpty();
    }
}
