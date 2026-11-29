
package tn.demo.transaction_service.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Component
public class AccountClient {

    private final RestClient restClient;

    public AccountClient(
            @Qualifier("accountRestClient") RestClient restClient) {

        this.restClient = restClient;
    }

    // ================= GET ACCOUNT =================

    public Map getAccount(String accountNumber) {

        if (accountNumber == null || accountNumber.isBlank()) {

            throw new IllegalArgumentException(
                    "Account number is required"
            );
        }

        try {

            Map account = restClient.get()
                    .uri(
                            "/api/accounts/{accountNumber}",
                            accountNumber
                    )
                    .retrieve()
                    .body(Map.class);

            if (account == null || account.isEmpty()) {

                throw new IllegalArgumentException(
                        "Account not found"
                );
            }

            return account;

        } catch (RestClientResponseException ex) {

            throw new IllegalArgumentException(
                    "Could not retrieve account information",
                    ex
            );
        }
    }

    // ================= GET REAL ACCOUNT BALANCE =================

    public BigDecimal getAccountBalance(String accountNumber) {

        Map account = getAccount(accountNumber);

        Object balanceValue = account.get("balance");

        if (balanceValue == null) {

            throw new IllegalArgumentException(
                    "Account balance not found"
            );
        }

        try {

            return new BigDecimal(balanceValue.toString());

        } catch (NumberFormatException ex) {

            throw new IllegalArgumentException(
                    "Invalid account balance",
                    ex
            );
        }
    }

    // ================= UPDATE ACCOUNT BALANCE =================

    public void updateBalance(
            String accountNumber,
            BigDecimal amount,
            String operation) {

        try {

            restClient.patch()
                    .uri(
                            "/api/accounts/{accountNumber}/balance",
                            accountNumber
                    )
                    .body(Map.of(
                            "amount", amount,
                            "operation", operation
                    ))
                    .retrieve()
                    .toBodilessEntity();

        } catch (RestClientResponseException ex) {

            throw new IllegalArgumentException(
                    "Account Service rejected the transaction: "
                            + ex.getResponseBodyAsString()
            );
        }
    }

    // ================= GET CUSTOMER ID =================

    public Long getCustomerId(String accountNumber) {

        Map account = getAccount(accountNumber);

        Object customerId = account.get("customerId");

        if (!(customerId instanceof Number)) {

            throw new IllegalArgumentException(
                    "Customer ID not found for this account"
            );
        }

        return ((Number) customerId).longValue();
    }

    // ================= GET CUSTOMER ACCOUNTS =================

    public List<Map> getAccountsByCustomer(Long customerId) {

        try {

            List<Map> accounts = restClient.get()
                    .uri(
                            "/api/accounts/customer/{customerId}",
                            customerId
                    )
                    .retrieve()
                    .body(List.class);

            return accounts != null ? accounts : List.of();

        } catch (RestClientResponseException ex) {

            throw new IllegalArgumentException(
                    "Could not retrieve customer accounts: "
                            + ex.getResponseBodyAsString()
            );
        }
    }

    // ================= TRANSFER MONEY =================

    public void transferMoney(
            String senderAccountNumber,
            String recipientAccountNumber,
            BigDecimal amount) {

        try {

            restClient.post()
                    .uri("/api/accounts/transfer")
                    .body(Map.of(
                            "senderAccountNumber", senderAccountNumber,
                            "recipientAccountNumber", recipientAccountNumber,
                            "amount", amount
                    ))
                    .retrieve()
                    .toBodilessEntity();

        } catch (RestClientResponseException ex) {

            throw new IllegalArgumentException(
                    "Transfer rejected by Account Service: "
                            + ex.getResponseBodyAsString()
            );
        }
    }
}
