package com.pnc.pme.prs;

import com.pnc.pme.config.PrsProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Reads the PRS customer-profile Oracle view. The view's column aliases line up with the
 * DTO field names, so JdbcClient maps each row straight onto PrsCustomerProfileDto.
 *
 * The view name comes from config (prs.datasource.customer-profile-view) so it can be
 * pointed at the real view once PRS finalises it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PrsCustomerProfileJdbcClient implements PrsCustomerProfileClient {

    private final JdbcClient jdbcClient;
    private final PrsProperties prsProperties;

    @Override
    public List<PrsCustomerProfileDto> fetchAll() {
        String view = prsProperties.datasource().customerProfileView();
        log.info("Reading customer profiles from view {}", view);
        return jdbcClient.sql("SELECT * FROM " + view)
                .query(PrsCustomerProfileDto.class)
                .list();
    }
}
