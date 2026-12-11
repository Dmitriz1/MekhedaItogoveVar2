package ru.local.parser.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.local.parser.config.ParserProperties;
import ru.local.parser.dto.ProductDto;
import ru.local.parser.entity.Product;
import ru.local.parser.parser.JsoupProductParser;
import ru.local.parser.repository.ProductRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PriceParserService {
    private final JsoupProductParser parser;
    private final ProductRepository repository;
    private final ParserProperties props;
    private final FileStorageService fileStorage;
    private final MeterRegistry meterRegistry;

    @Qualifier("parserExecutor")
    private final ExecutorService executor;

    public List<ProductDto> parseCatalog(String catalogUrl) {
        log.info("[API] Старт парсинга каталога");

        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            List<String> urls = parser.extractProductLinks(catalogUrl);

            List<CompletableFuture<ProductDto>> futures = urls.stream()
                    .map(url -> CompletableFuture.supplyAsync(() -> safeParse(url), executor))
                    .toList();

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            List<ProductDto> parsedDtos = futures.stream()
                    .map(CompletableFuture::join)
                    .toList();

            saveProducts(parsedDtos);

            return parsedDtos;

        } catch (Exception e) {
            log.error("[API] Ошибка: {}", e.getMessage());
            throw new RuntimeException(e);
        } finally {
            sample.stop(meterRegistry.timer("parser.catalog.duration"));
        }
    }

    @Transactional
    protected void saveProducts(List<ProductDto> parsedDtos) {
        long successCount = parsedDtos.stream().filter(dto -> dto.getError() == null).count();
        long errorCount = parsedDtos.size() - successCount;

        meterRegistry.counter("parser.products.success").increment(successCount);
        meterRegistry.counter("parser.products.errors").increment(errorCount);

        List<ProductDto> successfulDtos = parsedDtos.stream()
                .filter(dto -> dto.getError() == null)
                .toList();

        Set<String> existingUrls = repository.findAll().stream()
                .map(Product::getUrl)
                .collect(Collectors.toSet());

        List<Product> newProducts = successfulDtos.stream()
                .filter(dto -> !existingUrls.contains(dto.getUrl()))
                .map(ProductDto::toEntity)
                .toList();

        if (!newProducts.isEmpty()) {
            repository.saveAll(newProducts); // Пакетное сохранение
            meterRegistry.counter("parser.db.saved").increment(newProducts.size());
            log.info("[DB] Сохранено новых товаров: {}", newProducts.size());
        }

        successfulDtos.forEach(fileStorage::saveToFileAsync);
    }

    private ProductDto safeParse(String url) {
        try {
            Thread.sleep(props.getPoliteDelayMs());
            return parser.parseProduct(url);
        } catch (Exception e) {
            return ProductDto.builder().url(url).error(e.getMessage()).build();
        }
    }

    public List<Product> filterProductsInParallel(Long minPrice, boolean sortDescending) {
        List<Product> allProducts = repository.findAll();

        var stream = allProducts.parallelStream()
                .filter(p -> p.getPrice() != null && p.getPrice() >= minPrice);

        if (sortDescending) {
            stream = stream.sorted(Comparator.comparing(Product::getPrice).reversed());
        } else {
            stream = stream.sorted(Comparator.comparing(Product::getPrice));
        }

        return stream.collect(Collectors.toList());
    }
}