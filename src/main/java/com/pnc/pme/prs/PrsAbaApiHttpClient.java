package com.pnc.pme.prs;

import com.pnc.pme.config.PrsProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Calls the PRS ABA API for a refresh. Gets an OAuth2 client-credentials token (Basic auth
 * on the token endpoint), then pulls the ABA records for the payment types we route to.
 *
 * The full set is around 10k small records and the API returns them all in one response
 * when you pass the payment types and no routing number, so there's no paging to do here.
 * We ask only for the payment types our routes use (from config), not the whole universe.
 */
@Slf4j
@Component
public class PrsAbaApiHttpClient implements PrsAbaApiClient {

    private final PrsProperties prsProperties;
    private final RestClient restClient;

    public PrsAbaApiHttpClient(PrsProperties prsProperties) {
        this.prsProperties = prsProperties;
        this.restClient = RestClient.create();
    }

    @Override
    public List<Aba> fetchAll() {
        PrsProperties.AbaApi api = prsProperties.abaApi();
        String token = fetchToken(api);

        String uri = UriComponentsBuilder.fromHttpUrl(api.host() + api.endpoint())
                .queryParam("paymentTypes", api.paymentTypes())
                .toUriString();

        AbaResponse response = restClient.get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .body(AbaResponse.class);

        if (response == null || response.getContent() == null) {
            log.warn("ABA API returned no content");
            return Collections.emptyList();
        }
        log.info("Fetched {} ABA records from API (totalElements {})",
                response.getContent().size(), response.getTotalElements());
        return response.getContent();
    }

    private String fetchToken(PrsProperties.AbaApi api) {
        String basic = Base64.getEncoder().encodeToString(
                (api.clientId() + ":" + api.clientSecret()).getBytes(StandardCharsets.UTF_8));

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");

        @SuppressWarnings("unchecked")
        Map<String, Object> body = restClient.post()
                .uri(api.tokenUrl())
                .header(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);

        if (body == null || body.get("access_token") == null) {
            throw new IllegalStateException("Failed to obtain ABA API access token");
        }
        return body.get("access_token").toString();
    }
}
