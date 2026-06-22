package com.pnc.pme.repository;

import com.pnc.pme.model.domain.Holiday;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Holiday calendar access. Lookups are scoped to a version so they hit only the active set.
 */
public interface HolidayRepository extends MongoRepository<Holiday, String> {

    boolean existsByCountryAndDateAndVersion(String country, String date, Integer version);

    void deleteByVersion(Integer version);
}
