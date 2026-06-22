package com.pnc.pme.repository;

import com.pnc.pme.model.domain.CustomerProfile;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

/**
 * CustomerProfile access. Lookups are by customerId + active version.
 */
public interface CustomerProfileRepository extends MongoRepository<CustomerProfile, String> {

    Optional<CustomerProfile> findByCustomerIdAndVersion(String customerId, Integer version);

    void deleteByVersion(Integer version);
}
