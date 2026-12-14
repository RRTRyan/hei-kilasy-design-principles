package hei.school.application;

/** One grades export format. Adding a format is a new bean, not an edit here. */
public interface GradeExporter {

    String contentType();

    String filename();

    String export();
}
