
package tn.demo.transaction_service.repository;

import tn.demo.transaction_service.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TransactionRepository
        extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByTransactionReference(
            String transactionReference
    );

    List<Transaction> findByAccountNumber(String accountNumber);

    List<Transaction> findByType(String type);
}
