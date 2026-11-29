
package tn.demo.transaction_service.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

@Component
public class CustomerClient {

    private final RestClient restClient;

    public CustomerClient(
            @Qualifier("customerRestClient") RestClient restClient) {

        this.restClient = restClient;
    }

    // ================= GET CUSTOMER BY ID =================

    public Map getCustomerById(Long customerId) {

        if (customerId == null || customerId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid customer ID"
            );
        }

        try {

            Map customer = restClient.get()
                    .uri("/api/customers/{id}", customerId)
                    .retrieve()
                    .body(Map.class);

            if (customer == null || customer.isEmpty()) {

                throw new IllegalArgumentException(
                        "Customer not found"
                );
            }

            return customer;

        } catch (RestClientResponseException ex) {

            throw new IllegalArgumentException(
                    "Could not retrieve customer information",
                    ex
            );
        }
    }

    // ================= GET CUSTOMER BY PHONE =================

    public Map getCustomerByPhone(String phone) {

        try {

            Map customer = restClient.get()
                    .uri(
                            "/api/customers/internal/phone/{phone}",
                            phone
                    )
                    .retrieve()
                    .body(Map.class);

            if (customer == null ||
                    !(customer.get("customerId") instanceof Number)) {

                throw new IllegalArgumentException(
                        "Recipient customer not found"
                );
            }

            return customer;

        } catch (RestClientResponseException ex) {

            throw new IllegalArgumentException(
                    "Could not find recipient: "
                            + ex.getResponseBodyAsString()
            );
        }
    }

    // ================= VERIFY TRANSFER PIN =================

    public boolean verifyTransferPin(
            Long customerId,
            String pin) {

        if (customerId == null ||
                pin == null ||
                !pin.matches("\\d{4}")) {

            throw new IllegalArgumentException(
                    "Transfer PIN must contain exactly 4 digits"
            );
        }

        try {

            Map response = restClient.post()
                    .uri("/api/customers/internal/verify-transfer-pin")
                    .body(Map.of(
                            "customerId", customerId,
                            "pin", pin
                    ))
                    .retrieve()
                    .body(Map.class);

            return response != null &&
                    Boolean.TRUE.equals(response.get("valid"));

        } catch (RestClientResponseException ex) {

            throw new IllegalArgumentException(
                    "Transfer PIN verification failed: "
                            + ex.getResponseBodyAsString()
            );
        }
    }
}
