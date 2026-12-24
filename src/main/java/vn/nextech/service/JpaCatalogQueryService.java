package vn.nextech.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.entity.ProductEntity;
import vn.nextech.model.Product;
import vn.nextech.repository.jpa.ProductJpaRepository;

import java.math.BigDecimal;

@Service
@Transactional(readOnly = true)
public class JpaCatalogQueryService {
    private final ProductJpaRepository products;

    public JpaCatalogQueryService(ProductJpaRepository products) {
        this.products = products;
    }

    public Page<Product> search(String keyword, Integer categoryId,
                                Long minPrice, Long maxPrice, Pageable pageable) {
        BigDecimal min = minPrice == null ? null : BigDecimal.valueOf(minPrice);
        BigDecimal max = maxPrice == null ? null : BigDecimal.valueOf(maxPrice);

        return products.searchCatalog(normalize(keyword), categoryId, min, max, pageable)
            .map(this::toCatalogModel);
    }

    private String normalize(String keyword) {
        if (keyword == null || keyword.isBlank()) return null;
        String value = keyword.trim();
        return value.length() > 100 ? value.substring(0, 100) : value;
    }

    private Product toCatalogModel(ProductEntity entity) {
        return new Product(
            entity.getId(),
            entity.getSku(),
            entity.getName(),
            entity.getCategory().getId(),
            entity.getCategory().getName(),
            entity.getDescription(),
            entity.getSpecifications(),
            entity.getImage(),
            entity.getCurrentPrice().longValueExact(),
            entity.getStock(),
            entity.isFeatured(),
            entity.isActive(),
            entity.getPrice().longValueExact(),
            entity.getActiveDiscountPercent()
        );
    }
}
