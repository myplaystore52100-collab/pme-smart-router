package com.pnc.pme.model.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One holiday date, versioned the same way as ABA and customer data.
 *
 * The business key is country + date + version (that's what we look up by), so the _id is
 * built from those. prsId is the source record id from PRS, kept for traceability only - we
 * never look up by it, since a routing check only ever asks "is this date a holiday".
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "holiday_calendar")
public class Holiday {

    @Id
    private String id;

    private String date;          // yyyy-MM-dd
    private String country;       // isoCountryCode, e.g. US
    private Integer version;

    private String prsId;         // PRS record id (reference only)
    private String dayOfWeek;
}
