package dev.lib.service;

import dev.lib.model.Book;
import dev.lib.model.BookStatus;
import dev.lib.model.Recommendation;
import dev.lib.repository.BookRepository;
import dev.lib.similarity.CosineSimilarityModel;
import dev.lib.similarity.JaccardSimilarityModel;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private BookRepository repository;

    private RecommendationService service;

    private Book mises;
    private Book rothbard;
    private Book hayek;
    private Book fiction;

    @BeforeEach
    void setUp() {
        service = new RecommendationService(
                repository,
                List.of(new CosineSimilarityModel(), new JaccardSimilarityModel()),
                new SimpleMeterRegistry()
        );
        mises = new Book(1L, "Ludzkie działanie", "Ludwig von Mises", "Austriacka", 2007,
                "Instytut Misesa", "c1.jpg", BookStatus.READ, Set.of("ekonomia", "austriacka", "mises"), new double[]{1.0, 0.0});
        hayek = new Book(2L, "Pieniądz i kryzysy", "Friedrich Hayek", "Austriacka", 2014,
                "Instytut Misesa", "c2.jpg", BookStatus.READING, Set.of("ekonomia", "austriacka", "pieniadz"), new double[]{0.95, 0.05});
        rothbard = new Book(3L, "Wielki kryzys", "Murray Rothbard", "Austriacka", 2010,
                "Instytut Misesa", "c3.jpg", BookStatus.UNREAD, Set.of("ekonomia", "austriacka", "kryzys"), new double[]{0.9, 0.1});
        fiction = new Book(4L, "Diuna", "Frank Herbert", "", 2021,
                "Rebis", "c4.jpg", BookStatus.UNREAD, Set.of("scifi", "pustynia"), new double[]{0.0, 1.0});
    }

    @Test
    void similarBooksReturnsClosestMatchFirst() {
        when(repository.findById(1L)).thenReturn(Optional.of(mises));
        when(repository.findAll()).thenReturn(List.of(mises, rothbard, fiction));

        List<Recommendation> result = service.similarBooks(1L, "cosine", 2);

        assertEquals(2, result.size());
        assertEquals(3L, result.getFirst().book().id());
        assertTrue(result.get(0).score() > result.get(1).score());
    }

    @Test
    void similarBooksUsesCacheOnRepeatedCall() {
        when(repository.findById(1L)).thenReturn(Optional.of(mises));
        when(repository.findAll()).thenReturn(List.of(mises, rothbard, fiction));

        service.similarBooks(1L, "cosine", 2);
        service.similarBooks(1L, "cosine", 2);

        verify(repository, times(1)).findAll();
    }

    @Test
    void updateStatusInvalidatesCache() {
        when(repository.findById(1L)).thenReturn(Optional.of(mises));
        when(repository.findAll()).thenReturn(List.of(mises, rothbard, fiction));
        when(repository.updateStatus(3L, BookStatus.READING)).thenReturn(Optional.of(rothbard.withStatus(BookStatus.READING)));

        service.similarBooks(1L, "cosine", 2);
        service.updateStatus(3L, BookStatus.READING);
        service.similarBooks(1L, "cosine", 2);

        verify(repository, times(2)).findAll();
    }

    @ParameterizedTest
    @CsvSource({"cosine", "jaccard"})
    void nextReadsReturnsOnlyUnreadBooks(String model) {
        when(repository.findAll()).thenReturn(List.of(mises, hayek, rothbard, fiction));

        List<Recommendation> result = service.nextReads(model, 5);

        assertEquals(2, result.size());
        assertEquals(3L, result.getFirst().book().id());
        assertTrue(result.stream().allMatch(rec -> rec.book().status() == BookStatus.UNREAD));
    }

    @Test
    void unknownModelThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> service.nextReads("unknown", 5));
    }

    @Test
    void addBookRejectsBlankTitle() {
        assertThrows(IllegalArgumentException.class, () ->
                service.addBook("  ", "Autor", "", 2024, "", BookStatus.UNREAD, Set.of("java")));
    }

    @Test
    void addBookNormalizesTagsAndInvalidatesCache() {
        Book created = new Book(5L, "Effective Java", "Joshua Bloch", "JVM", 2018,
                "Addison-Wesley", "", BookStatus.UNREAD, Set.of("java", "oop"), new double[0]);

        when(repository.findById(1L)).thenReturn(Optional.of(mises));
        when(repository.findAll()).thenReturn(List.of(mises, rothbard, fiction));
        when(repository.create("Effective Java", "Joshua Bloch", "JVM", 2018, "Addison-Wesley",
                BookStatus.UNREAD, Set.of("java", "oop"))).thenReturn(created);

        service.similarBooks(1L, "cosine", 2);
        Book saved = service.addBook(" Effective Java ", " Joshua Bloch ", " JVM ", 2018,
                " Addison-Wesley ", null, Set.of(" Java ", "OOP", " "));
        service.similarBooks(1L, "cosine", 2);

        assertEquals(5L, saved.id());
        verify(repository, times(2)).findAll();
    }

    @Test
    void cosineHandlesBookWithEmptyVector() {
        Book custom = new Book(5L, "Effective Java", "Joshua Bloch", "", 2018,
                "", "", BookStatus.UNREAD, Set.of("java"), new double[0]);
        when(repository.findById(1L)).thenReturn(Optional.of(mises));
        when(repository.findAll()).thenReturn(List.of(mises, rothbard, custom));

        List<Recommendation> result = service.similarBooks(1L, "cosine", 3);

        assertEquals(2, result.size());
        assertEquals(0.0, result.get(1).score());
    }
}
