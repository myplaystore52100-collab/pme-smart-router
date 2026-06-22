package com.pnc.pme.service;

import com.pnc.pme.constant.Constants;
import com.pnc.pme.mapper.AbaMapper;
import com.pnc.pme.model.domain.AbaDocument;
import com.pnc.pme.model.domain.ConfigDocument;
import com.pnc.pme.prs.Aba;
import com.pnc.pme.prs.PrsAbaApiClient;
import com.pnc.pme.repository.AbaRepository;
import com.pnc.pme.repository.ConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Full reload of ABA data from the PRS API. Same approach as the customer refresh: build a
 * new version, flip to it, drop the old one.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AbaRefreshService {

    private final ConfigRepository configRepository;
    private final AbaRepository abaRepository;
    private final PrsAbaApiClient prsAbaApiClient;
    private final AbaMapper mapper;
    private final RefreshLockService lockService;
    private final CleanupService cleanupService;

    public int refresh() {
        lockService.acquire("aba-refresh");
        ConfigDocument config = loadOrInitConfig();
        Integer oldVersion = config.getAbaActiveVersion();
        int newVersion = (oldVersion == null ? 0 : oldVersion) + 1;
        try {
            config.setAbaRefreshInProgress(true);
            configRepository.save(config);

            List<Aba> records = prsAbaApiClient.fetchAll();
            List<AbaDocument> mapped = records.stream()
                    .map(aba -> mapper.toInternal(aba, newVersion))
                    .toList();
            // ~10k small docs. Write in batches so a single Mongo op isn't shipping the lot at once.
            int batchSize = 1000;
            for (int i = 0; i < mapped.size(); i += batchSize) {
                abaRepository.saveAll(mapped.subList(i, Math.min(i + batchSize, mapped.size())));
            }

            config.setAbaActiveVersion(newVersion);
            config.setAbaRefreshInProgress(false);
            configRepository.save(config);

            cleanupService.deleteAbaVersion(oldVersion);
            log.info("ABA refresh complete: loaded {} as version {}", mapped.size(), newVersion);
            return mapped.size();
        } catch (RuntimeException ex) {
            config.setAbaRefreshInProgress(false);
            configRepository.save(config);
            cleanupService.deleteAbaVersion(newVersion);
            log.error("ABA refresh failed; old version {} stays active", oldVersion, ex);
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
