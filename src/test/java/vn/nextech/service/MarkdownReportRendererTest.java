package vn.nextech.service;

import org.junit.jupiter.api.Test;
import org.jsoup.Jsoup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownReportRendererTest {
    private final MarkdownReportRenderer renderer = new MarkdownReportRenderer();

    @Test
    void rendersMarkdownTableAsHtmlTable() {
        String markdown = """
            ## Tổng quan

            | Chỉ tiêu | Kỳ này |
            |---|---:|
            | Doanh thu | 150.000.000 VND |
            """;

        String html = renderer.render(markdown);

        var document = Jsoup.parseBodyFragment(html);
        assertEquals(1, document.select("table").size());
        assertEquals("Chỉ tiêu", document.selectFirst("table thead th").text());
        assertEquals("150.000.000 VND", document.select("table tbody td").get(1).text());
    }

    @Test
    void removesUnsafeHtmlAndJavascriptLinks() {
        String markdown = """
            Báo cáo an toàn.

            <script>alert('xss')</script>

            [Liên kết xấu](javascript:alert('xss'))
            """;

        String html = renderer.render(markdown);

        assertFalse(html.toLowerCase().contains("<script"));
        assertFalse(html.toLowerCase().contains("javascript:"));
        assertTrue(html.contains("Báo cáo an toàn."));
    }

    @Test
    void returnsEmptyHtmlForBlankInput() {
        assertTrue(renderer.render("  ").isEmpty());
        assertTrue(renderer.render(null).isEmpty());
    }
}
