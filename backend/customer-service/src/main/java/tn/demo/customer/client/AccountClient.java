package tn.demo.customer.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AccountClient {

    private final RestClient restClient;
    private final String accountServiceUrl;

    public AccountClient(
            @Value("${account.service.url:http://account-service:8082}") String accountServiceUrl) {
        this.accountServiceUrl = accountServiceUrl;
        this.restClient = RestClient.create();
    }

    public void createDefaultAccount(Long customerId) {
        restClient.post()
                .uri(accountServiceUrl + "/api/accounts/internal/customer/" + customerId)
                .retrieve()
                .toBodilessEntity();
    }
}