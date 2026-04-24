package re.cntt.ss14.session14_bai4;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InventoryReservationService {

    private final ProductRepository productRepository;
    private final InventoryReservationRepository reservationRepository;

    @Transactional
    public Long reserve(Long productId, int quantity) {
        Product product = productRepository.findByIdForUpdate(productId);
        if (product == null) {
            throw new RuntimeException("Product not found");
        }
        if (product.getStock() < quantity) {
            throw new RuntimeException("Out of stock");
        }
        product.setStock(product.getStock() - quantity);
        productRepository.save(product);
        InventoryReservation res = new InventoryReservation();
        res.setProduct(product);
        res.setQuantity(quantity);
        res.setStatus(Status.ACTIVE);
        res.setExpiredAt(LocalDateTime.now().plusMinutes(15));
        InventoryReservation saved = reservationRepository.save(res);
        return saved.getId();
    }

    @Transactional
    public void confirm(Long reservationId) {
        InventoryReservation res = reservationRepository.findByIdForUpdate(reservationId);
        if (res == null) {
            throw new RuntimeException("Reservation not found");
        }
        if (res.getStatus() != Status.ACTIVE) {
            return;
        }
        if (res.getExpiredAt().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("Reservation expired");
        }
        res.setStatus(Status.CONFIRMED);
        reservationRepository.save(res);
    }

    @Transactional
    public void cancel(Long reservationId) {
        InventoryReservation res = reservationRepository.findByIdForUpdate(reservationId);
        if (res == null) {
            throw new RuntimeException("Reservation not found");
        }
        if (res.getStatus() != Status.ACTIVE) {
            return;
        }
        Product product = res.getProduct();
        product = productRepository.findByIdForUpdate(product.getId());
        product.setStock(product.getStock() + res.getQuantity());
        productRepository.save(product);
        res.setStatus(Status.RELEASED);
        reservationRepository.save(res);
    }

    @Scheduled(fixedRate = 60000)
    public void releaseExpired() {
        List<InventoryReservation> expired = reservationRepository.findByStatusAndExpiredAtBefore(Status.ACTIVE, LocalDateTime.now());
        for (InventoryReservation res : expired) {
            try {
                releaseOne(res.getId());
            } catch (Exception e) {
                System.err.println("Failed to release reservation: " + res.getId());
            }
        }
    }

    @Transactional
    public void releaseOne(Long reservationId) {
        InventoryReservation res = reservationRepository.findByIdForUpdate(reservationId);
        if (res == null) {
            throw new RuntimeException("Reservation not found");
        }
        if (res.getStatus() != Status.ACTIVE) {
            return;
        }
        Product product = res.getProduct();
        product = productRepository.findByIdForUpdate(product.getId());
        product.setStock(product.getStock() + res.getQuantity());
        productRepository.save(product);
        res.setStatus(Status.RELEASED);
        reservationRepository.save(res);
    }
}
