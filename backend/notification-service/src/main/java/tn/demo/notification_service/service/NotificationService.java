
package tn.demo.notification_service.service;

import tn.demo.notification_service.dto.NotificationRequest;
import tn.demo.notification_service.email.TransferEmailService;
import tn.demo.notification_service.entity.Notification;
import tn.demo.notification_service.repository.NotificationRepository;
import tn.demo.notification_service.websocket.DashboardWebSocketHandler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
public class NotificationService {

    private static final Logger logger =
            LoggerFactory.getLogger(NotificationService.class);

    private static final Set<String> VALID_CATEGORIES =
            Set.of(
                    "CUSTOMER",
                    "ACCOUNT",
                    "TRANSACTION",
                    "SECURITY",
                    "GENERAL"
            );

    private static final Set<String> VALID_ROLES =
            Set.of("ADMIN", "CUSTOMER");

    private final NotificationRepository notificationRepository;
    private final DashboardWebSocketHandler webSocketHandler;
    private final TransferEmailService transferEmailService;

    public NotificationService(
            NotificationRepository notificationRepository,
            DashboardWebSocketHandler webSocketHandler,
            TransferEmailService transferEmailService) {

        this.notificationRepository = notificationRepository;
        this.webSocketHandler = webSocketHandler;
        this.transferEmailService = transferEmailService;
    }

    // ==========================================
    // STANDARD NOTIFICATION - LEGACY SUPPORT
    // ==========================================

    @Transactional
    public Notification createNotification(
            Notification notification) {

        if (notification == null) {
            throw new IllegalArgumentException(
                    "Notification is required"
            );
        }

        notification.setId(null);

        Notification saved = saveNotification(notification);

        // Create a separate admin notification
        // for existing transaction operations.

        if ("TRANSACTION".equals(saved.getCategory())
                && "CUSTOMER".equals(saved.getRecipientRole())) {

            createAdminTransactionNotification(saved);
        }

        return saved;
    }

    // ==========================================
    // GENERAL NOTIFICATION FROM DTO
    // ==========================================

