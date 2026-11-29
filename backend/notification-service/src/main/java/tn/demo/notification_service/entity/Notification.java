
package tn.demo.notification_service.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ==========================================
    // CUSTOMER INFORMATION
    // ==========================================

    private Long customerId;

    private String accountNumber;

    // ==========================================
    // EVENT INFORMATION
    // ==========================================

    private String transactionReference;

    private String eventReference;

    private String type;

    private String category;

    private String title;

    private String sourceService;

    // ADMIN or CUSTOMER
    private String recipientRole;

    // ==========================================
    // NOTIFICATION CONTENT
    // ==========================================

    private String message;

    // UNREAD or READ
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime readAt;

    // ==========================================
    // CONSTRUCTOR
    // ==========================================

    public Notification() {
    }

    // ==========================================
    // DEFAULT VALUES
    // ==========================================

    @PrePersist
    public void prePersist() {

        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }

        if (status == null || status.isBlank()) {
            status = "UNREAD";
        }

        if (category == null || category.isBlank()) {
            category = "GENERAL";
        }

        if (title == null || title.isBlank()) {
            title = "Notification D17";
        }

        if (recipientRole == null ||
                recipientRole.isBlank()) {

            recipientRole = "CUSTOMER";
        }

        if (sourceService == null ||
                sourceService.isBlank()) {

            sourceService = "UNKNOWN";
        }

        if (eventReference == null ||
                eventReference.isBlank()) {

            eventReference = transactionReference;
        }
    }

    // ==========================================
    // ID
    // ==========================================

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    // ==========================================
    // CUSTOMER ID
    // ==========================================

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    // ==========================================
    // ACCOUNT NUMBER
    // ==========================================

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    // ==========================================
    // TRANSACTION REFERENCE
    // ==========================================

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(
            String transactionReference
    ) {
        this.transactionReference = transactionReference;
    }

    // ==========================================
    // EVENT REFERENCE
    // ==========================================

    public String getEventReference() {
        return eventReference;
    }

    public void setEventReference(String eventReference) {
        this.eventReference = eventReference;
    }

    // ==========================================
    // TYPE
    // ==========================================

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    // ==========================================
    // CATEGORY
    // ==========================================

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    // ==========================================
    // TITLE
    // ==========================================

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    // ==========================================
    // SOURCE SERVICE
    // ==========================================

    public String getSourceService() {
        return sourceService;
    }

    public void setSourceService(String sourceService) {
        this.sourceService = sourceService;
    }

    // ==========================================
    // RECIPIENT ROLE
    // ==========================================

    public String getRecipientRole() {
        return recipientRole;
    }

    public void setRecipientRole(String recipientRole) {
        this.recipientRole = recipientRole;
    }

    // ==========================================
    // MESSAGE
    // ==========================================

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    // ==========================================
    // STATUS
    // ==========================================

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    // ==========================================
    // CREATED AT
    // ==========================================

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // ==========================================
    // READ AT
    // ==========================================

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }
}
