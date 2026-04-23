package re.cntt.ss14.session14_bai4;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InventoryReservationService {

    private final JdbcTemplate jdbc;

    @Transactional
    public Long reserve(Long productId, int quantity) {
        String lockSql = "SELECT stock FROM products WHERE id = ? FOR UPDATE";
        Integer stock = jdbc.queryForObject(lockSql, Integer.class, productId);
        if (stock == null) {
            throw new RuntimeException("Product not found");
        }
        if (stock < quantity) {
            throw new RuntimeException("Out of stock");
        }
        String updateStock = "UPDATE products SET stock = stock - ? WHERE id = ?";
        jdbc.update(updateStock, quantity, productId);
        String insertReservation = """
            INSERT INTO inventory_reservation(product_id, quantity, status, expired_at)
            VALUES (?, ?, 'ACTIVE', ?)
        """;
        LocalDateTime expiredAt = LocalDateTime.now().plusMinutes(15);
        jdbc.update(insertReservation,
                productId,
                quantity,
                Timestamp.valueOf(expiredAt)
        );
        Long reservationId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        return reservationId;
    }
    @Transactional
    public void confirm(Long reservationId) {

        String query = """
            SELECT status, expired_at
            FROM inventory_reservation
            WHERE id = ?
            FOR UPDATE
        """;

        Map<String, Object> row = jdbc.queryForMap(query, reservationId);

        String status = (String) row.get("status");
        LocalDateTime expiredAt = ((Timestamp) row.get("expired_at")).toLocalDateTime();

        // Idempotent
        if (!"ACTIVE".equals(status)) {
            return;
        }

        if (expiredAt.isBefore(LocalDateTime.now())) {
            throw new RuntimeException("Reservation expired");
        }

        String update = """
            UPDATE inventory_reservation
            SET status = 'CONFIRMED'
            WHERE id = ?
        """;

        jdbc.update(update, reservationId);
    }
    @Transactional
    public void cancel(Long reservationId) {

        String query = """
            SELECT product_id, quantity, status
            FROM inventory_reservation
            WHERE id = ?
            FOR UPDATE
        """;

        Map<String, Object> row = jdbc.queryForMap(query, reservationId);

        String status = (String) row.get("status");

        if (!"ACTIVE".equals(status)) {
            return;
        }

        Long productId = ((Number) row.get("product_id")).longValue();
        int quantity = ((Number) row.get("quantity")).intValue();

        // Lock product (nếu còn tồn tại)
        List<Map<String, Object>> products = jdbc.queryForList(
                "SELECT id FROM products WHERE id = ? FOR UPDATE", productId);

        if (!products.isEmpty()) {
            jdbc.update(
                    "UPDATE products SET stock = stock + ? WHERE id = ?",
                    quantity, productId
            );
        }

        jdbc.update(
                "UPDATE inventory_reservation SET status = 'RELEASED' WHERE id = ?",
                reservationId
        );
    }

    @Scheduled(fixedRate = 60000)
    public void releaseExpired() {

        String query = """
            SELECT id
            FROM inventory_reservation
            WHERE status = 'ACTIVE'
            AND expired_at < NOW()
            LIMIT 100
        """;

        List<Long> ids = jdbc.query(query,
                (rs, rowNum) -> rs.getLong("id"));

        for (Long id : ids) {
            try {
                releaseOne(id);
            } catch (Exception e) {
                // log lỗi nhưng không crash job
                System.err.println("Failed to release reservation: " + id);
            }
        }
    }

    @Transactional
    public void releaseOne(Long reservationId) {

        String query = """
            SELECT product_id, quantity, status
            FROM inventory_reservation
            WHERE id = ?
            FOR UPDATE
        """;
        Map<String, Object> row = jdbc.queryForMap(query, reservationId);
        String status = (String) row.get("status");
        if (!"ACTIVE".equals(status)) {
            return;
        }
        Long productId = ((Number) row.get("product_id")).longValue();
        int quantity = ((Number) row.get("quantity")).intValue();
        List<Map<String, Object>> products = jdbc.queryForList(
                "SELECT id FROM products WHERE id = ? FOR UPDATE", productId);

        if (!products.isEmpty()) {
            jdbc.update(
                    "UPDATE products SET stock = stock + ? WHERE id = ?",
                    quantity, productId
            );
        }
        jdbc.update(
                "UPDATE inventory_reservation SET status = 'RELEASED' WHERE id = ?",
                reservationId
        );
    }
}
