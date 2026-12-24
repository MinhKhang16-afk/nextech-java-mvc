package vn.nextech.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import vn.nextech.model.ProductReview;
import vn.nextech.model.ReviewSummary;
import vn.nextech.repository.ProductReviewRepository;

import java.util.List;
import java.util.Set;

@Service
public class ProductReviewService {
    private final ProductReviewRepository reviews;

    public ProductReviewService(ProductReviewRepository reviews) {
        this.reviews = reviews;
    }

    public void submit(long accountId, long orderId, long productId,
                       int rating, String title, String content) {
        if (accountId <= 0 || orderId <= 0 || productId <= 0) {
            throw new IllegalArgumentException("Thông tin đánh giá không hợp lệ.");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Số sao phải từ 1 đến 5.");
        }
        String safeTitle = title == null ? "" : title.trim();
        String safeContent = content == null ? "" : content.trim();
        if (safeTitle.length() < 3 || safeTitle.length() > 120) {
            throw new IllegalArgumentException("Tiêu đề đánh giá cần từ 3 đến 120 ký tự.");
        }
        if (safeContent.length() < 20 || safeContent.length() > 2000) {
            throw new IllegalArgumentException("Nội dung đánh giá cần từ 20 đến 2.000 ký tự.");
        }
        if (!reviews.hasCompletedPurchase(accountId, orderId, productId)) {
            throw new IllegalArgumentException(
                "Chỉ tài khoản đã mua và nhận hoàn tất sản phẩm này mới được đánh giá."
            );
        }
        try {
            reviews.insertPending(orderId, accountId, productId, rating, safeTitle, safeContent);
        } catch (DuplicateKeyException ex) {
            throw new IllegalArgumentException("Bạn đã gửi đánh giá cho sản phẩm trong đơn hàng này.", ex);
        }
    }

    public Set<Long> reviewedProductIds(long orderId, long accountId) {
        return reviews.reviewedProductIds(orderId, accountId);
    }

    public ReviewSummary summaryForProduct(long productId) {
        ReviewSummary summary = reviews.summaryForProduct(productId);
        return summary == null ? ReviewSummary.empty() : summary;
    }

    public List<ProductReview> approvedForProduct(long productId) {
        return reviews.approvedForProduct(productId);
    }

    public List<ProductReview> pendingReviews() {
        return reviews.pendingReviews();
    }

    public void approve(long reviewId) {
        moderate(reviewId, "DA_DUYET", null);
    }

    public void reject(long reviewId, String note) {
        String reason = note == null ? "" : note.trim();
        if (reason.length() > 255) {
            throw new IllegalArgumentException("Ghi chú kiểm duyệt tối đa 255 ký tự.");
        }
        moderate(reviewId, "TU_CHOI", reason.isBlank() ? null : reason);
    }

    private void moderate(long reviewId, String status, String note) {
        if (reviewId <= 0 || reviews.moderate(reviewId, status, note) != 1) {
            throw new IllegalArgumentException("Đánh giá không tồn tại hoặc đã được xử lý.");
        }
    }
}
