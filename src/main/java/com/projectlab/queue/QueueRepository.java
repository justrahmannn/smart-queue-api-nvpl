package com.projectlab.queue;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class QueueRepository {

    private static final String CUSTOMER_COLUMNS =
            "id, name, created_at, status";

    private static final RowMapper<QueueCustomer> CUSTOMER_ROW_MAPPER = (result, rowNumber) ->
            new QueueCustomer(
                    result.getLong("id"),
                    result.getString("name"),
                    Instant.ofEpochMilli(result.getLong("created_at")),
                    CustomerStatus.valueOf(result.getString("status")),
                    null);

    private final JdbcTemplate jdbcTemplate;

    public QueueRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public QueueCustomer add(String name) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        long createdAt = Instant.now().toEpochMilli();

        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO customers (name, created_at, status) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, name);
            statement.setLong(2, createdAt);
            statement.setString(3, CustomerStatus.WAITING.name());
            return statement;
        }, keyHolder);

        Number generatedId = keyHolder.getKey();
        if (generatedId == null) {
            throw new IllegalStateException("Database did not return the new customer id");
        }

        return findById(generatedId.longValue())
                .orElseThrow(() -> new IllegalStateException("New customer was not saved"));
    }

    public List<QueueCustomer> findWaiting() {
        return jdbcTemplate.query(
                "SELECT " + CUSTOMER_COLUMNS
                        + " FROM customers WHERE status = ? ORDER BY created_at, id",
                CUSTOMER_ROW_MAPPER,
                CustomerStatus.WAITING.name());
    }

    public Optional<QueueCustomer> findById(long id) {
        List<QueueCustomer> customers = jdbcTemplate.query(
                "SELECT " + CUSTOMER_COLUMNS + " FROM customers WHERE id = ?",
                CUSTOMER_ROW_MAPPER,
                id);
        if (customers.isEmpty()) {
            return Optional.empty();
        }

        QueueCustomer customer = customers.getFirst();
        if (customer.status() != CustomerStatus.WAITING) {
            return Optional.of(customer);
        }

        Integer position = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM customers
                WHERE status = ?
                  AND (created_at < ? OR (created_at = ? AND id <= ?))
                """,
                Integer.class,
                CustomerStatus.WAITING.name(),
                customer.createdAt().toEpochMilli(),
                customer.createdAt().toEpochMilli(),
                customer.id());
        return Optional.of(customer.withPosition(position));
    }

    public Optional<QueueCustomer> findNextWaiting() {
        List<QueueCustomer> customers = jdbcTemplate.query(
                "SELECT " + CUSTOMER_COLUMNS
                        + " FROM customers WHERE status = ? ORDER BY created_at, id LIMIT 1",
                CUSTOMER_ROW_MAPPER,
                CustomerStatus.WAITING.name());
        return customers.stream().findFirst();
    }

    public void completeCurrentCustomer() {
        jdbcTemplate.update(
                "UPDATE customers SET status = ? WHERE status = ?",
                CustomerStatus.COMPLETED.name(),
                CustomerStatus.SERVING.name());
    }

    public void markServing(long id) {
        jdbcTemplate.update(
                "UPDATE customers SET status = ? WHERE id = ?",
                CustomerStatus.SERVING.name(),
                id);
    }

    public boolean delete(long id) {
        return jdbcTemplate.update("DELETE FROM customers WHERE id = ?", id) > 0;
    }
}
