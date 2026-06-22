package com.pnc.pme.model.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Singleton document tracking active versions and refresh state for the read collections.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "config")
public class ConfigDocument {

    @Id
    private String id;

    private Integer customerProfileActiveVersion;
    private boolean customerProfileRefreshInProgress;
    private Integer abaActiveVersion;
    private boolean abaRefreshInProgress;
    private Integer holidayActiveVersion;
    private boolean holidayRefreshInProgress;
}
