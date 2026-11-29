
package tn.demo.transaction_service.controller;

import tn.demo.transaction_service.entity.Transaction;
import tn.demo.transaction_service.service.TransactionService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    // Create DEPOT or RETRAIT transaction
    @PostMapping
    public ResponseEntity<Transaction> createTransaction(
            @RequestBody Transaction transaction) {

        Transaction created =
                transactionService.createTransaction(transaction);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(created);
    }

    // Create VIREMENT transaction
    @PostMapping("/transfer")
    public ResponseEntity<Transaction> createTransfer(
            @RequestBody TransferRequest request) {

        Transaction created =
                transactionService.createTransfer(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(created);
    }

    // Transfer request DTO
    public record TransferRequest(
            String senderAccountNumber,
            String recipientPhone,
            BigDecimal amount,
            String pin
    ) {}

    // Get all transactions
    @GetMapping
    public ResponseEntity<List<Transaction>> getAllTransactions() {

        return ResponseEntity.ok(
                transactionService.getAllTransactions()
        );
    }

    // Get transactions by account number
    @GetMapping("/account/{accountNumber}")
    public ResponseEntity<List<Transaction>> getTransactionsByAccount(
            @PathVariable String accountNumber) {

        return ResponseEntity.ok(
                transactionService.getTransactionsByAccount(accountNumber)
        );
    }

    // Get transaction by reference
    @GetMapping("/{reference}")
    public ResponseEntity<Transaction> getTransactionByReference(
            @PathVariable String reference) {

        return ResponseEntity.ok(
                transactionService.getTransactionByReference(reference)
        );
    }
}
