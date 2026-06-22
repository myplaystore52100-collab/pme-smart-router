package com.pnc.pme.service;

import com.pnc.pme.constant.Constants;
import com.pnc.pme.mapper.HolidayMapper;
import com.pnc.pme.model.domain.ConfigDocument;
import com.pnc.pme.model.domain.Holiday;
import com.pnc.pme.prs.PrsHolidayApiClient;
import com.pnc.pme.repository.ConfigRepository;
import com.pnc.pme.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Full reload of the holiday calendar from the PRS holiday API. Works exactly like the ABA and
 * customer refreshes: build a new version, flip to it, drop the old one, all under the refresh
 * lock. We load everything the feed returns (it's a small rolling set of a few years) - no
 * filtering; each refresh is a clean slate.
 *
 * The one difference from ABA and customer data: there is no Kafka stream for holidays, so
 * there are no live updates between refreshes. Holidays change about once a year, so running
 * this refresh after a deploy and once a year is enough.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HolidayRefreshService {

    private final ConfigRepository configRepository;
    private final HolidayRepository holidayRepository;
    private final PrsHolidayApiClient prsHolidayApiClient;
    private final HolidayMapper mapper;
    private final RefreshLockService lockService;
    private final CleanupService cleanupService;

    public int refresh() {
        lockService.acquire("holiday-refresh");
        ConfigDocument config = loadOrInitConfig();
        Integer oldVersion = config.getHolidayActiveVersion();
        int newVersion = (oldVersion == null ? 0 : oldVersion) + 1;
        try {
            config.setHolidayRefreshInProgress(true);
            configRepository.save(config);

            List<Holiday> mapped = prsHolidayApiClient.fetchAll().stream()
                    .map(bean -> mapper.toInternal(bean, newVersion))
                    .filter(h -> StringUtils.hasText(h.getDate()))
                    .toList();

            holidayRepository.saveAll(mapped);

            config.setHolidayActiveVersion(newVersion);
            config.setHolidayRefreshInProgress(false);
            configRepository.save(config);

            cleanupService.deleteHolidayVersion(oldVersion);
            log.info("Holiday refresh complete: loaded {} as version {}", mapped.size(), newVersion);
            return mapped.size();
        } catch (RuntimeException ex) {
            config.setHolidayRefreshInProgress(false);
            configRepository.save(config);
            cleanupService.deleteHolidayVersion(newVersion);
            log.error("Holiday refresh failed; old version {} stays active", oldVersion, ex);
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
