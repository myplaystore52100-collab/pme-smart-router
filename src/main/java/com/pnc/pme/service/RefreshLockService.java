package com.pnc.pme.service;

import com.pnc.pme.constant.Constants;
import com.pnc.pme.exception.RefreshLockException;
import com.pnc.pme.model.domain.RefreshLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * A simple distributed lock so two instances can't refresh at once. We insert a doc with a
 * fixed _id; if it's already there the insert fails and we know a refresh is in flight.
 * A TTL index on the doc clears it if a run dies without releasing.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshLockService {

    private final MongoTemplate mongoTemplate;

    public void acquire(String owner) {
        try {
            mongoTemplate.insert(RefreshLock.builder()
                    .id(Constants.REFRESH_LOCK_ID)
                    .owner(owner)
                    .createdAt(Instant.now())
                    .build());
            log.info("Acquired refresh lock for {}", owner);
        } catch (DuplicateKeyException ex) {
            throw new RefreshLockException("A refresh is already in progress");
        }
    }

    public void release() {
        mongoTemplate.remove(
                org.springframework.data.mongodb.core.query.Query.query(
                        org.springframework.data.mongodb.core.query.Criteria.where("_id")
                                .is(Constants.REFRESH_LOCK_ID)),
                RefreshLock.class);
        log.info("Released refresh lock");
    }
}
