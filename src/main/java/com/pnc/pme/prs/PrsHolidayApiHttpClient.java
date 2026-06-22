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
 * Calls the PRS holiday API. Same shape as the ABA client: get an OAuth2 client-credentials
 * token, then one GET that returns the holiday list for the country. The response carries a
 * few years of holidays in one page, so there's no paging to do.
 *
 * Note: this reuses the same OAuth2 token endpoint and credentials as the ABA API (same PRS
 * gateway). If PRS issues separate credentials for the holiday API, split these in config.
 */
@Slf4j
@Component
public class PrsHolidayApiHttpClient implements PrsHolidayApiClient {

    private final PrsProperties prsProperties;
    private final RestClient restClient;

    public PrsHolidayApiHttpClient(PrsProperties prsProperties) {
        this.prsProperties = prsProperties;
        this.restClient = RestClient.create();
    }

    @Override
    public List<HolidayBean> fetchAll() {
        PrsProperties.HolidayApi api = prsProperties.holidayApi();
        String token = fetchToken();

        String uri = UriComponentsBuilder.fromHttpUrl(api.host() + api.endpoint())
                .queryParam("country", api.country())
                .toUriString();

        HolidayResponse response = restClient.get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .body(HolidayResponse.class);

        if (response == null || response.getListBeans() == null) {
            log.warn("Holiday API returned no records");
            return Collections.emptyList();
        }
        log.info("Fetched {} holiday records from API", response.getListBeans().size());
        return response.getListBeans();
    }

    // Reuses the ABA API OAuth2 client-credentials setup (same PRS gateway).
    private String fetchToken() {
        PrsProperties.AbaApi aba = prsProperties.abaApi();
        String basic = Base64.getEncoder().encodeToString(
                (aba.clientId() + ":" + aba.clientSecret()).getBytes(StandardCharsets.UTF_8));

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");

        @SuppressWarnings("unchecked")
        Map<String, Object> body = restClient.post()
                .uri(aba.tokenUrl())
                .header(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);

        if (body == null || body.get("access_token") == null) {
            throw new IllegalStateException("Failed to obtain PRS access token for holiday API");
        }
        return body.get("access_token").toString();
    }
}
