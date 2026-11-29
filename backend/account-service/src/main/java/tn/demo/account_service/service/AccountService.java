
package tn.demo.account_service.service;

import tn.demo.account_service.entity.Account;
import tn.demo.account_service.repository.AccountRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
public class AccountService {

    private static final Logger logger =
            LoggerFactory.getLogger(AccountService.class);

    private final AccountRepository accountRepository;

    private final RestClient restClient;

    @Value("${notification.service.url:http://notification-service:8084}")
    private String notificationServiceUrl;

    public AccountService(
            AccountRepository accountRepository) {

        this.accountRepository = accountRepository;

        this.restClient = RestClient.create();
    }

    // ==========================================
    // AUTO-CREATE DEFAULT ACCOUNT
    // ==========================================

    @Transactional
    public Account createDefaultAccountForCustomer(
            Long customerId) {

        if (customerId == null || customerId <= 0) {

            throw new IllegalArgumentException(
                    "Customer ID is required"
            );
        }

        // Prevent duplicate default accounts

        List<Account> existingAccounts =
                accountRepository.findByCustomerId(
                        customerId
                );

        if (existingAccounts != null
                && !existingAccounts.isEmpty()) {

            return existingAccounts.get(0);
        }

        Account account = new Account();

        account.setCustomerId(customerId);

        account.setAccountNumber(
                generateAccountNumber(customerId)
        );

        account.setBalance(BigDecimal.ZERO);

        account.setCurrency("TND");

        account.setStatus("ACTIVE");

        return createAccount(account);
    }

    // ==========================================
    // GENERATE ACCOUNT NUMBER
    // ==========================================

    private String generateAccountNumber(
            Long customerId) {

        String suffix = UUID.randomUUID()
                .toString()
                .substring(0, 8)
                .toUpperCase(Locale.ROOT);

        return "TN" + customerId + suffix;
    }

    // ==========================================
    // CREATE NEW ACCOUNT
    // ==========================================

    @Transactional
    public Account createAccount(Account account) {

        if (account == null) {

            throw new IllegalArgumentException(
                    "Account is required"
            );
        }

        if (account.getCustomerId() == null
                || account.getCustomerId() <= 0) {

            throw new IllegalArgumentException(
                    "Customer ID is required"
            );
        }

        if (account.getAccountNumber() == null
                || account.getAccountNumber().isBlank()) {

            throw new IllegalArgumentException(
                    "Account number is required"
            );
        }

        if (account.getBalance() == null
                || account.getBalance().signum() < 0) {

            throw new IllegalArgumentException(
                    "Invalid initial balance"
            );
        }

        if (account.getCurrency() == null
                || account.getCurrency().isBlank()) {

            account.setCurrency("TND");
        }

        if (account.getStatus() == null
                || account.getStatus().isBlank()) {

            account.setStatus("ACTIVE");
        }

        account.setStatus(
                validateStatus(account.getStatus())
        );

        if (account.getCardLast4() != null
                && !account.getCardLast4().matches("\\d{4}")) {

            throw new IllegalArgumentException(
                    "Card digits must contain 4 numbers"
            );
        }

        // Ensure that this is a new account

        account.setId(null);

        // Save account

        Account savedAccount =
                accountRepository.save(account);

        // Publish notification after successful commit

        publishAccountEventAfterCommit(
                savedAccount,
                "ACCOUNT_CREATED",
                "Nouveau compte bancaire",
                "Un nouveau compte bancaire a été créé.",
                "ACC-" + savedAccount.getAccountNumber()
                        + "-CREATED"
        );

        return savedAccount;
    }

    // ==========================================
    // GET ACCOUNTS BY CUSTOMER
    // ==========================================

    @Transactional(readOnly = true)
    public List<Account> getAccountsByCustomer(
            Long customerId) {

        return accountRepository.findByCustomerId(
                customerId
        );
    }

    // ==========================================
    // GET ACCOUNT BY NUMBER
    // ==========================================

