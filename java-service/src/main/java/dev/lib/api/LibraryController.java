package dev.lib.api;

import dev.lib.model.Book;
import dev.lib.model.BookStatus;
import dev.lib.model.Recommendation;
import dev.lib.repository.BookRepository;
import dev.lib.service.RecommendationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

@RestController
@RequestMapping("/api")
public class LibraryController {

    private final BookRepository repository;
    private final RecommendationService recommendationService;

    public LibraryController(BookRepository repository, RecommendationService recommendationService) {
        this.repository = repository;
        this.recommendationService = recommendationService;
    }

    @GetMapping("/books")
    public List<Book> listBooks(
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "") String q
    ) {
        String query = q.trim().toLowerCase();
        return repository.findAll().stream()
                .filter(book -> matchesStatus(book, status))
                .filter(book -> matchesQuery(book, query))
                .toList();
    }

    @PostMapping("/books")
    public ResponseEntity<Book> createBook(@RequestBody CreateBookRequest request) {
        Book created = recommendationService.addBook(
                request.title(),
                request.author(),
                request.school(),
                request.year(),
                request.publisher(),
                request.status(),
                request.tags()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/books/{id}/status")
    public Book updateStatus(@PathVariable long id, @RequestBody StatusRequest request) {
        return recommendationService.updateStatus(id, request.status());
    }

    @GetMapping("/books/{id}/similar")
    public List<Recommendation> similarBooks(
            @PathVariable long id,
            @RequestParam(defaultValue = "cosine") String model,
            @RequestParam(defaultValue = "5") int limit
    ) {
        return recommendationService.similarBooks(id, model, limit);
    }

    @GetMapping("/recommendations/next")
    public List<Recommendation> nextReads(
            @RequestParam(defaultValue = "cosine") String model,
            @RequestParam(defaultValue = "5") int limit
    ) {
        return recommendationService.nextReads(model, limit);
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(NoSuchElementException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    private boolean matchesStatus(Book book, String status) {
        return switch (status.toUpperCase()) {
            case "READ" -> book.status() == BookStatus.READ;
            case "READING" -> book.status() == BookStatus.READING;
            case "UNREAD" -> book.status() == BookStatus.UNREAD;
            default -> true;
        };
    }

    private boolean matchesQuery(Book book, String query) {
        if (query.isEmpty()) {
            return true;
        }
        return book.title().toLowerCase().contains(query)
                || book.author().toLowerCase().contains(query);
    }

    public record StatusRequest(BookStatus status) {
    }

    public record CreateBookRequest(
            String title,
            String author,
            String school,
            Integer year,
            String publisher,
            BookStatus status,
            Set<String> tags
    ) {
    }
}
