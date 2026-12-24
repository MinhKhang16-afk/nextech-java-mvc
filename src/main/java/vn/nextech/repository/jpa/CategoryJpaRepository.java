package vn.nextech.repository.jpa;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.nextech.entity.CategoryEntity;

import java.util.List;

public interface CategoryJpaRepository extends JpaRepository<CategoryEntity, Integer> {
    List<CategoryEntity> findByActiveTrueOrderBySortOrderAsc();
    Page<CategoryEntity> findByActiveTrue(Pageable pageable);
}
