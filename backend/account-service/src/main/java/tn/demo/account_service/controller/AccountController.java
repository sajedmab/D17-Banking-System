package tn.demo.account_service.controller;

import tn.demo.account_service.entity.Account;
import tn.demo.account_service.service.AccountService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    // Auto-create default account when customer becomes ACTIVE
    @PostMapping("/internal/customer/{customerId}")
    public ResponseEntity<Account> createDefaultAccountForCustomer(
            @PathVariable Long customerId) {

        Account createdAccount =
                accountService.createDefaultAccountForCustomer(customerId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(createdAccount);
    }

    // Create a new account
    @PostMapping
    public ResponseEntity<Account> createAccount(
            @RequestBody Account account) {

        Account createdAccount = accountService.createAccount(account);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(createdAccount);
    }

    // Get accounts by customer ID
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<Account>> getAccountsByCustomer(
            @PathVariable Long customerId) {

        return ResponseEntity.ok(
                accountService.getAccountsByCustomer(customerId)
        );
    }

    // Get account by account number
    @GetMapping("/{accountNumber}")
    public ResponseEntity<Account> getAccountByNumber(
            @PathVariable String accountNumber) {

        return ResponseEntity.ok(
                accountService.getAccountByNumber(accountNumber)
        );
    }

    // Update account status
    @PatchMapping("/{accountNumber}/status")
    public ResponseEntity<Account> updateAccountStatus(
            @PathVariable String accountNumber,
            @RequestBody Map<String, String> request) {

        String status = request.get("status");

        Account updatedAccount =
                accountService.updateAccountStatus(accountNumber, status);

        return ResponseEntity.ok(updatedAccount);
    }

    // Deposit or withdraw money
    @PatchMapping("/{accountNumber}/balance")
    public ResponseEntity<Account> updateBalance(
            @PathVariable String accountNumber,
            @RequestBody Map<String, Object> request) {

        BigDecimal amount = new BigDecimal(
                request.get("amount").toString()
        );

        String operation = request.get("operation").toString();

        Account updatedAccount = accountService.updateBalance(
                accountNumber,
                amount,
                operation
        );

        return ResponseEntity.ok(updatedAccount);
    }

    // Transfer money between accounts
    @PostMapping("/transfer")
    public ResponseEntity<?> transferMoney(
            @RequestBody TransferRequest request) {

        accountService.transferMoney(
                request.senderAccountNumber(),
                request.recipientAccountNumber(),
                request.amount()
        );

        return ResponseEntity.ok(
                Map.of("message", "Transfer completed successfully")
        );
    }

    // Transfer request DTO
    public record TransferRequest(
            String senderAccountNumber,
            String recipientAccountNumber,
            BigDecimal amount
    ) {}
}