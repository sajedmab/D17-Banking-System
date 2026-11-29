
package tn.demo.customer.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(length = 8)
    private String phone;

    @Column(unique = true, length = 20)
    private String demoCustomerCode;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    // BCrypt password hash
    @JsonIgnore
    @Column(length = 100)
    private String passwordHash;

    // BCrypt Transfer PIN hash (Card PIN)
    @JsonIgnore
    @Column(name = "transfer_pin_hash", length = 100)
    private String transferPinHash;

    // SHA-256 approval token hash
    @JsonIgnore
    @Column(length = 100)
    private String approvalTokenHash;

    @JsonIgnore
    private Instant tokenExpiresAt;

    public Customer() {
    }

    public Customer(
            String firstName,
            String lastName,
            String email,
            String phone,
            String demoCustomerCode) {

        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.demoCustomerCode = demoCustomerCode;
        this.status = "PENDING";
    }

    public Long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getDemoCustomerCode() {
        return demoCustomerCode;
    }

    public void setDemoCustomerCode(String demoCustomerCode) {
        this.demoCustomerCode = demoCustomerCode;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    @JsonIgnore
    public String getPasswordHash() {
        return passwordHash;
    }

    @JsonIgnore
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    @JsonIgnore
    public String getTransferPinHash() {
        return transferPinHash;
    }

    @JsonIgnore
    public void setTransferPinHash(String transferPinHash) {
        this.transferPinHash = transferPinHash;
    }

    @JsonIgnore
    public String getApprovalTokenHash() {
        return approvalTokenHash;
    }

    @JsonIgnore
    public void setApprovalTokenHash(String approvalTokenHash) {
        this.approvalTokenHash = approvalTokenHash;
    }

    @JsonIgnore
    public Instant getTokenExpiresAt() {
        return tokenExpiresAt;
    }

    @JsonIgnore
    public void setTokenExpiresAt(Instant tokenExpiresAt) {
        this.tokenExpiresAt = tokenExpiresAt;
    }
}
