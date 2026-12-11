package vn.nextech.repository.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.nextech.entity.ProductReviewEntity;

import java.util.List;

public interface ProductReviewJpaRepository extends JpaRepository<ProductReviewEntity, Long> {
    List<ProductReviewEntity> findByProduct_IdAndStatusOrderByCreatedAtDesc(
            Integer productId, String status);
}
