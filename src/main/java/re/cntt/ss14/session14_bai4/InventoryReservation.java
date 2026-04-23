package re.cntt.ss14.session14_bai4;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class InventoryReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long productId;
    private int quantity;

    @Enumerated(EnumType.STRING)
    private Status status;

    private LocalDateTime expiredAt;

    public enum Status {
        ACTIVE,
        CONFIRMED,
        RELEASED
    }
}
