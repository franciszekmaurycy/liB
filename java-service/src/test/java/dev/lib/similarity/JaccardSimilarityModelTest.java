package dev.lib.similarity;

import dev.lib.model.Book;
import dev.lib.model.BookStatus;
import dev.lib.model.Recommendation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JaccardSimilarityModelTest {

    private final JaccardSimilarityModel model = new JaccardSimilarityModel();

    private Book book(long id, BookStatus status, Set<String> tags) {
        return new Book(id, "Book " + id, "Author", "School", 2020, "Pub", "", status, tags, new double[0]);
    }

    @Test
    void identicalTagSetsReturnOne() {
        Book a = book(1L, BookStatus.READ, Set.of("ekonomia", "austriacka"));
        Book b = book(2L, BookStatus.UNREAD, Set.of("ekonomia", "austriacka"));

        assertEquals(1.0, model.score(a, b), 1e-9);
    }

    @Test
    void partialOverlapMatchesIntersectionOverUnion() {
        Book a = book(1L, BookStatus.READ, Set.of("ekonomia", "mises", "rynek"));
        Book b = book(2L, BookStatus.UNREAD, Set.of("ekonomia", "rynek", "historia"));

        // intersection = 2, union = 4 -> 0.5
        assertEquals(0.5, model.score(a, b), 1e-9);
    }

    @Test
    void disjointOrEmptyTagsReturnZero() {
        Book a = book(1L, BookStatus.READ, Set.of("ekonomia"));
        Book b = book(2L, BookStatus.UNREAD, Set.of("scifi"));
        Book empty = book(3L, BookStatus.UNREAD, Set.of());

        assertEquals(0.0, model.score(a, b), 1e-9);
        assertEquals(0.0, model.score(empty, empty), 1e-9);
    }

    @Test
    void rankNextReadsBuildsUnionProfileFromReadBooks() {
        Book read1 = book(1L, BookStatus.READ, Set.of("ekonomia", "mises"));
        Book read2 = book(2L, BookStatus.READING, Set.of("historia"));
        Book matching = book(3L, BookStatus.UNREAD, Set.of("ekonomia", "historia"));
        Book unrelated = book(4L, BookStatus.UNREAD, Set.of("scifi"));

        List<Recommendation> ranked = model.rankNextReads(List.of(read1, read2), List.of(unrelated, matching), 2);

        assertEquals(2, ranked.size());
        assertEquals(3L, ranked.get(0).book().id());
        assertEquals("jaccard", ranked.get(0).model());
        assertEquals(2.0 / 3.0, ranked.get(0).score(), 1e-9);
        assertEquals(0.0, ranked.get(1).score(), 1e-9);
    }

    @Test
    void rankNextReadsReturnsEmptyWhenNoReadHistory() {
        Book unread = book(3L, BookStatus.UNREAD, Set.of("ekonomia"));

        assertTrue(model.rankNextReads(List.of(), List.of(unread), 5).isEmpty());
    }
}