    @Transactional(readOnly = true)
    public Account getAccountByNumber(
            String accountNumber) {

        return accountRepository
                .findByAccountNumber(accountNumber)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Account not found"
                        )
                );
    }

    // ==========================================
    // UPDATE ACCOUNT STATUS
    // ==========================================

    @Transactional
    public Account updateAccountStatus(
            String accountNumber,
            String status) {

        String newStatus = validateStatus(status);

        Account account =
                getAccountByNumber(accountNumber);

        String oldStatus = account.getStatus();

        // Do not generate notifications
        // if the account status has not changed

        if (Objects.equals(oldStatus, newStatus)) {

            return account;
        }

        account.setStatus(newStatus);

        Account savedAccount =
                accountRepository.save(account);

        String type;
        String title;
        String description;

        switch (newStatus) {

            case "ACTIVE" -> {

                type = "ACCOUNT_ACTIVATED";

                title = "Compte activé";

                description =
                        "Le compte bancaire a été activé.";
            }

            case "BLOCKED" -> {

                type = "ACCOUNT_BLOCKED";

                title = "Compte bloqué";

                description =
                        "Le compte bancaire a été bloqué.";
            }

            case "CLOSED" -> {

                type = "ACCOUNT_CLOSED";

                title = "Compte fermé";

                description =
                        "Le compte bancaire a été fermé.";
            }

            case "PENDING" -> {

                type = "ACCOUNT_PENDING";

                title = "Compte en attente";

                description =
                        "Le compte bancaire est en attente.";
            }

            default -> throw new IllegalArgumentException(
                    "Invalid account status"
            );
        }

        description +=
                " Ancien statut : " + oldStatus
                        + ". Nouveau statut : " + newStatus
                        + ".";

        publishAccountEventAfterCommit(
                savedAccount,
                type,
                title,
                description,
                "ACC-" + savedAccount.getAccountNumber()
                        + "-" + UUID.randomUUID()
        );

        return savedAccount;
    }

    // ==========================================
    // DEPOSIT OR WITHDRAW MONEY
    // ==========================================

    @Transactional
    public Account updateBalance(
            String accountNumber,
            BigDecimal amount,
            String operation) {

        if (amount == null || amount.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Amount must be greater than zero"
            );
        }

        Account account =
                getAccountByNumber(accountNumber);

        if (!"ACTIVE".equals(account.getStatus())) {

            throw new IllegalArgumentException(
                    "Account is not active"
            );
        }

        if ("DEPOT".equals(operation)) {

            account.setBalance(
                    account.getBalance().add(amount)
            );

        } else if ("RETRAIT".equals(operation)) {

            if (account.getBalance()
                    .compareTo(amount) < 0) {

                throw new IllegalArgumentException(
                        "Insufficient balance"
                );
            }

            account.setBalance(
                    account.getBalance().subtract(amount)
            );

        } else {

            throw new IllegalArgumentException(
                    "Invalid operation"
            );
        }

        // Transaction Service handles notifications

        return accountRepository.save(account);
    }

    // ==========================================
    // TRANSFER MONEY BETWEEN TWO ACCOUNTS
    // ==========================================

    @Transactional
    public void transferMoney(
            String senderAccountNumber,
            String recipientAccountNumber,
            BigDecimal amount) {

        if (senderAccountNumber == null
                || recipientAccountNumber == null
                || senderAccountNumber.isBlank()
                || recipientAccountNumber.isBlank()) {

            throw new IllegalArgumentException(
                    "Both account numbers are required"
            );
        }

        if (senderAccountNumber.equals(
                recipientAccountNumber
        )) {

            throw new IllegalArgumentException(
                    "Cannot transfer to the same account"
            );
        }

        if (amount == null || amount.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Amount must be greater than zero"
            );
        }

        Account sender =
                getAccountByNumber(senderAccountNumber);

        Account recipient =
                getAccountByNumber(recipientAccountNumber);

        if (!"ACTIVE".equals(sender.getStatus())
                || !"ACTIVE".equals(recipient.getStatus())) {

            throw new IllegalArgumentException(
                    "Both accounts must be active"
            );
        }

        if (sender.getBalance()
                .compareTo(amount) < 0) {

            throw new IllegalArgumentException(
                    "Insufficient balance"
            );
        }

        if (!sender.getCurrency()
                .equals(recipient.getCurrency())) {

            throw new IllegalArgumentException(
                    "Accounts must have the same currency"
            );
        }

        // Debit sender

        sender.setBalance(
                sender.getBalance().subtract(amount)
        );

        // Credit recipient

        recipient.setBalance(
                recipient.getBalance().add(amount)
        );

        // Save both accounts in the same transaction

        accountRepository.save(sender);

        accountRepository.save(recipient);

        // Transaction Service handles notifications
        // and transfer confirmation emails
    }

    // ==========================================
    // PUBLISH ACCOUNT EVENT AFTER COMMIT
    // ==========================================

    private void publishAccountEventAfterCommit(
            Account account,
            String type,
            String title,
            String description,
            String eventReference) {

        if (account == null
                || account.getCustomerId() == null) {

            return;
        }

        // Prepare event before transaction commit

        AccountEventRequest event =
                new AccountEventRequest(

                        account.getCustomerId(),

                        account.getAccountNumber(),

                        null,

                        eventReference,

                        type,

                        "ACCOUNT",

                        title,

                        "ACCOUNT_SERVICE",

                        "ADMIN",

                        description
                                + " Compte : "
                                + account.getAccountNumber()
                                + ". Client ID : "
                                + account.getCustomerId()
                );

        if (!TransactionSynchronizationManager
                .isSynchronizationActive()) {

            throw new IllegalStateException(
                    "Transaction synchronization is required"
            );
        }

        TransactionSynchronizationManager
                .registerSynchronization(
                        new TransactionSynchronization() {

                            @Override
                            public void afterCommit() {

                                sendAccountEvent(event);
                            }
                        }
                );
    }

    // ==========================================
    // SEND EVENT TO NOTIFICATION SERVICE
    // ==========================================

    private void sendAccountEvent(
            AccountEventRequest event) {

        try {

            restClient.post()

                    .uri(
                            notificationServiceUrl
                                    + "/api/notifications/events"
                    )

                    .body(event)

                    .retrieve()

                    .toBodilessEntity();

            logger.info(
                    "Account event published. Type: {}, Reference: {}",
                    event.type(),
                    event.eventReference()
            );

        } catch (Exception ex) {

            logger.error(
                    "Account event failed. Type: {}, Reference: {}",
                    event.type(),
                    event.eventReference(),
                    ex
            );
        }
    }

    // ==========================================
    // VALIDATE ACCOUNT STATUS
    // ==========================================

    private String validateStatus(String status) {

        if (status == null || status.isBlank()) {

            throw new IllegalArgumentException(
                    "Account status is required"
            );
        }

        String normalizedStatus =
                status.trim().toUpperCase(Locale.ROOT);

        if (!List.of(
                "ACTIVE",
                "BLOCKED",
                "PENDING",
                "CLOSED"
        ).contains(normalizedStatus)) {

            throw new IllegalArgumentException(
                    "Invalid account status"
            );
        }

        return normalizedStatus;
    }

    // ==========================================
    // ACCOUNT EVENT DTO
    // ==========================================

    public record AccountEventRequest(

            Long customerId,

            String accountNumber,

            String transactionReference,

            String eventReference,

            String type,

            String category,

            String title,

            String sourceService,

            String recipientRole,

            String message

    ) {}
}
