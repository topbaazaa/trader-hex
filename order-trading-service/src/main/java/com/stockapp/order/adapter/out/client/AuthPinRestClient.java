package com.stockapp.order.adapter.out.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockapp.order.application.port.out.PinVerificationClientPort;
import com.stockapp.order.domain.exception.OrderDomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

@Component
public class AuthPinRestClient implements PinVerificationClientPort {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public AuthPinRestClient(@Value("${clients.auth-service-url}") String url, ObjectMapper objectMapper) {
        this.restClient = RestClient.builder().baseUrl(url).build();
        this.objectMapper = objectMapper;
    }

    @Override
    public void verifyPin(String bearerToken, String pin) {
        try {
            VerifyRes res = restClient.post()
                    .uri("/api/auth/pin/verify")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("pin", pin == null ? "" : pin))
                    .retrieve()
                    .body(VerifyRes.class);
            if (res == null || !res.verified()) {
                throw new OrderDomainException("INVALID_PIN", "Trading PIN verification failed");
            }
        } catch (RestClientResponseException ex) {
            String code = "INVALID_PIN";
            String message = "Trading PIN verification failed";
            try {
                JsonNode node = objectMapper.readTree(ex.getResponseBodyAsString());
                if (node.has("code")) code = node.get("code").asText();
                if (node.has("message")) message = node.get("message").asText();
            } catch (Exception ignored) {}
            throw new OrderDomainException(code, message);
        }
    }

    private record VerifyRes(boolean verified) {}
}
