package hei.school;

public record GradeResponse(long id, double rawPoints, double maxPoints, double grade, boolean late,
        String feedback) {
}
