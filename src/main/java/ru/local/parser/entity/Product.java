package ru.local.parser.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_product_url", columnList = "url", unique = true),
        @Index(name = "idx_product_price", columnList = "price")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Product {
    @Id
    @SequenceGenerator(name = "product_seq", sequenceName = "product_seq", allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_seq")
    private Long id;

    @Column(nullable = false, length = 2048)
    private String url;

    private String title;
    private Long price;

    @Column(length = 2048)
    private String description;

    private String publishedDate;
    private LocalDateTime parsedAt;
}
