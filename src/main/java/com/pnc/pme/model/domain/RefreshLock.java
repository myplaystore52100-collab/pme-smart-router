package com.pnc.pme.model.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Distributed lock document. The presence of the document means a refresh is running.
 * A TTL index on createdAt auto-expires a stuck lock.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "refresh_lock")
public class RefreshLock {

    @Id
    private String id;

    private String owner;
    private Instant createdAt;
}
