package ru.local.parser.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.local.parser.entity.Product;

import java.util.Collection;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findAllByUrlIn(Collection<String> urls);

    List<Product> findByPriceGreaterThanOrderByPriceAsc(Long minPrice);

    List<Product> findByPriceGreaterThanOrderByPriceDesc(Long minPrice);
}
