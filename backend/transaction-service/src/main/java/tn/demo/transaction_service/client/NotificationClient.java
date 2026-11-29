
package tn.demo.transaction_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Map;
import java.util.HashMap;

@Component
public class NotificationClient {

    private final RestClient restClient;

    public NotificationClient(
            @Value("${notification.service.url:http://notification-service:8084}")
            String notificationServiceUrl) {

        this.restClient = RestClient.builder()
                .baseUrl(notificationServiceUrl)
                .build();
    }

    // ================= STANDARD NOTIFICATION =================

    public void createNotification(
            Long customerId,
            String accountNumber,
            String transactionReference,
            String type,
            BigDecimal amount) {

        String message = "Votre operation " + type
                + " de " + amount
                + " TND a ete effectuee avec succes.";

        Map<String, Object> notification = Map.of(
                "customerId", customerId,
                "accountNumber", accountNumber,
                "transactionReference", transactionReference,
                "type", type,
                "message", message,
                "status", "UNREAD"
        );

        restClient.post()
                .uri("/api/notifications")
                .body(notification)
                .retrieve()
                .toBodilessEntity();
    }

    // ================= TRANSFER NOTIFICATION + EMAIL =================

    public void sendTransferNotification(
            Long recipientCustomerId,
            String recipientEmail,
            String recipientName,
            String senderName,
            String senderAccountNumber,
            String recipientAccountNumber,
            BigDecimal amount,
            BigDecimal newBalance,
            String currency,
            String transactionReference,
            String transactionDate) {

        // Validate recipient ID
        if (recipientCustomerId == null ||
                recipientCustomerId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid recipient customer ID"
            );
        }

        // Validate recipient email
        if (recipientEmail == null ||
                recipientEmail.isBlank()) {

            throw new IllegalArgumentException(
                    "Recipient email is required"
            );
        }

        // Validate sender account
        if (senderAccountNumber == null ||
                senderAccountNumber.isBlank()) {

            throw new IllegalArgumentException(
                    "Sender account number is required"
            );
        }

        // Validate recipient account
        if (recipientAccountNumber == null ||
                recipientAccountNumber.isBlank()) {

            throw new IllegalArgumentException(
                    "Recipient account number is required"
            );
        }

        // Validate amount
        if (amount == null ||
                amount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Invalid transfer amount"
            );
        }

        // Validate real account balance
        if (newBalance == null) {

            throw new IllegalArgumentException(
                    "Recipient balance is required"
            );
        }

        // Validate transaction reference
        if (transactionReference == null ||
                transactionReference.isBlank()) {

            throw new IllegalArgumentException(
                    "Transaction reference is required"
            );
        }

        // Validate transaction date
        if (transactionDate == null ||
                transactionDate.isBlank()) {

            throw new IllegalArgumentException(
                    "Transaction date is required"
            );
        }

        // Prepare real transaction data
        Map<String, Object> notification = new HashMap<>();

        notification.put(
                "recipientCustomerId",
                recipientCustomerId
        );

        notification.put(
                "recipientEmail",
                recipientEmail
        );

        notification.put(
                "recipientName",
                recipientName
        );

        notification.put(
                "senderName",
                senderName
        );

        notification.put(
                "senderAccountNumber",
                senderAccountNumber
        );

        notification.put(
                "recipientAccountNumber",
                recipientAccountNumber
        );

        notification.put(
                "amount",
                amount
        );

        notification.put(
                "newBalance",
                newBalance
        );

        notification.put(
                "currency",
                currency == null || currency.isBlank()
                        ? "TND"
                        : currency
        );

        notification.put(
                "transactionReference",
                transactionReference
        );

        notification.put(
                "transactionDate",
                transactionDate
        );

        // Send request to Notification Service
        restClient.post()
                .uri("/api/notifications/transfer")
                .body(notification)
                .retrieve()
                .toBodilessEntity();
    }
}
