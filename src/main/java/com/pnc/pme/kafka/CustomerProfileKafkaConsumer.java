package com.pnc.pme.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pnc.pme.constant.Constants;
import com.pnc.pme.mapper.CustomerProfileMapper;
import com.pnc.pme.model.domain.ConfigDocument;
import com.pnc.pme.model.domain.CustomerProfile;
import com.pnc.pme.prs.PrsCustomerProfileDto;
import com.pnc.pme.repository.ConfigRepository;
import com.pnc.pme.repository.CustomerProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Keeps customer profiles current between refreshes. Each event is upserted into the active
 * version - and into the version being built too, if a refresh is running, so we don't lose
 * an update mid-refresh. Anything that won't deserialize goes to the dead-letter topic so
 * one bad message doesn't wedge the consumer.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CustomerProfileKafkaConsumer {

    private final ObjectMapper objectMapper;
    private final CustomerProfileMapper mapper;
    private final CustomerProfileRepository repository;
    private final ConfigRepository configRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${spring.kafka.topics.dead-letter}")
    private String deadLetterTopic;

    @KafkaListener(topics = "${spring.kafka.topics.customer-profile}",
            containerFactory = "kafkaListenerContainerFactory")
    public void consume(String message, Acknowledgment ack) {
        try {
            PrsCustomerProfileDto dto = objectMapper.readValue(message, PrsCustomerProfileDto.class);
            ConfigDocument config = configRepository.findById(Constants.CONFIG_DOCUMENT_ID).orElse(null);
            if (config == null || config.getCustomerProfileActiveVersion() == null) {
                log.warn("No active version yet; skipping customer profile event");
                ack.acknowledge();
                return;
            }
            Integer activeVersion = config.getCustomerProfileActiveVersion();
            upsert(dto, activeVersion);
            if (config.isCustomerProfileRefreshInProgress()) {
                upsert(dto, activeVersion + 1); // dual-write into the version being built
            }
            ack.acknowledge();
        } catch (Exception ex) {
            log.error("Malformed customer profile message; routing to dead letter", ex);
            kafkaTemplate.send(deadLetterTopic, message);
            ack.acknowledge();
        }
    }

    private void upsert(PrsCustomerProfileDto dto, Integer version) {
        CustomerProfile profile = mapper.toInternal(dto, version);
        repository.save(profile);
    }
}
