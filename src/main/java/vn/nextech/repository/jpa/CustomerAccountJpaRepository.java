package vn.nextech.repository.jpa;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.nextech.entity.CustomerAccountEntity;

import java.util.Optional;

public interface CustomerAccountJpaRepository extends JpaRepository<CustomerAccountEntity, Long> {
    Optional<CustomerAccountEntity> findByEmailIgnoreCase(String email);
    Page<CustomerAccountEntity> findByActiveTrue(Pageable pageable);
}
