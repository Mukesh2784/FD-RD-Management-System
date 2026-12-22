package com.example.depositaccountservice.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Objects;

@Component
public class CustomerClient {

    private final RestClient restClient;

    public CustomerClient(
            RestClient.Builder builder,
            @Value("${services.customer.base-url}") String baseUrl) {
        this.restClient = builder
                .baseUrl(baseUrl)
                .build();
    }

    public CustomerEligibilityResponse checkEligibility(
            String customerId,
            String token) {
        try {
            CustomerEligibilityResponse response = restClient
                    .get()
                    .uri(
                            "/api/v1/customers/{customerCode}/eligibility", customerId)
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve()
                    .body(CustomerEligibilityResponse.class);
            if (response == null) {
                throw new IllegalStateException(
                        "Empty customer eligibility response");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw new ProductRateClient.UpstreamException(
                    "Customer eligibility lookup failed",
                    exception.getStatusCode().value()
            );
        } catch (RestClientException exception) {
            throw new ProductRateClient.UpstreamException(
                    "Customer Service is unavailable",
                    503);
        }
    }

    public record CustomerEligibilityResponse(
            String customerCode,
            Boolean eligible,
            Boolean active,
            String kycStatus,
            String reason
    ) {
    }
}
