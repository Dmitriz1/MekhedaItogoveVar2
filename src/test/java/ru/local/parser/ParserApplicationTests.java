package ru.local.parser;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import ru.local.parser.service.PriceParserService;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
class ParserApplicationTests {

    @Autowired
    private PriceParserService service;

    @Test
    void contextLoads() {
        assertNotNull(service);
    }

    @Test
    void testDatabaseFilterReturnsResult() {
        var result = service.filterProductsByPrice(10000L, true);
        assertNotNull(result);
    }
}