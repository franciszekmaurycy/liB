package dev.lib.similarity;

import dev.lib.model.Book;
import dev.lib.model.Recommendation;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class JaccardSimilarityModel implements SimilarityModel {

    @Override
    public String name() {
        return "jaccard";
    }

    @Override
    public double score(Book a, Book b) {
        return jaccard(a.tags(), b.tags());
    }

    @Override
    public List<Recommendation> rankNextReads(List<Book> readBooks, List<Book> unreadBooks, int limit) {
        if (readBooks.isEmpty()) {
            return List.of();
        }
        Set<String> profileTags = readBooks.stream()
                .flatMap(book -> book.tags().stream())
                .collect(Collectors.toSet());
        return unreadBooks.stream()
                .map(book -> new Recommendation(book, jaccard(profileTags, book.tags()), name()))
                .sorted(Comparator.comparingDouble(Recommendation::score).reversed())
                .limit(limit)
                .toList();
    }

    private double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() && b.isEmpty()) {
            return 0.0;
        }
        long common = a.stream().filter(b::contains).count();
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return (double) common / union.size();
    }
}
