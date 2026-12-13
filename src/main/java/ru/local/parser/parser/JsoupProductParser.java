package ru.local.parser.parser;

import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;
import ru.local.parser.config.ParserProperties;
import ru.local.parser.dto.ProductDto;

import java.util.List;

@Component
@RequiredArgsConstructor
public class JsoupProductParser {
    private final ParserProperties props;
    private final HtmlFetchService htmlFetchService;
    private final ProductExtractionService extractionService;

    @Observed(name = "parser.extract-links", contextualName = "extracting catalog links")
    public List<String> extractProductLinks(String catalogUrl) {
        String html = htmlFetchService.fetch(catalogUrl);
        Document doc = Jsoup.parse(html == null ? "" : html, catalogUrl);
        return doc.select(props.getSelectors().getProductCardLink()).stream()
                .map(element -> element.absUrl("href"))
                .filter(href -> !href.isBlank())
                .distinct()
                .toList();
    }

    @Observed(name = "parser.parse-product", contextualName = "parsing one product")
    public ProductDto parseProduct(String url) {
        String html = htmlFetchService.fetch(url);
        return extractionService.extract(html, url);
    }
}
