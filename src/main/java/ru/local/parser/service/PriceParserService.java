package ru.local.parser.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.observation.annotation.Observed;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import ru.local.parser.config.ParserProperties;
import ru.local.parser.dto.ProductDto;
import ru.local.parser.entity.Product;
import ru.local.parser.parser.JsoupProductParser;
import ru.local.parser.repository.ProductRepository;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.springframework.core.task.AsyncTaskExecutor;

@Slf4j
@Service
public class PriceParserService {
    private final JsoupProductParser parser;
    private final ProductRepository repository;
    private final ParserProperties props;
    private final ProductStorageService storageService;
    private final MeterRegistry meterRegistry;

    private final AsyncTaskExecutor executor;

    public PriceParserService(JsoupProductParser parser,
                              ProductRepository repository,
                              ParserProperties props,
                              ProductStorageService storageService,
                              MeterRegistry meterRegistry,
                              @Qualifier("parserExecutor") AsyncTaskExecutor executor) {
        this.parser = parser;
        this.repository = repository;
        this.props = props;
        this.storageService = storageService;
        this.meterRegistry = meterRegistry;
        this.executor = executor;
    }

    @Observed(name = "parser.catalog", contextualName = "parse catalog")
    public List<ProductDto> parseCatalog(String catalogUrl) {
        Timer.Sample catalogSample = Timer.start(meterRegistry);
        meterRegistry.counter("parser.catalog.started").increment();
        try {
            log.info("[API] Старт парсинга каталога: {}", catalogUrl);
            List<String> urls = parser.extractProductLinks(catalogUrl);
            meterRegistry.counter("parser.products.discovered").increment(urls.size());

            List<CompletableFuture<ProductDto>> futures = urls.stream()
                    .map(url -> CompletableFuture.supplyAsync(() -> safeParse(url), executor))
                    .toList();

            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
            List<ProductDto> parsedDtos = futures.stream()
                    .map(CompletableFuture::join)
                    .toList();

            storageService.saveProducts(parsedDtos);
            return parsedDtos;
        } catch (Exception e) {
            meterRegistry.counter("parser.catalog.errors").increment();
            log.error("[API] Ошибка парсинга каталога", e);
            throw new IllegalStateException("Не удалось обработать каталог", e);
        } finally {
            catalogSample.stop(meterRegistry.timer("parser.catalog.duration"));
        }
    }

    private ProductDto safeParse(String url) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            if (props.getPoliteDelayMs() > 0) {
                Thread.sleep(props.getPoliteDelayMs());
            }
            ProductDto dto = parser.parseProduct(url);
            if (dto.getError() == null) {
                meterRegistry.counter("parser.products.success").increment();
            } else {
                meterRegistry.counter("parser.products.errors").increment();
            }
            return dto;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            meterRegistry.counter("parser.products.errors").increment();
            return ProductDto.builder().url(url).error("Parsing interrupted").build();
        } catch (Exception e) {
            meterRegistry.counter("parser.products.errors").increment();
            log.warn("Ошибка парсинга URL {}: {}", url, e.toString());
            return ProductDto.builder().url(url).error(e.getMessage()).build();
        } finally {
            sample.stop(meterRegistry.timer("parser.product.duration"));
        }
    }

    /** Database filtering and sorting are delegated to SQL instead of loading the whole table. */
    public List<Product> filterProductsByPrice(Long minPrice, boolean sortDescending) {
        if (sortDescending) {
            return repository.findByPriceGreaterThanOrderByPriceDesc(minPrice);
        }
        return repository.findByPriceGreaterThanOrderByPriceAsc(minPrice);
    }
}
