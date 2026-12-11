package ru.local.parser.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_product_url", columnList = "url", unique = true),
        @Index(name = "idx_product_price", columnList = "price")
})
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String url;

    private String title;
    private Long price;

    @Column(length = 2048)
    private String description;

    private String publishedDate;
    private LocalDateTime parsedAt;
}