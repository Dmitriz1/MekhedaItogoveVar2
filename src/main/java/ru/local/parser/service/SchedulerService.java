package ru.local.parser.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "parser.scheduled-filter.enabled", havingValue = "true")
public class SchedulerService {
    private final PriceParserService parserService;

    @Scheduled(initialDelayString = "${parser.scheduled-filter.initial-delay-ms:10000}",
            fixedDelayString = "${parser.scheduled-filter.fixed-delay-ms:60000}")
    public void runScheduledFilter() {
        try {
            var filtered = parserService.filterProductsByPrice(3_000L, true);
            log.info("Плановая проверка: найдено товаров {}", filtered.size());
        } catch (Exception e) {
            log.error("Ошибка плановой проверки товаров", e);
        }
    }
}
