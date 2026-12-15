package hei.school.web;

public record GradeResponse(long id, double rawPoints, double maxPoints, double grade, boolean late,
        String feedback) {
}
