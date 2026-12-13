package ru.local.parser.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.local.parser.dto.ProductDto;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class FileStorageService {
    private static final int QUEUE_CAPACITY = 1_000;
    private static final String FILE_NAME = "products.txt";

    private final BlockingQueue<ProductDto> queue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final MeterRegistry meterRegistry;
    private Thread writerThread;

    public FileStorageService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        meterRegistry.gauge("parser.file.queue.size", queue, BlockingQueue::size);
    }

    @PostConstruct
    public void init() {
        writerThread = new Thread(this::writerLoop, "product-file-writer");
        writerThread.setDaemon(true);
        writerThread.start();
    }

    public void saveToFileAsync(ProductDto product) {
        if (!queue.offer(product)) {
            meterRegistry.counter("parser.file.queue.dropped").increment();
            log.warn("Очередь записи заполнена; товар не добавлен в файл: {}", product.getUrl());
        }
    }

    private void writerLoop() {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(FILE_NAME, true))) {
            while (running.get() || !queue.isEmpty()) {
                ProductDto product = queue.poll(500, TimeUnit.MILLISECONDS);
                if (product == null) continue;
                writer.write(String.valueOf(product.getTitle()));
                writer.write(" | ");
                writer.write(String.valueOf(product.getPrice()));
                writer.write(" | ");
                writer.write(String.valueOf(product.getUrl()));
                writer.newLine();
            }
            writer.flush();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            meterRegistry.counter("parser.file.write.errors").increment();
            log.error("Ошибка записи products.txt", e);
        }
    }

    @PreDestroy
    public void shutdown() {
        running.set(false);
        if (writerThread != null) {
            try {
                writerThread.join(5_000);
                if (writerThread.isAlive()) writerThread.interrupt();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
