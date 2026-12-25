package com.ltm.training.fixedandrecurring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {"com.ltm.training.fixedandrecurring", "com.bank.fd.auth"})
@EntityScan("com.bank.fd.auth.entity")
@EnableJpaRepositories("com.bank.fd.auth.repository")
public class FixedandRecurringDepositeApplication {

    public static void main(String[] args) {
        SpringApplication.run(FixedandRecurringDepositeApplication.class, args);
    }

}