    @Transactional
    public Notification createGeneralNotification(
            NotificationRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Notification request is required"
            );
        }

        if (isBlank(request.eventReference())) {
            throw new IllegalArgumentException(
                    "Event reference is required"
            );
        }

        if (isBlank(request.recipientRole())) {
            throw new IllegalArgumentException(
                    "Recipient role is required"
            );
        }

        if (isBlank(request.category())) {
            throw new IllegalArgumentException(
                    "Category is required"
            );
        }

        if (isBlank(request.sourceService())) {
            throw new IllegalArgumentException(
                    "Source service is required"
            );
        }

        Notification notification = new Notification();

        notification.setCustomerId(
                request.customerId()
        );

        notification.setAccountNumber(
                request.accountNumber()
        );

        notification.setTransactionReference(
                request.transactionReference()
        );

        notification.setEventReference(
                request.eventReference()
        );

        notification.setType(
                request.type()
        );

        notification.setCategory(
                request.category()
        );

        notification.setTitle(
                request.title()
        );

        notification.setSourceService(
                request.sourceService()
        );

        notification.setRecipientRole(
                request.recipientRole()
        );

        notification.setMessage(
                request.message()
        );

        notification.setStatus("UNREAD");

        return saveNotification(notification);
    }

    // ==========================================
    // TRANSFER NOTIFICATION + EMAIL
    // ==========================================

    @Transactional
    public Notification createTransferNotification(
            Long recipientCustomerId,
            String recipientEmail,
            String recipientName,
            String senderName,
            String senderAccountNumber,
            String recipientAccountNumber,
            BigDecimal amount,
            BigDecimal newBalance,
            String currency,
            String transactionReference,
            String transactionDate) {

        // Validate recipient

        if (recipientCustomerId == null
                || recipientCustomerId <= 0) {

            throw new IllegalArgumentException(
                    "Recipient customer ID is required"
            );
        }

        if (isBlank(recipientEmail)) {
            throw new IllegalArgumentException(
                    "Recipient email is required"
            );
        }

        if (isBlank(recipientName)
                || isBlank(senderName)) {

            throw new IllegalArgumentException(
                    "Customer names are required"
            );
        }

        // Validate accounts

        if (isBlank(senderAccountNumber)
                || isBlank(recipientAccountNumber)) {

            throw new IllegalArgumentException(
                    "Account numbers are required"
            );
        }

        // Validate transfer data

        if (amount == null || amount.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Invalid transfer amount"
            );
        }

        if (newBalance == null) {

            throw new IllegalArgumentException(
                    "Recipient balance is required"
            );
        }

        if (isBlank(transactionReference)) {

            throw new IllegalArgumentException(
                    "Transaction reference is required"
            );
        }

        if (isBlank(transactionDate)) {

            throw new IllegalArgumentException(
                    "Transaction date is required"
            );
        }

        final String transferCurrency =
                isBlank(currency)
                        ? "TND"
                        : normalize(currency);

        // Prevent repeated recipient notifications

        List<Notification> existingNotifications =
                notificationRepository
                        .findByTransactionReference(
                                transactionReference
                        );

        for (Notification existing : existingNotifications) {

            if (Objects.equals(
                    existing.getCustomerId(),
                    recipientCustomerId
            )
                    && recipientAccountNumber.equals(
                            existing.getAccountNumber()
                    )
                    && "TRANSFER_RECEIVED".equals(
                            existing.getType()
                    )
                    && (
                            existing.getRecipientRole() == null
                            || "CUSTOMER".equals(
                                    existing.getRecipientRole()
                            )
                    )) {

                createAdminTransactionNotification(existing);

                logger.info(
                        "Transfer notification already exists: {}",
                        transactionReference
                );

                return existing;
            }
        }

        // Create recipient notification

        Notification notification = new Notification();

        notification.setCustomerId(
                recipientCustomerId
        );

        notification.setAccountNumber(
                recipientAccountNumber
        );

        notification.setTransactionReference(
                transactionReference
        );

        notification.setEventReference(
                transactionReference
        );

        notification.setType("TRANSFER_RECEIVED");

        notification.setCategory("TRANSACTION");

        notification.setTitle("Virement reçu");

        notification.setSourceService(
                "TRANSACTION_SERVICE"
        );

        notification.setRecipientRole("CUSTOMER");

        notification.setStatus("UNREAD");

        notification.setMessage(
                "Vous avez reçu un transfert de "
                        + amount.toPlainString()
                        + " "
                        + transferCurrency
                        + " de la part de "
                        + senderName
                        + "."
        );

        Notification savedNotification =
                saveNotification(notification);

        // Create only one admin notification per transfer

        createAdminTransactionNotification(
                savedNotification
        );

        // Send email after successful database commit

        afterCommit(() -> {

            try {

                transferEmailService
                        .sendTransferReceivedEmail(
                                recipientEmail,
                                recipientName,
                                senderName,
                                senderAccountNumber,
                                recipientAccountNumber,
                                amount,
                                newBalance,
                                transferCurrency,
                                transactionReference,
                                transactionDate
                        );

                logger.info(
                        "Transfer email submitted to SMTP. Reference: {}",
                        transactionReference
                );

            } catch (Exception ex) {

                logger.error(
                        "Transfer email failed. Reference: {}",
                        transactionReference,
                        ex
                );
            }
        });

        return savedNotification;
    }

    // ==========================================
    // ADMIN TRANSACTION NOTIFICATION
    // ==========================================

    private void createAdminTransactionNotification(
            Notification original) {

        String reference =
                original.getTransactionReference();

        if (isBlank(reference)) {
            return;
        }

        String originalType =
                normalize(original.getType());

        String adminType;

        if ("VIREMENT".equals(originalType)
                || "TRANSFER_SENT".equals(originalType)
                || "TRANSFER_RECEIVED".equals(originalType)) {

            adminType = "TRANSFER_COMPLETED";

        } else {

            adminType = originalType;
        }

        boolean exists =
                notificationRepository
                        .existsByEventReferenceAndTypeAndRecipientRole(
                                reference,
                                adminType,
                                "ADMIN"
                        );

        if (exists) {
            return;
        }

        Notification admin = new Notification();

        admin.setCustomerId(
                original.getCustomerId()
        );

        admin.setAccountNumber(
                original.getAccountNumber()
        );

        admin.setTransactionReference(reference);

        admin.setEventReference(reference);

        admin.setType(adminType);

        admin.setCategory("TRANSACTION");

        admin.setTitle(
                resolveTitle(adminType)
        );

        admin.setSourceService(
                "TRANSACTION_SERVICE"
        );

        admin.setRecipientRole("ADMIN");

        admin.setStatus("UNREAD");

        admin.setMessage(
                resolveTitle(adminType)
                        + " effectué avec succès. Référence : "
                        + reference
        );

        saveNotification(admin);
    }

    // ==========================================
    // SAVE NOTIFICATION
    // ==========================================

    private Notification saveNotification(
            Notification notification) {

        if (notification == null) {

            throw new IllegalArgumentException(
                    "Notification is required"
            );
        }

        if (isBlank(notification.getType())) {

            throw new IllegalArgumentException(
                    "Notification type is required"
            );
        }

        if (isBlank(notification.getMessage())) {

            throw new IllegalArgumentException(
                    "Message is required"
            );
        }

        String type =
                normalize(notification.getType());

        notification.setType(type);

        // Determine category

        String category =
                isBlank(notification.getCategory())
                        ? resolveCategory(type)
                        : normalize(
                                notification.getCategory()
                        );

        if (!VALID_CATEGORIES.contains(category)) {

            throw new IllegalArgumentException(
                    "Invalid notification category"
            );
        }

        notification.setCategory(category);

        // Determine recipient role

        String role =
                isBlank(notification.getRecipientRole())
                        ? "CUSTOMER"
                        : normalize(
                                notification.getRecipientRole()
                        );

        if (!VALID_ROLES.contains(role)) {

            throw new IllegalArgumentException(
                    "Invalid recipient role"
            );
        }

        notification.setRecipientRole(role);

        // Customer ID validation

        Long customerId =
                notification.getCustomerId();

        if (customerId != null && customerId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid customer ID"
            );
        }

        if ("CUSTOMER".equals(role)
                && customerId == null) {

            throw new IllegalArgumentException(
                    "Customer ID is required"
            );
        }

        if ("CUSTOMER".equals(category)
                && customerId == null) {

            throw new IllegalArgumentException(
                    "Customer event requires a customer ID"
            );
        }

        // Account number required only for
        // account and transaction notifications.

        if (
                (
                        "ACCOUNT".equals(category)
                        || "TRANSACTION".equals(category)
                )
                && isBlank(
                        notification.getAccountNumber()
                )
        ) {

            throw new IllegalArgumentException(
                    "Account number is required"
            );
        }

        // Transaction reference validation

        if ("TRANSACTION".equals(category)
                && isBlank(
                        notification.getTransactionReference()
                )) {

            throw new IllegalArgumentException(
                    "Transaction reference is required"
            );
        }

        // Default title

        if (isBlank(notification.getTitle())) {

            notification.setTitle(
                    resolveTitle(type)
            );
        }

        // Default source service

        if (isBlank(notification.getSourceService())) {

            notification.setSourceService(
                    resolveSourceService(category)
            );

        } else {

            notification.setSourceService(
                    normalize(
                            notification.getSourceService()
                    )
            );
        }

        // Default event reference

        if (isBlank(notification.getEventReference())) {

            notification.setEventReference(
                    notification.getTransactionReference()
            );
        }

        // Check existing notification

        Notification existing =
                findExistingNotification(notification);

        if (existing != null) {

            logger.info(
                    "Notification already exists: {}",
                    notification.getEventReference()
            );

            return existing;
        }

        // Set server-controlled fields

        notification.setId(null);

        notification.setStatus("UNREAD");

        notification.setReadAt(null);

        notification.setCreatedAt(
                LocalDateTime.now()
        );

        // Save notification in PostgreSQL

        Notification savedNotification =
                notificationRepository.save(notification);

        // Notify Backoffice after commit

        if ("ADMIN".equals(role)) {

            broadcastAfterCommit(
                    "NOTIFICATION",
                    savedNotification
            );
        }

        logger.info(
                "Notification created. Type: {}, Role: {}, Reference: {}",
                type,
                role,
                savedNotification.getEventReference()
        );

        return savedNotification;
    }

    // ==========================================
    // DUPLICATE NOTIFICATION CHECK
    // ==========================================

    private Notification findExistingNotification(
            Notification notification) {

        if (isBlank(
                notification.getEventReference()
        )) {

            return null;
        }

        List<Notification> existingNotifications =
                notificationRepository.findByEventReference(
                        notification.getEventReference()
                );

        for (Notification existing : existingNotifications) {

            boolean sameType =
                    Objects.equals(
                            existing.getType(),
                            notification.getType()
                    );

            boolean sameRole =
                    Objects.equals(
                            existing.getRecipientRole(),
                            notification.getRecipientRole()
                    );

            boolean sameCustomer =
                    Objects.equals(
                            existing.getCustomerId(),
                            notification.getCustomerId()
                    );

            if (sameType
                    && sameRole
                    && (
                            "ADMIN".equals(
                                    notification.getRecipientRole()
                            )
                            || sameCustomer
                    )) {

                return existing;
            }
        }

        return null;
    }

    // ==========================================
    // GET ALL NOTIFICATIONS - LEGACY API
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification> getAllNotifications() {

        return notificationRepository
                .findAllByOrderByCreatedAtDesc();
    }

    // ==========================================
    // GET BACKOFFICE NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification> getBackofficeNotifications() {

        return notificationRepository
                .findBackofficeNotifications();
    }

    // ==========================================
    // GET ADMIN NOTIFICATIONS BY CATEGORY
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification>
    getBackofficeNotificationsByCategory(
            String category) {

        String normalizedCategory =
                normalize(category);

        if (!VALID_CATEGORIES.contains(
                normalizedCategory
        )) {

            throw new IllegalArgumentException(
                    "Invalid notification category"
            );
        }

        return notificationRepository
                .findByRecipientRoleAndCategoryOrderByCreatedAtDesc(
                        "ADMIN",
                        normalizedCategory
                );
    }

    // ==========================================
    // GET ADMIN UNREAD NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification>
    getBackofficeUnreadNotifications() {

        return notificationRepository
                .findBackofficeNotifications()
                .stream()
                .filter(notification ->
                        "UNREAD".equals(
                                notification.getStatus()
                        )
                )
                .toList();
    }

    // ==========================================
    // COUNT ADMIN UNREAD NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public long countBackofficeUnreadNotifications() {

        return notificationRepository
                .countBackofficeUnreadNotifications();
    }

    // ==========================================
    // GET CUSTOMER NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByCustomer(
            Long customerId) {

        validateCustomerId(customerId);

        return notificationRepository
                .findByCustomerIdOrderByCreatedAtDesc(
                        customerId
                )
                .stream()
                .filter(notification ->
                        notification.getRecipientRole() == null
                                || "CUSTOMER".equals(
                                        notification.getRecipientRole()
                                )
                )
                .toList();
    }

    // ==========================================
    // GET CUSTOMER UNREAD NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification>
    getCustomerUnreadNotifications(
            Long customerId) {

        return getNotificationsByCustomer(customerId)
                .stream()
                .filter(notification ->
                        "UNREAD".equals(
                                notification.getStatus()
                        )
                )
                .toList();
    }

    // ==========================================
    // COUNT CUSTOMER UNREAD NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public long countCustomerUnreadNotifications(
            Long customerId) {

        return getCustomerUnreadNotifications(
                customerId
        ).size();
    }

    // ==========================================
    // GET BY ACCOUNT
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByAccount(
            String accountNumber) {

        if (isBlank(accountNumber)) {

            throw new IllegalArgumentException(
                    "Account number is required"
            );
        }

        return notificationRepository
                .findByAccountNumberOrderByCreatedAtDesc(
                        accountNumber
                );
    }

    // ==========================================
    // GET BY STATUS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByStatus(
            String status) {

        return notificationRepository.findByStatus(
                validateStatus(status)
        );
    }

    // ==========================================
    // GET BY TRANSACTION
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByTransaction(
            String reference) {

        if (isBlank(reference)) {

            throw new IllegalArgumentException(
                    "Transaction reference is required"
            );
        }

        return notificationRepository
                .findByTransactionReference(reference);
    }

    // ==========================================
    // GET BY EVENT REFERENCE
    // ==========================================

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByEvent(
            String eventReference) {

        if (isBlank(eventReference)) {

            throw new IllegalArgumentException(
                    "Event reference is required"
            );
        }

        return notificationRepository
                .findByEventReference(eventReference);
    }

    // ==========================================
    // MARK ADMIN NOTIFICATION AS READ
    // ==========================================

    @Transactional
    public Notification markAdminNotificationAsRead(
            Long notificationId) {

        Notification notification =
                notificationRepository.findById(
                        notificationId
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Notification not found"
                        )
                );

        String role =
                notification.getRecipientRole();

        if (role != null && !"ADMIN".equals(role)) {

            throw new IllegalArgumentException(
                    "Admin notification not found"
            );
        }

        return markAsRead(notification, true);
    }

    // ==========================================
    // MARK CUSTOMER NOTIFICATION AS READ
    // ==========================================

    @Transactional
    public Notification markCustomerNotificationAsRead(
            Long notificationId,
            Long customerId) {

        validateCustomerId(customerId);

        Notification notification =
                notificationRepository.findById(
                        notificationId
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Notification not found"
                        )
                );

        boolean sameCustomer =
                Objects.equals(
                        notification.getCustomerId(),
                        customerId
                );

        String role =
                notification.getRecipientRole();

        boolean customerNotification =
                role == null || "CUSTOMER".equals(role);

        if (!sameCustomer || !customerNotification) {

            throw new IllegalArgumentException(
                    "Customer notification not found"
            );
        }

        return markAsRead(notification, false);
    }

    // ==========================================
    // MARK ALL ADMIN NOTIFICATIONS AS READ
    // ==========================================

    @Transactional
    public int markAllAdminNotificationsAsRead() {

        List<Notification> notifications =
                getBackofficeUnreadNotifications();

        LocalDateTime now = LocalDateTime.now();

        for (Notification notification : notifications) {

            notification.setStatus("READ");

            notification.setReadAt(now);
        }

        notificationRepository.saveAll(notifications);

        if (!notifications.isEmpty()) {

            broadcastAfterCommit(
                    "NOTIFICATIONS_READ",
                    notifications.size()
            );
        }

        return notifications.size();
    }

    // ==========================================
    // MARK ALL CUSTOMER NOTIFICATIONS AS READ
    // ==========================================

    @Transactional
    public int markAllCustomerNotificationsAsRead(
            Long customerId) {

        List<Notification> notifications =
                getCustomerUnreadNotifications(
                        customerId
                );

        LocalDateTime now = LocalDateTime.now();

        for (Notification notification : notifications) {

            notification.setStatus("READ");

            notification.setReadAt(now);
        }

        notificationRepository.saveAll(notifications);

        return notifications.size();
    }

    // ==========================================
    // UPDATE READ STATUS
    // ==========================================

    private Notification markAsRead(
            Notification notification,
            boolean notifyBackoffice) {

        if ("READ".equals(
                notification.getStatus()
        )) {

            return notification;
        }

        notification.setStatus("READ");

        notification.setReadAt(
                LocalDateTime.now()
        );

        Notification saved =
                notificationRepository.save(
                        notification
                );

        if (notifyBackoffice) {

            broadcastAfterCommit(
                    "NOTIFICATION_UPDATED",
                    saved
            );
        }

        return saved;
    }

    // ==========================================
    // WEBSOCKET BROADCAST AFTER COMMIT
    // ==========================================

    private void broadcastAfterCommit(
            String event,
            Object data) {

        afterCommit(() -> {

            try {

                webSocketHandler.broadcastEvent(
                        event,
                        data
                );

            } catch (Exception ex) {

                logger.error(
                        "WebSocket event failed: {}",
                        event,
                        ex
                );
            }
        });
    }

    // ==========================================
    // TRANSACTION SYNCHRONIZATION
    // ==========================================

    private void afterCommit(Runnable action) {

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

                                action.run();
                            }
                        }
                );
    }

    // ==========================================
    // RESOLVE NOTIFICATION CATEGORY
    // ==========================================

    private String resolveCategory(String type) {

        String value = normalize(type);

        if (value.startsWith("CUSTOMER_")
                || "REGISTRATION_REQUEST".equals(value)
                || "CUSTOMER_DECISION".equals(value)
                || "PROFILE_UPDATED".equals(value)) {

            return "CUSTOMER";
        }

        if (value.startsWith("ACCOUNT_")) {

            return "ACCOUNT";
        }

        if (value.startsWith("TRANSFER_")
                || value.startsWith("TRANSACTION_")
                || "VIREMENT".equals(value)
                || "DEPOT".equals(value)
                || "RETRAIT".equals(value)
                || "DEPOSIT".equals(value)
                || "WITHDRAWAL".equals(value)) {

            return "TRANSACTION";
        }

        if ("PASSWORD_CHANGED".equals(value)
                || "PIN_CHANGED".equals(value)
                || "LOGIN_ALERT".equals(value)) {

            return "SECURITY";
        }

        return "GENERAL";
    }

    // ==========================================
    // RESOLVE NOTIFICATION TITLE
    // ==========================================

    private String resolveTitle(String type) {

        return switch (normalize(type)) {

            case "CUSTOMER_CREATED",
                 "REGISTRATION_REQUEST" ->
                    "Nouveau client";

            case "CUSTOMER_APPROVED" ->
                    "Client approuvé";

            case "CUSTOMER_REJECTED" ->
                    "Client rejeté";

            case "CUSTOMER_UPDATED",
                 "PROFILE_UPDATED" ->
                    "Profil client modifié";

            case "CUSTOMER_DELETED" ->
                    "Client supprimé";

            case "ACCOUNT_CREATED" ->
                    "Nouveau compte bancaire";

            case "ACCOUNT_BLOCKED" ->
                    "Compte bloqué";

            case "ACCOUNT_ACTIVATED" ->
                    "Compte activé";

            case "ACCOUNT_CLOSED" ->
                    "Compte fermé";

            case "ACCOUNT_UPDATED" ->
                    "Compte modifié";

            case "TRANSFER_SENT",
                 "VIREMENT" ->
                    "Virement envoyé";

            case "TRANSFER_RECEIVED" ->
                    "Virement reçu";

            case "TRANSFER_COMPLETED" ->
                    "Nouveau virement";

            case "DEPOT", "DEPOSIT" ->
                    "Nouveau dépôt";

            case "RETRAIT", "WITHDRAWAL" ->
                    "Nouveau retrait";

            case "PASSWORD_CHANGED" ->
                    "Mot de passe modifié";

            case "PIN_CHANGED" ->
                    "Code PIN modifié";

            case "LOGIN_ALERT" ->
                    "Alerte de connexion";

            default ->
                    "Notification D17";
        };
    }

    // ==========================================
    // RESOLVE SOURCE SERVICE
    // ==========================================

    private String resolveSourceService(
            String category) {

        return switch (category) {

            case "CUSTOMER", "SECURITY" ->
                    "CUSTOMER_SERVICE";

            case "ACCOUNT" ->
                    "ACCOUNT_SERVICE";

            case "TRANSACTION" ->
                    "TRANSACTION_SERVICE";

            default ->
                    "NOTIFICATION_SERVICE";
        };
    }

    // ==========================================
    // VALIDATE CUSTOMER ID
    // ==========================================

    private void validateCustomerId(
            Long customerId) {

        if (customerId == null || customerId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid customer ID"
            );
        }
    }

    // ==========================================
    // VALIDATE STATUS
    // ==========================================

    private String validateStatus(String status) {

        String value = normalize(status);

        if (!"READ".equals(value)
                && !"UNREAD".equals(value)) {

            throw new IllegalArgumentException(
                    "Invalid notification status"
            );
        }

        return value;
    }

    // ==========================================
    // STRING HELPERS
    // ==========================================

    private String normalize(String value) {

        return value == null
                ? ""
                : value.trim()
                       .toUpperCase(Locale.ROOT);
    }

    private boolean isBlank(String value) {

        return value == null || value.isBlank();
    }
}
