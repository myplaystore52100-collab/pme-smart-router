package com.pnc.pme.service;

import com.pnc.pme.repository.AbaRepository;
import com.pnc.pme.repository.CustomerProfileRepository;
import com.pnc.pme.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Drops the old version's data after a refresh has flipped to the new one. Runs async -
 * by the time we get here nothing reads the old version, so there's no rush to block on it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CleanupService {

    private final CustomerProfileRepository customerProfileRepository;
    private final AbaRepository abaRepository;
    private final HolidayRepository holidayRepository;

    @Async
    public void deleteCustomerProfileVersion(Integer version) {
        if (version == null) {
            return;
        }
        customerProfileRepository.deleteByVersion(version);
        log.info("Deleted customer_profiles version {}", version);
    }

    @Async
    public void deleteAbaVersion(Integer version) {
        if (version == null) {
            return;
        }
        abaRepository.deleteByVersion(version);
        log.info("Deleted aba_data version {}", version);
    }

    @Async
    public void deleteHolidayVersion(Integer version) {
        if (version == null) {
            return;
        }
        holidayRepository.deleteByVersion(version);
        log.info("Deleted holiday_calendar version {}", version);
    }
}
