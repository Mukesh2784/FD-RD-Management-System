package com.example.transactionpaymentservice.client;

import java.math.BigDecimal;

import com.example.transactionpaymentservice.exception.UpstreamException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

@Component
public class DepositAccountClient {
    private final RestClient client;

    public DepositAccountClient(RestClient.Builder builder, @Value("${services.deposit-account.base-url}") String url) {
        client = builder.baseUrl(url).build();
    }

    public AccountSnapshot get(Long id, String token) {
        try {
            AccountSnapshot a = client.get().uri("/api/v1/deposit-accounts/{id}", id).headers(h -> h.setBearerAuth(token)).retrieve().body(AccountSnapshot.class);
            if (a == null)
             throw new UpstreamException("Empty deposit account response", 502);
            return a;
        } catch (RestClientResponseException e) {
            throw new UpstreamException("Deposit Account Service returned " + e.getStatusCode().value(), e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new UpstreamException("Deposit Account Service unavailable", 503);
        }
    }

    public record AccountSnapshot(Long id, String accountNumber, String customerId, String productType, String currency,
                                  BigDecimal amount, Integer tenureMonths, String status) {
    }


}
