package vn.nextech.repository.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.nextech.entity.CustomerAddressEntity;

import java.util.List;

public interface CustomerAddressJpaRepository extends JpaRepository<CustomerAddressEntity, Long> {
    List<CustomerAddressEntity> findByAccount_IdOrderByDefaultAddressDescCreatedAtDesc(Long accountId);
}
