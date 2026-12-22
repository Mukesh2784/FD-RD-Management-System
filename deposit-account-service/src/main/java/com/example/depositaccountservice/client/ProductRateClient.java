package com.example.depositaccountservice.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class ProductRateClient {

    private final RestClient restClient;

    public ProductRateClient(RestClient.Builder builder, @Value("${services.product-rate.base-url}") String url) {
        this.restClient=builder.baseUrl(url).build();
    }

    public ProductInfo product(String code,String token) {

        try {
            ProductInfo value=restClient.get().uri("/api/v1/deposit-products/{code}",code)
                .headers(h -> h.setBearerAuth(token)).retrieve().body(ProductInfo.class);

            if(value == null)
             throw new IllegalStateException("Empty product response");
            return value;
        } catch(RestClientResponseException e) {
            throw new UpstreamException("Product lookup failed",e.getStatusCode().value());
        } catch(RestClientException e) {
            throw new UpstreamException("Product & Rate Service unavailable",503);
        }
    }

    public RateInfo applicable(String productCode,String segment,String currency,BigDecimal amount,
                               int tenure,LocalDate date,String token) {
        try {
            String uri = UriComponentsBuilder.fromPath("/api/v1/rate-versions/applicable")
                .queryParam("productCode",productCode).queryParam("customerSegment",segment)
                .queryParam("currency",currency).queryParam("amount",amount)
                .queryParam("tenureMonths",tenure).queryParam("asOfDate",date).build().toUriString();
            RateInfo value=restClient.get().uri(uri).headers(h -> h.setBearerAuth(token))
                .retrieve().body(RateInfo.class);
            if(value==null) throw new IllegalStateException("Empty rate response");
            return value;
        } catch(RestClientResponseException e) {
            throw new UpstreamException("Applicable rate lookup failed",e.getStatusCode().value());
        } catch(RestClientException e) {
            throw new UpstreamException("Product & Rate Service unavailable",503);
        }
    }

    public record ProductInfo(String productCode,String productType,Boolean active,
        BigDecimal minDepositAmount,BigDecimal maxDepositAmount,Integer minTenureMonths,Integer maxTenureMonths) {
    }

    public record RateInfo(Long id,BigDecimal annualInterestRate,String approvalStatus) {
    }

    public static class UpstreamException extends RuntimeException {
        private final int status;
        public UpstreamException(String message,int status){super(message+" (upstream HTTP "+status+")");this.status=status;}
        public int getStatus(){return status;}
    }
}
