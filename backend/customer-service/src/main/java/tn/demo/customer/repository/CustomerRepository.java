
package tn.demo.customer.repository;

import tn.demo.customer.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    // Find customers by account status
    List<Customer> findByStatus(String status);

    // Find customer by approval token hash
    Optional<Customer> findByApprovalTokenHash(String approvalTokenHash);

    // Find customer by email (case-insensitive)
    Optional<Customer> findByEmailIgnoreCase(String email);

    // Find active customers by phone number
    List<Customer> findByPhoneAndStatus(String phone, String status);

    // Find one active customer by phone number
    Optional<Customer> findFirstByPhoneAndStatus(String phone, String status);
}
