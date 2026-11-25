package dev.lib.similarity;

import dev.lib.model.Book;
import dev.lib.model.Recommendation;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class CosineSimilarityModel implements SimilarityModel {

    @Override
    public String name() {
        return "cosine";
    }

    @Override
    public double score(Book a, Book b) {
        return cosine(a.vector(), b.vector());
    }

    @Override
    public List<Recommendation> rankNextReads(List<Book> readBooks, List<Book> unreadBooks, int limit) {
        if (readBooks.isEmpty()) {
            return List.of();
        }
        double[] userProfile = averageVector(readBooks);
        return unreadBooks.stream()
                .map(book -> new Recommendation(book, cosine(userProfile, book.vector()), name()))
                .sorted(Comparator.comparingDouble(Recommendation::score).reversed())
                .limit(limit)
                .toList();
    }

    private double[] averageVector(List<Book> books) {
        int dimensions = books.stream()
                .mapToInt(b -> b.vector() == null ? 0 : b.vector().length)
                .max()
                .orElse(0);
        if (dimensions == 0) {
            return new double[0];
        }
        double[] sum = new double[dimensions];
        int count = 0;
        for (Book book : books) {
            double[] vec = book.vector();
            if (vec == null || vec.length == 0) {
                continue;
            }
            int len = Math.min(dimensions, vec.length);
            for (int i = 0; i < len; i++) {
                sum[i] += vec[i];
            }
            count++;
        }
        if (count > 0) {
            for (int i = 0; i < dimensions; i++) {
                sum[i] /= count;
            }
        }
        return sum;
    }

    private double cosine(double[] u, double[] v) {
        if (u == null || v == null || u.length == 0 || v.length == 0) {
            return 0.0;
        }
        int len = Math.min(u.length, v.length);
        double dot = 0.0;
        double normU = 0.0;
        double normV = 0.0;
        for (int i = 0; i < len; i++) {
            dot += u[i] * v[i];
            normU += u[i] * u[i];
            normV += v[i] * v[i];
        }
        double denominator = Math.sqrt(normU) * Math.sqrt(normV);
        return denominator == 0.0 ? 0.0 : dot / denominator;
    }
}
