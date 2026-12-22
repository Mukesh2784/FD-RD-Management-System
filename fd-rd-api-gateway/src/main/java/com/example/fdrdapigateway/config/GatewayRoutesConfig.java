package com.example.fdrdapigateway.config;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouterFunction<ServerResponse> productRateRoutes(
            @Value("${services.product-rate.url}") String productRateUrl) {
        return route("product-rate-service")
                .route(path("/api/v1/auth/**")
                                .or(path("/api/v1/deposit-products/**"))
                                .or(path("/api/v1/rate-versions/**")),
                        http())
                .before(uri(productRateUrl))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> depositAccountRoutes(
            @Value("${services.deposit-account.url}") String depositAccountUrl) {
        return route("deposit-account-service")
                .route(path("/api/v1/deposit-accounts/**"),
                        http())
                .before(uri(depositAccountUrl))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> customerRoutes(
            @Value("${services.customer.url}") String customerUrl) {
        return route("customer-service")
                .route(path("/api/v1/customers/**"),
                        http())
                .before(uri(customerUrl))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> maturityRoutes(
            @Value("${services.maturity.url}") String maturityUrl) {
        return route("interest-maturity-service")
                .route(path("/api/v1/maturity/**"),
                        http())
                .before(uri(maturityUrl))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> transactionRoutes(
            @Value("${services.transaction.url}") String transactionUrl) {
        return route("transaction-payment-service")
                .route(path("/api/v1/transactions/**"),
                        http())
                .before(uri(transactionUrl))
                .build();
    }
}
