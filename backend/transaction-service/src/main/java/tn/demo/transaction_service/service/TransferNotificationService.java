
package tn.demo.transaction_service.service;

import tn.demo.transaction_service.client.AccountClient;
import tn.demo.transaction_service.client.CustomerClient;
import tn.demo.transaction_service.client.NotificationClient;
import tn.demo.transaction_service.entity.Transaction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@Service
public class TransferNotificationService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    TransferNotificationService.class
            );

    private final CustomerClient customerClient;
    private final AccountClient accountClient;
    private final NotificationClient notificationClient;

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern(
                    "dd/MM/yyyy HH:mm:ss"
            );

    public TransferNotificationService(
            CustomerClient customerClient,
            AccountClient accountClient,
            NotificationClient notificationClient) {

        this.customerClient = customerClient;
        this.accountClient = accountClient;
        this.notificationClient = notificationClient;
    }

    // ================= AFTER COMMIT =================

    public void notifyAfterCommit(
            Long senderCustomerId,
            Long recipientCustomerId,
            Transaction transaction) {

        if (transaction == null ||
                !"COMPLETED".equals(transaction.getStatus())) {

            throw new IllegalArgumentException(
                    "Transfer must be completed"
            );
        }

        if (!TransactionSynchronizationManager
                .isSynchronizationActive()
                || !TransactionSynchronizationManager
                .isActualTransactionActive()) {

            throw new IllegalStateException(
                    "No active database transaction"
            );
        }

        TransactionSynchronizationManager
                .registerSynchronization(
                        new TransactionSynchronization() {

                            @Override
                            public void afterCommit() {

                                sendTransferNotification(
                                        senderCustomerId,
                                        recipientCustomerId,
                                        transaction
                                );
                            }
                        }
                );
    }

    // ================= SEND TRANSFER NOTIFICATION =================

    private void sendTransferNotification(
            Long senderCustomerId,
            Long recipientCustomerId,
            Transaction transaction) {

        try {

            // 1. Get real sender information
            Map sender = customerClient.getCustomerById(
                    senderCustomerId
            );

            // 2. Get real recipient information
            Map recipient = customerClient.getCustomerById(
                    recipientCustomerId
            );

            // 3. Get real sender name
            String senderName = getFullName(sender);

            // 4. Get real recipient name
            String recipientName = getFullName(recipient);

            // 5. Get recipient email from Customer Service
            String recipientEmail = getString(
                    recipient,
                    "email"
            );

            if (recipientEmail.isBlank()) {

                throw new IllegalArgumentException(
                        "Recipient email not found"
                );
            }

            // 6. Get real sender account number
            String senderAccountNumber =
                    transaction.getAccountNumber();

            // 7. Get real recipient account number
            String recipientAccountNumber =
                    transaction.getRecipientAccountNumber();

            // 8. Get real recipient balance after transfer
            BigDecimal newBalance =
                    accountClient.getAccountBalance(
                            recipientAccountNumber
                    );

            // 9. Get real transaction amount
            BigDecimal amount =
                    transaction.getAmount();

            // 10. Get transaction reference
            String transactionReference =
                    transaction.getTransactionReference();

            // 11. Get transaction currency
            String currency =
                    transaction.getCurrency();

            // 12. Format real transaction date
            String transactionDate =
                    transaction.getCreatedAt()
                            .format(DATE_FORMATTER);

            // 13. Send data to Notification Service
            notificationClient.sendTransferNotification(
                    recipientCustomerId,
                    recipientEmail,
                    recipientName,
                    senderName,
                    senderAccountNumber,
                    recipientAccountNumber,
                    amount,
                    newBalance,
                    currency,
                    transactionReference,
                    transactionDate
            );

            logger.info(
                    "Transfer notification request accepted. Reference: {}",
                    transactionReference
            );

        } catch (Exception ex) {

            // Notification failure must not cancel the transfer
            logger.error(
                    "Transfer notification failed. Reference: {}",
                    transaction.getTransactionReference(),
                    ex
            );
        }
    }

    // ================= GET FULL NAME =================

    private String getFullName(Map customer) {

        String firstName = getString(
                customer,
                "firstName"
        );

        String lastName = getString(
                customer,
                "lastName"
        );

        String fullName =
                (firstName + " " + lastName).trim();

        if (fullName.isBlank()) {

            throw new IllegalArgumentException(
                    "Customer name not found"
            );
        }

        return fullName;
    }

    // ================= GET STRING VALUE =================

    private String getString(
            Map data,
            String key) {

        if (data == null ||
                data.get(key) == null) {

            return "";
        }

        return data.get(key)
                .toString()
                .trim();
    }
}
