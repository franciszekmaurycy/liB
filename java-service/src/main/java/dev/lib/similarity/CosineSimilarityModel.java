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
        int dimensions = books.getFirst().vector().length;
        double[] sum = new double[dimensions];
        for (Book book : books) {
            double[] vec = book.vector();
            for (int i = 0; i < dimensions; i++) {
                sum[i] += vec[i];
            }
        }
        for (int i = 0; i < dimensions; i++) {
            sum[i] /= books.size();
        }
        return sum;
    }

    private double cosine(double[] u, double[] v) {
        double dot = 0.0;
        double normU = 0.0;
        double normV = 0.0;
        for (int i = 0; i < u.length; i++) {
            dot += u[i] * v[i];
            normU += u[i] * u[i];
            normV += v[i] * v[i];
        }
        double denominator = Math.sqrt(normU) * Math.sqrt(normV);
        return denominator == 0.0 ? 0.0 : dot / denominator;
    }
}
