
package tn.demo.transaction_service.service;

import tn.demo.transaction_service.client.AccountClient;
import tn.demo.transaction_service.client.CustomerClient;
import tn.demo.transaction_service.client.NotificationClient;
import tn.demo.transaction_service.controller.TransactionController.TransferRequest;
import tn.demo.transaction_service.entity.Transaction;
import tn.demo.transaction_service.repository.TransactionRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TransactionService {

    private static final Logger logger =
            LoggerFactory.getLogger(TransactionService.class);

    private final TransactionRepository transactionRepository;
    private final AccountClient accountClient;
    private final CustomerClient customerClient;
    private final NotificationClient notificationClient;

    private final TransferNotificationService
            transferNotificationService;

    public TransactionService(
            TransactionRepository transactionRepository,
            AccountClient accountClient,
            CustomerClient customerClient,
            NotificationClient notificationClient,
            TransferNotificationService transferNotificationService) {

        this.transactionRepository = transactionRepository;
        this.accountClient = accountClient;
        this.customerClient = customerClient;
        this.notificationClient = notificationClient;
        this.transferNotificationService =
                transferNotificationService;
    }

    // ================= DEPOT / RETRAIT =================

    @Transactional
    public Transaction createTransaction(
            Transaction transaction) {

        if (transaction == null ||
                transaction.getAccountNumber() == null ||
                transaction.getAccountNumber().isBlank()) {

            throw new IllegalArgumentException(
                    "Account number is required"
            );
        }

        if (transaction.getAmount() == null ||
                transaction.getAmount()
                        .compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Amount must be greater than zero"
            );
        }

        if (transaction.getType() == null ||
                !List.of("DEPOT", "RETRAIT")
                        .contains(transaction.getType())) {

            throw new IllegalArgumentException(
                    "Only DEPOT and RETRAIT are supported here"
            );
        }

        // 1. Get customer ID from Account Service
        Long customerId = accountClient.getCustomerId(
                transaction.getAccountNumber()
        );

        // 2. Generate transaction reference
        transaction.setTransactionReference(
                generateTransactionReference()
        );

        transaction.setCurrency("TND");
        transaction.setStatus("PENDING");
        transaction.setCreatedAt(LocalDateTime.now());

        // 3. Update account balance
        accountClient.updateBalance(
                transaction.getAccountNumber(),
                transaction.getAmount(),
                transaction.getType()
        );

        // 4. Mark transaction as completed
        transaction.setStatus("COMPLETED");

        // 5. Save transaction
        Transaction savedTransaction =
                transactionRepository.save(transaction);

        // 6. Send standard notification after commit
        notifyCustomerAfterCommit(
                customerId,
                savedTransaction.getAccountNumber(),
                savedTransaction.getTransactionReference(),
                savedTransaction.getType(),
                savedTransaction.getAmount()
        );

        return savedTransaction;
    }

    // ================= VIREMENT =================

    @Transactional
    public Transaction createTransfer(
            TransferRequest request) {

        // ================= VALIDATION =================

        if (request == null ||
                request.senderAccountNumber() == null ||
                request.senderAccountNumber().isBlank()) {

            throw new IllegalArgumentException(
                    "Sender account number is required"
            );
        }

        if (request.recipientPhone() == null ||
                request.recipientPhone().isBlank()) {

            throw new IllegalArgumentException(
                    "Recipient phone number is required"
            );
        }

        if (request.amount() == null ||
                request.amount()
                        .compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Amount must be greater than zero"
            );
        }

        if (request.pin() == null ||
                !request.pin().matches("\\d{4}")) {

            throw new IllegalArgumentException(
                    "Transfer PIN must contain exactly 4 digits"
            );
        }

        // ================= 1. GET SENDER =================

        Long senderCustomerId =
                accountClient.getCustomerId(
                        request.senderAccountNumber()
                );

        // ================= 2. VERIFY PIN =================

        boolean pinValid =
                customerClient.verifyTransferPin(
                        senderCustomerId,
                        request.pin()
                );

        if (!pinValid) {

            throw new IllegalArgumentException(
                    "Invalid transfer PIN"
            );
        }

        // ================= 3. GET RECIPIENT =================

        Map recipient =
                customerClient.getCustomerByPhone(
                        request.recipientPhone()
                );

        Object recipientIdValue =
                recipient.get("customerId");

        if (!(recipientIdValue instanceof Number)) {

            throw new IllegalArgumentException(
                    "Recipient customer ID not found"
            );
        }

        Long recipientCustomerId =
                ((Number) recipientIdValue).longValue();

        // ================= 4. GET RECIPIENT ACCOUNTS =================

        List<Map> recipientAccounts =
                accountClient.getAccountsByCustomer(
                        recipientCustomerId
                );

        // ================= 5. FIND ACTIVE ACCOUNT =================

        String recipientAccountNumber = null;

        for (Map account : recipientAccounts) {

            if ("ACTIVE".equals(account.get("status")) &&
                    account.get("accountNumber") != null &&
                    !account.get("accountNumber")
                            .toString().isBlank()) {

                recipientAccountNumber =
                        account.get("accountNumber")
                                .toString();

                break;
            }
        }

        if (recipientAccountNumber == null) {

            throw new IllegalArgumentException(
                    "Recipient has no active account"
            );
        }

        // Prevent transfer to the same account
        if (request.senderAccountNumber()
                .equals(recipientAccountNumber)) {

            throw new IllegalArgumentException(
                    "Cannot transfer money to the same account"
            );
        }

        // ================= 6. PREPARE TRANSACTION =================

        Transaction transaction = new Transaction();

        transaction.setAccountNumber(
                request.senderAccountNumber()
        );

        transaction.setRecipientAccountNumber(
                recipientAccountNumber
        );

        transaction.setAmount(request.amount());

        transaction.setType("VIREMENT");

        transaction.setCurrency("TND");

        transaction.setStatus("PENDING");

        transaction.setTransactionReference(
                generateTransactionReference()
        );

        transaction.setCreatedAt(
                LocalDateTime.now()
        );

        // ================= 7. EXECUTE TRANSFER =================

        accountClient.transferMoney(
                request.senderAccountNumber(),
                recipientAccountNumber,
                request.amount()
        );

        // ================= 8. COMPLETE TRANSACTION =================

        transaction.setStatus("COMPLETED");

        // ================= 9. SAVE IN DATABASE =================

        Transaction savedTransaction =
                transactionRepository.save(transaction);

        // ================= 10. NOTIFY SENDER =================

        notifyCustomerAfterCommit(
                senderCustomerId,
                savedTransaction.getAccountNumber(),
                savedTransaction.getTransactionReference(),
                "VIREMENT",
                savedTransaction.getAmount()
        );

        // ================= 11. NOTIFY RECIPIENT + EMAIL =================

        transferNotificationService.notifyAfterCommit(
                senderCustomerId,
                recipientCustomerId,
                savedTransaction
        );

        // ================= 12. RETURN TRANSACTION =================

        return savedTransaction;
    }

    // ================= STANDARD NOTIFICATION AFTER COMMIT =================

    private void notifyCustomerAfterCommit(
            Long customerId,
            String accountNumber,
            String transactionReference,
            String type,
            BigDecimal amount) {

        TransactionSynchronizationManager
                .registerSynchronization(
                        new TransactionSynchronization() {

                            @Override
                            public void afterCommit() {

                                try {

                                    notificationClient
                                            .createNotification(
                                                    customerId,
                                                    accountNumber,
                                                    transactionReference,
                                                    type,
                                                    amount
                                            );

                                } catch (Exception ex) {

                                    logger.error(
                                            "Notification failed. Reference: {}",
                                            transactionReference,
                                            ex
                                    );
                                }
                            }
                        }
                );
    }

    // ================= GENERATE REFERENCE =================

    private String generateTransactionReference() {

        return "TRX-" +
                UUID.randomUUID()
                        .toString()
                        .substring(0, 8);
    }

    // ================= GET ALL TRANSACTIONS =================

    public List<Transaction> getAllTransactions() {

        return transactionRepository.findAll();
    }

    // ================= GET TRANSACTIONS BY ACCOUNT =================

    public List<Transaction> getTransactionsByAccount(
            String accountNumber) {

        return transactionRepository
                .findByAccountNumber(accountNumber);
    }

    // ================= GET TRANSACTION BY REFERENCE =================

    public Transaction getTransactionByReference(
            String reference) {

        return transactionRepository
                .findByTransactionReference(reference)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Transaction not found"
                        )
                );
    }
}
