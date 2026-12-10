package com.projectlab.queue;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:sqlite:target/smart-queue-test.db?busy_timeout=10000&transaction_mode=IMMEDIATE"
})
class QueueApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private QueueService queueService;

    @BeforeEach
    void clearCustomers() {
        jdbcTemplate.update("DELETE FROM customers");
        jdbcTemplate.update("DELETE FROM sqlite_sequence WHERE name = 'customers'");
    }

    @Test
    void createsListsAndReturnsQueuePosition() throws Exception {
        mockMvc.perform(post("/api/queue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ali"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Ali")))
                .andExpect(jsonPath("$.status", is("Waiting")))
                .andExpect(jsonPath("$.position", is(1)));

        mockMvc.perform(post("/api/queue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Leyla"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/queue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(2)));

        mockMvc.perform(get("/api/queue/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position", is(2)));
    }

    @Test
    void callsNextAndMovesPreviousCustomerToCompleted() throws Exception {
        mockMvc.perform(post("/api/queue")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Ali"}
                        """));
        mockMvc.perform(post("/api/queue")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Leyla"}
                        """));

        mockMvc.perform(post("/api/queue/next"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Ali")))
                .andExpect(jsonPath("$.status", is("Serving")));

        mockMvc.perform(post("/api/queue/next"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Leyla")))
                .andExpect(jsonPath("$.status", is("Serving")));

        mockMvc.perform(get("/api/queue/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("Completed")));
    }

    @Test
    void rejectsBlankNameAndReturnsNotFoundForEmptyQueue() throws Exception {
        mockMvc.perform(post("/api/queue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/queue/next"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Queue is empty")));
    }

    @Test
    void deletesCustomer() throws Exception {
        mockMvc.perform(post("/api/queue")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Ali"}
                        """));

        mockMvc.perform(delete("/api/queue/1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/queue/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void simultaneousCallsGetDifferentCustomers() throws Exception {
        queueService.add("Ali");
        queueService.add("Leyla");
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                start.await();
                return queueService.callNext().orElseThrow().id();
            });
            var second = executor.submit(() -> {
                start.await();
                return queueService.callNext().orElseThrow().id();
            });

            start.countDown();
            Set<Long> calledIds = new HashSet<>();
            calledIds.add(first.get(10, TimeUnit.SECONDS));
            calledIds.add(second.get(10, TimeUnit.SECONDS));

            org.junit.jupiter.api.Assertions.assertEquals(2, calledIds.size());
        }
    }
}
