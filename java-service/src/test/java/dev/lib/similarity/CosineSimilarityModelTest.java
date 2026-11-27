package dev.lib.similarity;

import dev.lib.model.Book;
import dev.lib.model.BookStatus;
import dev.lib.model.Recommendation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosineSimilarityModelTest {

    private final CosineSimilarityModel model = new CosineSimilarityModel();

    private Book book(long id, BookStatus status, double... vector) {
        return new Book(id, "Book " + id, "Author", "School", 2020, "Pub", "", status, Set.of(), vector);
    }

    @Test
    void identicalVectorsReturnOne() {
        Book a = book(1L, BookStatus.READ, 1.0, 2.0, 3.0);
        Book b = book(2L, BookStatus.UNREAD, 2.0, 4.0, 6.0);

        assertEquals(1.0, model.score(a, b), 1e-9);
    }

    @Test
    void orthogonalVectorsReturnZero() {
        Book a = book(1L, BookStatus.READ, 1.0, 0.0);
        Book b = book(2L, BookStatus.UNREAD, 0.0, 1.0);

        assertEquals(0.0, model.score(a, b), 1e-9);
    }

    @Test
    void emptyOrZeroVectorsReturnZeroWithoutNaN() {
        Book empty = book(1L, BookStatus.READ);
        Book zero = book(2L, BookStatus.UNREAD, 0.0, 0.0);
        Book valid = book(3L, BookStatus.UNREAD, 1.0, 0.5);

        assertEquals(0.0, model.score(empty, valid), 1e-9);
        assertEquals(0.0, model.score(zero, valid), 1e-9);
    }

    @Test
    void rankNextReadsAveragesReadProfileAndRanksClosestUnreadFirst() {
        Book read1 = book(1L, BookStatus.READ, 1.0, 0.0);
        Book read2 = book(2L, BookStatus.READING, 0.8, 0.2);
        Book closeUnread = book(3L, BookStatus.UNREAD, 0.9, 0.1);
        Book farUnread = book(4L, BookStatus.UNREAD, 0.0, 1.0);

        List<Recommendation> ranked = model.rankNextReads(List.of(read1, read2), List.of(farUnread, closeUnread), 2);

        assertEquals(2, ranked.size());
        assertEquals(3L, ranked.get(0).book().id());
        assertEquals("cosine", ranked.get(0).model());
        assertTrue(ranked.get(0).score() > ranked.get(1).score());
    }

    @Test
    void rankNextReadsReturnsEmptyWhenNoReadHistory() {
        Book unread = book(3L, BookStatus.UNREAD, 1.0, 0.0);

        assertTrue(model.rankNextReads(List.of(), List.of(unread), 5).isEmpty());
    }
}
