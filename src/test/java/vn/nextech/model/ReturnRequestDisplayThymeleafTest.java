package vn.nextech.model;

import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import java.time.LocalDateTime;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReturnRequestDisplayThymeleafTest {
    @Test
    void thymeleafEvaluatesRequestTypeAndStatusLabelMethods() {
        ReturnRequest request = new ReturnRequest(
            1L, 10L, "DH-10", 20L,
            5, "NEXTECH Phone", 1,
            "BAO_HANH", "Sản phẩm bị lỗi.", "DANG_SUA_CHUA",
            null, false,
            LocalDateTime.of(2026, 12, 1, 10, 0),
            LocalDateTime.of(2026, 12, 1, 10, 0),
            "KHONG_NHAP_KHO", 0L, null
        );

        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(new StringTemplateResolver());
        Context context = new Context(Locale.forLanguageTag("vi"));
        context.setVariable("r", request);

        assertEquals(
            "<strong>Đang sửa tại xưởng</strong>",
            engine.process("<strong th:text=\"${r.statusLabel()}\">fallback</strong>", context)
        );
        assertEquals(
            "<strong>Bảo hành 1 tháng</strong>",
            engine.process("<strong th:text=\"${r.requestTypeLabel()}\">fallback</strong>", context)
        );
    }
}
