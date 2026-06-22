package com.pnc.pme.repository;

import com.pnc.pme.model.domain.AbaDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * ABA access. A routing number returns multiple records (one per payment type).
 */
public interface AbaRepository extends MongoRepository<AbaDocument, String> {

    List<AbaDocument> findByRoutingNumberAndVersion(String routingNumber, Integer version);

    void deleteByVersion(Integer version);
}
