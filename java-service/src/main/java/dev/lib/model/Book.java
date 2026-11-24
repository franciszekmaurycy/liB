package dev.lib.model;

import java.util.Set;

public record Book(
        long id,
        String title,
        String author,
        String school,
        Integer year,
        String publisher,
        String coverFile,
        BookStatus status,
        Set<String> tags,
        double[] vector
) {
    public Book withStatus(BookStatus newStatus) {
        return new Book(id, title, author, school, year, publisher, coverFile, newStatus, tags, vector);
    }
}
