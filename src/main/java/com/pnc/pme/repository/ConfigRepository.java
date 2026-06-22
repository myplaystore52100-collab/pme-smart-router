package com.pnc.pme.repository;

import com.pnc.pme.model.domain.ConfigDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Access to the singleton config document tracking active versions.
 */
public interface ConfigRepository extends MongoRepository<ConfigDocument, String> {
}
