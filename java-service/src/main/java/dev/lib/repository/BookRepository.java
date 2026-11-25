package dev.lib.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.lib.model.Book;
import dev.lib.model.BookStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class BookRepository {

    private final ConcurrentHashMap<Long, Book> books = new ConcurrentHashMap<>();
    private final AtomicLong nextId;

    public BookRepository(
            ObjectMapper objectMapper,
            @Value("${lib.catalog-path:../data/catalog.json}") String catalogPath
    ) throws IOException {
        List<Book> loaded = objectMapper.readValue(Path.of(catalogPath).toFile(), new TypeReference<>() {});
        long maxId = 0L;
        for (Book book : loaded) {
            books.put(book.id(), book);
            if (book.id() > maxId) {
                maxId = book.id();
            }
        }
        this.nextId = new AtomicLong(maxId + 1);
    }

    public List<Book> findAll() {
        return books.values().stream()
                .sorted(Comparator.comparingLong(Book::id))
                .toList();
    }

    public Optional<Book> findById(long id) {
        return Optional.ofNullable(books.get(id));
    }

    public Optional<Book> updateStatus(long id, BookStatus status) {
        return Optional.ofNullable(books.computeIfPresent(id, (key, existing) -> existing.withStatus(status)));
    }

    public Book create(
            String title,
            String author,
            String school,
            Integer year,
            String publisher,
            BookStatus status,
            Set<String> tags
    ) {
        long id = nextId.getAndIncrement();
        Book created = new Book(id, title, author, school, year, publisher, "", status, tags, new double[0]);
        books.put(id, created);
        return created;
    }
}
