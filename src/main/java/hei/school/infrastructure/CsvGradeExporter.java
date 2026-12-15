package hei.school.infrastructure;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import hei.school.service.GradeExporter;
import hei.school.repository.SubmissionRepository;
import hei.school.repository.SubmissionWindowMapper;
import hei.school.domain.GradeRules;
import hei.school.domain.LatePenaltyPolicy;
import hei.school.domain.SubmissionWindow;

/** Adapter: semicolon CSV for the registrar's office, opened in Excel. */
@Component
public class CsvGradeExporter implements GradeExporter {

    private final SubmissionRepository submissionRepository;
    private final LatePenaltyPolicy penaltyPolicy;

    public CsvGradeExporter(SubmissionRepository submissionRepository, LatePenaltyPolicy penaltyPolicy) {
        this.submissionRepository = submissionRepository;
        this.penaltyPolicy = penaltyPolicy;
    }

    @Override
    public String contentType() {
        return "text/csv; charset=UTF-8";
    }

    @Override
    public String filename() {
        return "notes-kilasy.csv";
    }

    @Override
    public String export() {
        List<Map<String, Object>> rows = submissionRepository.findAllForExport();

        StringBuilder csv = new StringBuilder();
        csv.append("reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20\n");
        for (Map<String, Object> row : rows) {
            SubmissionWindow window = SubmissionWindowMapper.fromRow(row);
            LocalDateTime submittedAt = ((Timestamp) row.get("submitted_at")).toLocalDateTime();
            String note = "";
            if (row.get("raw_points") != null) {
                note = GradeRules.penalizedGrade((BigDecimal) row.get("raw_points"), (BigDecimal) row.get("max_points"),
                        window, submittedAt, penaltyPolicy).toPlainString().replace('.', ',');
            }
            csv.append(row.get("reference")).append(';')
                    .append(row.get("full_name")).append(';')
                    .append(row.get("email")).append(';')
                    .append(row.get("cohort")).append(';')
                    .append(row.get("title")).append(';')
                    .append(window.hasDeadline() ? window.deadline() : "").append(';')
                    .append(row.get("submitted_at")).append(';')
                    .append(window.isLate(submittedAt) ? "oui" : "non").append(';')
                    .append(note).append('\n');
        }
        return csv.toString();
    }
}
