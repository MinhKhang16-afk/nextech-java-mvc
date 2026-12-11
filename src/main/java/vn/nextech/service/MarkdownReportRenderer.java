package vn.nextech.service;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Converts model-generated GitHub Flavored Markdown into a restricted HTML
 * subset suitable for rendering in the admin report page.
 */
@Component
public class MarkdownReportRenderer {
    private static final List<Extension> EXTENSIONS = List.of(
        TablesExtension.builder().maxCells(10_000).build()
    );

    private static final Parser PARSER = Parser.builder()
        .extensions(EXTENSIONS)
        .build();

    private static final HtmlRenderer HTML_RENDERER = HtmlRenderer.builder()
        .extensions(EXTENSIONS)
        .build();

    private static final Safelist REPORT_SAFELIST = new Safelist()
        .addTags(
            "a", "blockquote", "br", "code", "del", "em", "h1", "h2", "h3",
            "h4", "h5", "h6", "hr", "li", "ol", "p", "pre", "s", "strong",
            "table", "tbody", "td", "th", "thead", "tfoot", "tr", "ul"
        )
        .addAttributes("a", "href", "title")
        .addProtocols("a", "href", "http", "https", "mailto")
        .addAttributes("th", "align")
        .addAttributes("td", "align");

    public String render(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }

        String renderedHtml = HTML_RENDERER.render(PARSER.parse(markdown));
        return Jsoup.clean(
            renderedHtml,
            "",
            REPORT_SAFELIST,
            new org.jsoup.nodes.Document.OutputSettings().prettyPrint(false)
        );
    }
}
