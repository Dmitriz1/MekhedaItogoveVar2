package ru.local.parser.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import ru.local.parser.parser.JsoupProductParser;

import org.springframework.core.task.AsyncTaskExecutor;

@Slf4j
@Service
public class SimpleThreadService {
    private final JsoupProductParser parser;

    private final AsyncTaskExecutor parserExecutor;

    public SimpleThreadService(JsoupProductParser parser,
                               @Qualifier("parserExecutor") AsyncTaskExecutor parserExecutor) {
        this.parser = parser;
        this.parserExecutor = parserExecutor;
    }

    public void parseWithSimpleThreads(String url) {
        parserExecutor.submit(() -> {
            log.info("[Parser executor] Начат парсинг: {}", url);
            try {
                parser.parseProduct(url);
                log.info("[Parser executor] Парсинг завершён: {}", url);
            } catch (Exception e) {
                log.error("[Parser executor] Ошибка парсинга {}", url, e);
            }
        });
    }
}
