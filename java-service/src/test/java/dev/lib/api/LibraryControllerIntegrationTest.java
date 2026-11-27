package dev.lib.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LibraryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void indexPageServesHarecoInterstitialAndOriginalCatalogHeading() throws Exception {
        String html = mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertTrue(html.contains("Meet Hareco, the real-world evolution of liB"));
        assertTrue(html.contains("Open Hareco"));
        assertTrue(html.contains("https://scouting4men.pl/harce/"));
        assertTrue(html.contains("https://github.com/franciszekmaurycy/Hareco"));
        assertTrue(html.contains("biblioteka (przynajmniej jej mniej cringeowa połowa)"));
    }

    @Test
    void listBooksSupportsStatusAndQueryFilters() throws Exception {
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(100))));

        mockMvc.perform(get("/api/books?status=READ"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status", everyItem(is("READ"))));

        mockMvc.perform(get("/api/books?q=mises"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(0))));
    }

    @Test
    void similarBooksWorksForBothCosineAndJaccard() throws Exception {
        mockMvc.perform(get("/api/books/11/similar?model=cosine&limit=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].model").value("cosine"));

        mockMvc.perform(get("/api/books/11/similar?model=jaccard&limit=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].model").value("jaccard"));
    }

    @Test
    void nextReadsReturnsOnlyUnreadBooks() throws Exception {
        mockMvc.perform(get("/api/recommendations/next?model=cosine&limit=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[*].book.status", everyItem(is("UNREAD"))));

        mockMvc.perform(get("/api/recommendations/next?model=jaccard&limit=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[*].book.status", everyItem(is("UNREAD"))));
    }

    @Test
    void createBookAndPatchStatusWorkEndToEnd() throws Exception {
        String body = """
                {
                  "title": "Designing Data-Intensive Applications",
                  "author": "Martin Kleppmann",
                  "school": "Engineering",
                  "year": 2017,
                  "publisher": "O'Reilly",
                  "status": "UNREAD",
                  "tags": ["distributed", "systems"]
                }
                """;

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Designing Data-Intensive Applications"))
                .andExpect(jsonPath("$.status").value("UNREAD"));

        mockMvc.perform(patch("/api/books/11/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READING"));
    }

    @Test
    void invalidInputsAndMissingBooksReturnClean400And404() throws Exception {
        mockMvc.perform(get("/api/books/999999/similar"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());

        mockMvc.perform(get("/api/recommendations/next?model=invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \",\"author\":\"Test\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void prometheusActuatorEndpointIsExposed() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("jvm_")));
    }
}
