package dev.lib.similarity;

import dev.lib.model.Book;
import dev.lib.model.Recommendation;

import java.util.List;

public interface SimilarityModel {

    String name();

    double score(Book a, Book b);

    List<Recommendation> rankNextReads(List<Book> readBooks, List<Book> unreadBooks, int limit);
}
