package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import hei.school.service.GradeNotifications;
import hei.school.service.SubmissionService;
import hei.school.domain.StandardPenaltyPolicy;
import hei.school.infrastructure.EmailGradeNotifier;
import hei.school.infrastructure.JdbcExerciseRepository;
import hei.school.infrastructure.JdbcStudentRepository;
import hei.school.infrastructure.JdbcSubmissionRepository;
import hei.school.infrastructure.SmsLogGradeNotifier;
import hei.school.web.ApiExceptionHandler;
import hei.school.web.SubmissionController;

class SubmissionControllerTest {

    private StubJdbc jdbc;
    private JavaMailSender mailSender;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        jdbc = new StubJdbc();
        mailSender = mock(JavaMailSender.class);
        JdbcTemplate jdbcTemplate = StubJdbc.template(jdbc);
        SubmissionController controller = new SubmissionController(new SubmissionService(
                new JdbcExerciseRepository(jdbcTemplate),
                new JdbcStudentRepository(jdbcTemplate),
                new JdbcSubmissionRepository(jdbcTemplate),
                new GradeNotifications(List.of(new EmailGradeNotifier(mailSender), new SmsLogGradeNotifier())),
                new StandardPenaltyPolicy(),
                Clock.systemDefaultZone()));
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build();
    }

    private void stubExercise() {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "teacher_id", 1L, "title", "Tri", "max_points", 20.0,
                "deadline", StubJdbc.date("2099-01-01"), "duration_minutes", null,
                "description", null)));
    }

    private void stubStudentExists() {
        jdbc.on("FROM student WHERE id", List.of(StubJdbc.row("id", 2L)));
    }

    // --- POST /exercises/{id}/submissions ---

    @Test
    void submitRejectsMissingStudentId() throws Exception {
        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"int main() {}\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("studentId est obligatoire"));
    }

    @Test
    void submitRejectsEmptyContentAndRepo() throws Exception {
        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Il faut du code ou un lien vers un dépôt GitHub"));
    }

    @Test
    void submitRejectsNonGithubLink() throws Exception {
        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"repoUrl\":\"https://gitlab.com/a/b\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Le lien doit pointer vers GitHub"));
    }

    @Test
    void submitRejectsUnknownExercise() throws Exception {
        mvc.perform(post("/exercises/99/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"content\":\"int main() {}\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Exercice introuvable"));
    }

    @Test
    void submitRejectsUnknownStudent() throws Exception {
        stubExercise();

        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":99,\"content\":\"int main() {}\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Étudiant introuvable"));
    }

    @Test
    void submitRejectsDuplicateSubmission() throws Exception {
        stubExercise();
        stubStudentExists();
        jdbc.on("count(*)", 1);

        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"content\":\"int main() {}\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Cet étudiant a déjà soumis cet exercice"));
    }

    @Test
    void submitRejectsTimedExerciseNotStarted() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "teacher_id", 1L, "title", "Tri", "max_points", 20.0,
                "deadline", null, "duration_minutes", 30)));
        stubStudentExists();
        jdbc.on("count(*)", 0);

        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"content\":\"int main() {}\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value(
                        "Cet exercice est minuté : démarrez-le avec POST /exercises/1/start avant de soumettre"));
    }

    @Test
    void submitRejectsExpiredTimedExercise() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "teacher_id", 1L, "title", "Tri", "max_points", 20.0,
                "deadline", null, "duration_minutes", 30)));
        stubStudentExists();
        jdbc.on("count(*)", 0);
        jdbc.on("SELECT started_at FROM exercise_start", List.of(StubJdbc.resultSet(
                "started_at", StubJdbc.timestamp("2020-01-01 10:00:00"))));

        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"content\":\"int main() {}\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value(startsWith(
                        "Temps écoulé : l'exercice durait 30 minutes et a été démarré à 2020-01-01T10:00")));
    }

    @Test
    void submitAcceptsOnTimeSubmission() throws Exception {
        stubExercise();
        stubStudentExists();
        jdbc.on("count(*)", 0);
        jdbc.on("RETURNING id", 12L);

        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"content\":\"int main() {}\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.submittedAt").exists())
                .andExpect(jsonPath("$.late").value(false))
                .andExpect(jsonPath("$.message").value("Soumission enregistrée"));

        assertThat(jdbc.updates).hasSize(1);
    }

    @Test
    void submitAcceptsGithubRepoOnly() throws Exception {
        stubExercise();
        stubStudentExists();
        jdbc.on("count(*)", 0);
        jdbc.on("RETURNING id", 13L);

        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"repoUrl\":\"https://github.com/bob/tri\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Soumission enregistrée"));
    }

    @Test
    void submitMarksLateAfterDeadlineDay() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "teacher_id", 1L, "title", "Tri", "max_points", 20.0,
                "deadline", StubJdbc.date("2020-01-01"), "duration_minutes", null)));
        stubStudentExists();
        jdbc.on("count(*)", 0);
        jdbc.on("RETURNING id", 14L);

        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"content\":\"int main() {}\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.late").value(true))
                .andExpect(jsonPath("$.message").value("Soumission enregistrée, mais en retard"));
    }

    @Test
    void submitAcceptsTimedExerciseStartedInTime() throws Exception {
        jdbc.on("FROM exercise WHERE id", List.of(StubJdbc.resultSet(
                "id", 1L, "teacher_id", 1L, "title", "Tri", "max_points", 20.0,
                "deadline", null, "duration_minutes", 30)));
        stubStudentExists();
        jdbc.on("count(*)", 0);
        jdbc.on("SELECT started_at FROM exercise_start", List.of(StubJdbc.resultSet(
                "started_at", StubJdbc.timestamp("2099-01-01 10:00:00"))));
        jdbc.on("RETURNING id", 15L);

        mvc.perform(post("/exercises/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":2,\"content\":\"int main() {}\"}"))
                .andExpect(status().isCreated());
    }

    // --- GET /submissions/{id} ---

    @Test
    void getRejectsUnknownSubmission() throws Exception {
        mvc.perform(get("/submissions/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Soumission introuvable"));
    }

    @Test
    void getReturnsUngradedSubmissionWithoutGradeFields() throws Exception {
        jdbc.on("FROM submission s JOIN exercise e ON e.id = s.exercise_id WHERE s.id = ?", List.of(StubJdbc.row(
                "id", 10L, "title", "Tri", "student_id", 2L, "content", "int main() {}",
                "repo_url", null, "submitted_at", StubJdbc.timestamp("2099-01-01 10:00:00"),
                "deadline", StubJdbc.date("2099-01-02"), "duration_minutes", null, "max_points", new BigDecimal("20"),
                "raw_points", null, "feedback", null)));

        mvc.perform(get("/submissions/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.exercise").value("Tri"))
                .andExpect(jsonPath("$.studentId").value(2))
                .andExpect(jsonPath("$.content").value("int main() {}"))
                .andExpect(jsonPath("$.repoUrl").doesNotExist())
                .andExpect(jsonPath("$.late").value(false))
                .andExpect(jsonPath("$.rawPoints").doesNotExist())
                .andExpect(jsonPath("$.grade").doesNotExist())
                .andExpect(jsonPath("$.feedback").doesNotExist());
    }

    @Test
    void getReturnsGradedSubmissionWithPenalizedGrade() throws Exception {
        jdbc.on("FROM submission s JOIN exercise e ON e.id = s.exercise_id WHERE s.id = ?", List.of(StubJdbc.row(
                "id", 11L, "title", "Tri", "student_id", 2L, "content", "int main() {}",
                "repo_url", null, "submitted_at", StubJdbc.timestamp("2020-01-02 10:00:00"),
                "deadline", StubJdbc.date("2020-01-01"), "duration_minutes", null,
                "max_points", new BigDecimal("20"), "raw_points", new BigDecimal("15"),
                "feedback", "Bien")));

        mvc.perform(get("/submissions/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.late").value(true))
                .andExpect(jsonPath("$.rawPoints").value(15.0))
                .andExpect(jsonPath("$.grade").value(13.5))
                .andExpect(jsonPath("$.feedback").value("Bien"));
    }

    // --- PUT /submissions/{id}/grade ---

    private void stubGradeContext(BigDecimal max, BigDecimal raw, String deadline, String submittedAt) {
        jdbc.on("JOIN student st ON st.id = s.student_id", List.of(StubJdbc.row(
                "id", 20L, "title", "Tri", "deadline", StubJdbc.date(deadline), "duration_minutes", null,
                "max_points", max, "raw_points", raw, "full_name", "Alice Rakoto",
                "email", "alice@etu.kilasy.test", "phone", "+261 34 00 000 01",
                "submitted_at", StubJdbc.timestamp(submittedAt))));
    }

    @Test
    void gradeRejectsMissingPoints() throws Exception {
        mvc.perform(put("/submissions/20/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Bien\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("points est obligatoire"));
    }

    @Test
    void gradeRejectsUnknownSubmission() throws Exception {
        mvc.perform(put("/submissions/404/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"points\":10}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Soumission introuvable"));
    }

    @Test
    void gradeRejectsPointsAboveScale() throws Exception {
        stubGradeContext(new BigDecimal("20"), null, "2020-01-01", "2020-01-02 10:00:00");

        mvc.perform(put("/submissions/20/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"points\":25}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Les points doivent être entre 0 et 20.0"));
    }

    @Test
    void gradeRejectsNegativePoints() throws Exception {
        stubGradeContext(new BigDecimal("20"), null, "2020-01-01", "2020-01-02 10:00:00");

        mvc.perform(put("/submissions/20/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"points\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Les points doivent être entre 0 et 20.0"));
    }

    @Test
    void gradeStoresAndNotifiesStudent() throws Exception {
        stubGradeContext(new BigDecimal("20"), null, "2020-01-01", "2020-01-02 10:00:00");

        mvc.perform(put("/submissions/20/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"points\":15,\"feedback\":\"Bien\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.rawPoints").value(15.0))
                .andExpect(jsonPath("$.maxPoints").value(20.0))
                .andExpect(jsonPath("$.grade").value(13.5))
                .andExpect(jsonPath("$.late").value(true))
                .andExpect(jsonPath("$.feedback").value("Bien"));

        assertThat(jdbc.updates).anyMatch(sql -> sql.startsWith("UPDATE submission"));

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        assertThat(sent.getValue().getTo()).containsExactly("alice@etu.kilasy.test");
        assertThat(sent.getValue().getSubject()).isEqualTo("Kilasy : nouvelle note pour Tri");
        assertThat(sent.getValue().getText())
                .contains("Bonjour Alice")
                .contains("13.5/20")
                .contains("Commentaire de l'enseignant : Bien");
    }

    @Test
    void gradeNotifiesEvenWithoutFeedback() throws Exception {
        stubGradeContext(new BigDecimal("40"), null, "2099-01-01", "2099-01-02 10:00:00");

        mvc.perform(put("/submissions/20/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"points\":32}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rawPoints").value(32.0))
                .andExpect(jsonPath("$.maxPoints").value(40.0))
                .andExpect(jsonPath("$.grade").value(14.4))
                .andExpect(jsonPath("$.late").value(true));

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        assertThat(sent.getValue().getText()).doesNotContain("Commentaire");
    }

    @Test
    void gradeKeepsStoredGradeWhenCriticalEmailFails() throws Exception {
        stubGradeContext(new BigDecimal("20"), null, "2020-01-01", "2020-01-02 10:00:00");
        doThrow(new IllegalStateException("smtp down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatExceptionOfType(Exception.class).isThrownBy(() ->
                mvc.perform(put("/submissions/20/grade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"points\":15}")));

        assertThat(jdbc.updates).anyMatch(sql -> sql.startsWith("UPDATE submission"));
    }
}
