package vn.nextech.repository.jpa;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.nextech.entity.ProductEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ProductJpaRepository extends JpaRepository<ProductEntity, Integer> {
    // Query method naming convention.
    Page<ProductEntity> findByActiveTrue(Pageable pageable);

    Optional<ProductEntity> findBySku(String sku);

    List<ProductEntity> findByActiveTrueAndFeaturedTrue(Sort sort);

    List<ProductEntity> findByActiveTrueAndPriceGreaterThanEqualAndPriceLessThanEqualOrderByPriceAsc(
            BigDecimal minPrice, BigDecimal maxPrice);

    // JPQL search. The explicit count query keeps pagination correct with the category fetch join.
    @Query(
        value = """
            select p
            from ProductEntity p
            join fetch p.category c
            where p.active = true
              and c.active = true
              and (:keyword is null or :keyword = ''
                   or lower(p.name) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(p.description, '')) like lower(concat('%', :keyword, '%')))
              and (:categoryId is null or c.id = :categoryId)
              and (:minPrice is null or p.currentPrice >= :minPrice)
              and (:maxPrice is null or p.currentPrice <= :maxPrice)
            """,
        countQuery = """
            select count(p)
            from ProductEntity p
            join p.category c
            where p.active = true
              and c.active = true
              and (:keyword is null or :keyword = ''
                   or lower(p.name) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(p.description, '')) like lower(concat('%', :keyword, '%')))
              and (:categoryId is null or c.id = :categoryId)
              and (:minPrice is null or p.currentPrice >= :minPrice)
              and (:maxPrice is null or p.currentPrice <= :maxPrice)
            """
    )
    Page<ProductEntity> searchCatalog(
            @Param("keyword") String keyword,
            @Param("categoryId") Integer categoryId,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);

    // Native SQL query required by the course rubric.
    @Query(value = """
        SELECT COUNT(*)
        FROM san_pham
        WHERE trang_thai = 1 AND so_luong_ton > 0
        """, nativeQuery = true)
    long countActiveProductsInStock();
}
