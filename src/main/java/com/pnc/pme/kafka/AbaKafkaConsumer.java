package com.pnc.pme.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pnc.pme.constant.Constants;
import com.pnc.pme.mapper.AbaMapper;
import com.pnc.pme.model.domain.AbaDocument;
import com.pnc.pme.model.domain.ConfigDocument;
import com.pnc.pme.prs.Aba;
import com.pnc.pme.repository.AbaRepository;
import com.pnc.pme.repository.ConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Same idea as the customer consumer but for ABA records, keyed by routing number +
 * payment type + version.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AbaKafkaConsumer {

    private final ObjectMapper objectMapper;
    private final AbaMapper mapper;
    private final AbaRepository repository;
    private final ConfigRepository configRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${spring.kafka.topics.dead-letter}")
    private String deadLetterTopic;

    @KafkaListener(topics = "${spring.kafka.topics.aba}",
            containerFactory = "kafkaListenerContainerFactory")
    public void consume(String message, Acknowledgment ack) {
        try {
            Aba aba = objectMapper.readValue(message, Aba.class);
            ConfigDocument config = configRepository.findById(Constants.CONFIG_DOCUMENT_ID).orElse(null);
            if (config == null || config.getAbaActiveVersion() == null) {
                log.warn("No active ABA version yet; skipping ABA event");
                ack.acknowledge();
                return;
            }
            Integer activeVersion = config.getAbaActiveVersion();
            upsert(aba, activeVersion);
            if (config.isAbaRefreshInProgress()) {
                upsert(aba, activeVersion + 1);
            }
            ack.acknowledge();
        } catch (Exception ex) {
            log.error("Malformed ABA message; routing to dead letter", ex);
            kafkaTemplate.send(deadLetterTopic, message);
            ack.acknowledge();
        }
    }

    private void upsert(Aba aba, Integer version) {
        AbaDocument doc = mapper.toInternal(aba, version);
        repository.save(doc);
    }
}
