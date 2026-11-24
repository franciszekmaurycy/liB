package dev.lib.service;

import dev.lib.model.Book;
import dev.lib.model.BookStatus;
import dev.lib.model.Recommendation;
import dev.lib.repository.BookRepository;
import dev.lib.similarity.SimilarityModel;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(5);

    private final BookRepository repository;
    private final Map<String, SimilarityModel> models;
    private final MeterRegistry meterRegistry;
    private final Timer inferenceTimer;
    private final Counter cacheHits;
    private final Counter cacheMisses;
    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public RecommendationService(
            BookRepository repository,
            List<SimilarityModel> similarityModels,
            MeterRegistry meterRegistry
    ) {
        this.repository = repository;
        this.models = similarityModels.stream()
                .collect(Collectors.toMap(SimilarityModel::name, Function.identity()));
        this.meterRegistry = meterRegistry;
        this.inferenceTimer = meterRegistry.timer("lib.recommendation.latency");
        this.cacheHits = meterRegistry.counter("lib.recommendation.cache.hits");
        this.cacheMisses = meterRegistry.counter("lib.recommendation.cache.misses");
    }

    public List<Recommendation> similarBooks(long bookId, String modelName, int limit) {
        SimilarityModel model = resolveModel(modelName);
        meterRegistry.counter("lib.recommendation.requests", "model", model.name(), "type", "similar").increment();

        String key = "similar:" + bookId + ":" + model.name() + ":" + limit;
        return cached(key, () -> {
            Book target = repository.findById(bookId)
                    .orElseThrow(() -> new NoSuchElementException("Nie znaleziono książki o id: " + bookId));
            return repository.findAll().stream()
                    .filter(candidate -> candidate.id() != target.id())
                    .map(candidate -> new Recommendation(candidate, model.score(target, candidate), model.name()))
                    .sorted(Comparator.comparingDouble(Recommendation::score).reversed())
                    .limit(limit)
                    .toList();
        });
    }

    public List<Recommendation> nextReads(String modelName, int limit) {
        SimilarityModel model = resolveModel(modelName);
        meterRegistry.counter("lib.recommendation.requests", "model", model.name(), "type", "next").increment();

        String key = "next:" + model.name() + ":" + limit;
        return cached(key, () -> {
            List<Book> all = repository.findAll();
            List<Book> engaged = all.stream().filter(book -> book.status() != BookStatus.UNREAD).toList();
            List<Book> unread = all.stream().filter(book -> book.status() == BookStatus.UNREAD).toList();
            return model.rankNextReads(engaged, unread, limit);
        });
    }

    public Book updateStatus(long bookId, BookStatus status) {
        Book updated = repository.updateStatus(bookId, status)
                .orElseThrow(() -> new NoSuchElementException("Nie znaleziono książki o id: " + bookId));
        cache.clear();
        return updated;
    }

    private SimilarityModel resolveModel(String modelName) {
        SimilarityModel model = models.get(modelName);
        if (model == null) {
            throw new IllegalArgumentException("Nieznany model: " + modelName);
        }
        return model;
    }

    private List<Recommendation> cached(String key, Supplier<List<Recommendation>> loader) {
        Instant now = Instant.now();
        CacheEntry entry = cache.get(key);
        if (entry != null && entry.expiresAt().isAfter(now)) {
            cacheHits.increment();
            return entry.value();
        }
        cacheMisses.increment();
        List<Recommendation> computed = inferenceTimer.record(loader);
        cache.put(key, new CacheEntry(computed, now.plus(CACHE_TTL)));
        return computed;
    }

    private record CacheEntry(List<Recommendation> value, Instant expiresAt) {
    }
}
