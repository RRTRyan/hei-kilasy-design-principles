package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import hei.school.domain.StandardPenaltyPolicy;
import hei.school.infrastructure.CsvGradeExporter;
import hei.school.infrastructure.JdbcSubmissionRepository;

class CsvExportTest {

    private static final String HEADER =
            "reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20\n";

    private StubJdbc jdbc;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        jdbc = new StubJdbc();
        CsvExport controller = new CsvExport();
        ReflectionTestUtils.setField(controller, "gradeExporter", new CsvGradeExporter(
                new JdbcSubmissionRepository(StubJdbc.template(jdbc)), new StandardPenaltyPolicy()));
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private void stubRow(Object... overrides) {
        Object[] base = {
                "reference", "ETU-001", "full_name", "Alice Rakoto", "email", "alice@etu.kilasy.test",
                "cohort", "L3", "title", "Tri", "deadline", StubJdbc.date("2099-01-01"),
                "duration_minutes", null, "submitted_at", StubJdbc.timestamp("2099-01-01 09:00:00"),
                "raw_points", null, "max_points", new BigDecimal("20")
        };
        jdbc.on("FROM submission s JOIN student st", List.of(StubJdbc.row(merge(base, overrides))));
    }

    private static Object[] merge(Object[] base, Object[] overrides) {
        Object[] out = base.clone();
        for (int i = 0; i < overrides.length; i += 2) {
            String key = (String) overrides[i];
            boolean replaced = false;
            for (int j = 0; j < out.length; j += 2) {
                if (key.equals(out[j])) {
                    out[j + 1] = overrides[i + 1];
                    replaced = true;
                    break;
                }
            }
            if (!replaced) {
                Object[] extended = new Object[out.length + 2];
                System.arraycopy(out, 0, extended, 0, out.length);
                extended[out.length] = overrides[i];
                extended[out.length + 1] = overrides[i + 1];
                out = extended;
            }
        }
        return out;
    }

    @Test
    void exportUsesCsvHeadersAndLeavesUngradedNoteEmpty() throws Exception {
        stubRow();

        String body = mvc.perform(get("/exports/grades.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"notes-kilasy.csv\""))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).isEqualTo(HEADER
                + "ETU-001;Alice Rakoto;alice@etu.kilasy.test;L3;Tri;2099-01-01;2099-01-01 09:00:00.0;non;\n");
    }

    @Test
    void exportRoundsGradeHalfUpWithComma() throws Exception {
        stubRow("raw_points", new BigDecimal("13.36"), "deadline", null, "duration_minutes", 60,
                "submitted_at", StubJdbc.timestamp("2026-01-01 10:00:00"));

        String body = mvc.perform(get("/exports/grades.csv"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).isEqualTo(HEADER
                + "ETU-001;Alice Rakoto;alice@etu.kilasy.test;L3;Tri;;2026-01-01 10:00:00.0;non;13,4\n");
    }

    @Test
    void exportFlagsLateAndAppliesPenalty() throws Exception {
        stubRow("raw_points", new BigDecimal("16"), "deadline", StubJdbc.date("2020-01-01"),
                "submitted_at", StubJdbc.timestamp("2020-01-05 10:00:00"));

        String body = mvc.perform(get("/exports/grades.csv"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).isEqualTo(HEADER
                + "ETU-001;Alice Rakoto;alice@etu.kilasy.test;L3;Tri;2020-01-01;2020-01-05 10:00:00.0;oui;9,6\n");
    }

    @Test
    void exportWritesOneLinePerSubmissionInQueryOrder() throws Exception {
        jdbc.on("FROM submission s JOIN student st", List.of(
                StubJdbc.row("reference", "ETU-002", "full_name", "Bob", "email", "bob@etu.kilasy.test",
                        "cohort", "L3", "title", "Pile", "deadline", StubJdbc.date("2099-01-01"),
                        "duration_minutes", null, "submitted_at", StubJdbc.timestamp("2099-01-01 09:00:00"),
                        "raw_points", new BigDecimal("10"), "max_points", new BigDecimal("20")),
                StubJdbc.row("reference", "ETU-001", "full_name", "Alice", "email", "alice@etu.kilasy.test",
                        "cohort", "L3", "title", "Tri", "deadline", StubJdbc.date("2099-01-01"),
                        "duration_minutes", null, "submitted_at", StubJdbc.timestamp("2099-01-01 08:00:00"),
                        "raw_points", null, "max_points", new BigDecimal("20"))));

        String body = mvc.perform(get("/exports/grades.csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsString();

        String[] lines = body.split("\n");
        assertThat(lines).hasSize(3);
        assertThat(lines[1]).contains("ETU-002").endsWith(";10,0");
        assertThat(lines[2]).contains("ETU-001").endsWith(";non;");
    }
}
