package com.pnc.pme.service;

import com.pnc.pme.constant.Constants;
import com.pnc.pme.mapper.CustomerProfileMapper;
import com.pnc.pme.model.domain.ConfigDocument;
import com.pnc.pme.model.domain.CustomerProfile;
import com.pnc.pme.prs.PrsCustomerProfileClient;
import com.pnc.pme.prs.PrsCustomerProfileDto;
import com.pnc.pme.repository.ConfigRepository;
import com.pnc.pme.repository.CustomerProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Full reload of customer profiles from PRS. Loads everything as a new version, flips the
 * active pointer to it, then deletes the old version - so anything dropped from PRS
 * disappears here too. The lock stops two refreshes overlapping, and the in-progress flag
 * tells the Kafka consumer to write to both versions while we're building the new one.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerProfileRefreshService {

    private final ConfigRepository configRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final PrsCustomerProfileClient prsClient;
    private final CustomerProfileMapper mapper;
    private final RefreshLockService lockService;
    private final CleanupService cleanupService;

    public int refresh() {
        lockService.acquire("customer-profile-refresh");
        ConfigDocument config = loadOrInitConfig();
        Integer oldVersion = config.getCustomerProfileActiveVersion();
        int newVersion = (oldVersion == null ? 0 : oldVersion) + 1;
        try {
            config.setCustomerProfileRefreshInProgress(true);
            configRepository.save(config);

            List<PrsCustomerProfileDto> rows = prsClient.fetchAll();
            List<CustomerProfile> mapped = rows.stream()
                    .map(dto -> mapper.toInternal(dto, newVersion))
                    .toList();
            customerProfileRepository.saveAll(mapped);

            config.setCustomerProfileActiveVersion(newVersion);
            config.setCustomerProfileRefreshInProgress(false);
            configRepository.save(config);

            cleanupService.deleteCustomerProfileVersion(oldVersion);
            log.info("Customer profile refresh complete: loaded {} as version {}", mapped.size(), newVersion);
            return mapped.size();
        } catch (RuntimeException ex) {
            config.setCustomerProfileRefreshInProgress(false);
            configRepository.save(config);
            cleanupService.deleteCustomerProfileVersion(newVersion);
            log.error("Customer profile refresh failed; old version {} stays active", oldVersion, ex);
            throw ex;
        } finally {
            lockService.release();
        }
    }

    private ConfigDocument loadOrInitConfig() {
        return configRepository.findById(Constants.CONFIG_DOCUMENT_ID)
                .orElseGet(() -> ConfigDocument.builder().id(Constants.CONFIG_DOCUMENT_ID).build());
    }
}
