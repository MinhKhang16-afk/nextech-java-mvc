package vn.nextech.service;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import vn.nextech.repository.ProductReviewRepository;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class ProductReviewServiceTest {
    private final ProductReviewRepository repository = mock(ProductReviewRepository.class);
    private final ProductReviewService service = new ProductReviewService(repository);

    @Test
    void onlyCompletedPurchasesCanBeReviewed() {
        when(repository.hasCompletedPurchase(4L, 10L, 22L)).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
            () -> service.submit(4L, 10L, 22L, 5, "Sản phẩm tốt", "Tôi đã sử dụng và thấy sản phẩm rất ổn."));

        verify(repository, never()).insertPending(anyLong(), anyLong(), anyLong(),
            anyInt(), anyString(), anyString());
    }

    @Test
    void validReviewIsSubmittedForModeration() {
        when(repository.hasCompletedPurchase(4L, 10L, 22L)).thenReturn(true);

        assertDoesNotThrow(() -> service.submit(4L, 10L, 22L, 5,
            "Sản phẩm tốt", "Tôi đã sử dụng và thấy sản phẩm rất ổn."));

        verify(repository).insertPending(10L, 4L, 22L, 5,
            "Sản phẩm tốt", "Tôi đã sử dụng và thấy sản phẩm rất ổn.");
    }

    @Test
    void ratingOutsideOneToFiveIsRejected() {
        assertThrows(IllegalArgumentException.class,
            () -> service.submit(4L, 10L, 22L, 6, "Sản phẩm tốt", "Nội dung đánh giá hợp lệ và đủ độ dài."));
    }

    @Test
    void duplicateReviewHasFriendlyError() {
        when(repository.hasCompletedPurchase(4L, 10L, 22L)).thenReturn(true);
        doThrow(new DuplicateKeyException("duplicate"))
            .when(repository).insertPending(10L, 4L, 22L, 5,
                "Sản phẩm tốt", "Tôi đã sử dụng và thấy sản phẩm rất ổn.");

        assertThrows(IllegalArgumentException.class,
            () -> service.submit(4L, 10L, 22L, 5, "Sản phẩm tốt", "Tôi đã sử dụng và thấy sản phẩm rất ổn."));
    }
}
