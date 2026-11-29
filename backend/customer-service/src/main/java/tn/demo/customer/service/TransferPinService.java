package tn.demo.customer.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityNotFoundException;
import tn.demo.customer.entity.Customer;
import tn.demo.customer.repository.CustomerRepository;

@Service
public class TransferPinService {

    private final PasswordEncoder passwordEncoder;
    private final CustomerRepository customerRepository;

    public TransferPinService(
            PasswordEncoder passwordEncoder,
            CustomerRepository customerRepository) {

        this.passwordEncoder = passwordEncoder;
        this.customerRepository = customerRepository;
    }

    // Save hashed Transfer PIN (4 digits)
    @Transactional
    public void setTransferPin(Long customerId, String pin) {

        if (pin == null || !pin.matches("\\d{4}")) {
            throw new IllegalArgumentException(
                "Transfer PIN must contain exactly 4 digits"
            );
        }

        Customer customer = customerRepository.findById(customerId)
            .orElseThrow(() ->
                new EntityNotFoundException("Customer not found")
            );

        String hashedPin = passwordEncoder.encode(pin);

        customer.setTransferPinHash(hashedPin);

        customerRepository.save(customer);
    }

    // Verify Transfer PIN (4 digits)
    @Transactional(readOnly = true)
    public boolean verifyTransferPin(Long customerId, String pin) {

        if (pin == null || !pin.matches("\\d{4}")) {
            return false;
        }

        Customer customer = customerRepository.findById(customerId)
            .orElse(null);

        if (customer == null ||
            customer.getTransferPinHash() == null) {
            return false;
        }

        return passwordEncoder.matches(
            pin,
            customer.getTransferPinHash()
        );
    }
}