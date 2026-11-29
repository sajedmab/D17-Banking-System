
package tn.demo.notification_service.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.demo.notification_service.dto.NotificationRequest;
import tn.demo.notification_service.websocket.DashboardWebSocketHandler;
import tn.demo.notification_service.email.EmailService;
import tn.demo.notification_service.entity.Notification;
import tn.demo.notification_service.service.NotificationService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Locale;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final EmailService emailService;
    private final DashboardWebSocketHandler webSocketHandler;

    public NotificationController(
            NotificationService notificationService,
            EmailService emailService,
            DashboardWebSocketHandler webSocketHandler) {

        this.notificationService = notificationService;
        this.emailService = emailService;
        this.webSocketHandler = webSocketHandler;
    }

    // ==========================================
    // CREATE STANDARD NOTIFICATION
    // ==========================================

    @PostMapping
    public ResponseEntity<Notification> createNotification(
            @RequestBody Notification notification) {

        Notification created =
                notificationService.createNotification(
                        notification
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(created);
    }

    // ==========================================
    // CREATE GENERAL EVENT NOTIFICATION
    // ==========================================

    @PostMapping("/events")
    public ResponseEntity<?> createEventNotification(
            @RequestBody NotificationRequest request) {

        Notification notification =
                notificationService.createGeneralNotification(
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        Map.of(
                                "success", true,
                                "message", "Notification registered",
                                "notification", notification
                        )
                );
    }

    // ==========================================
    // TRANSFER NOTIFICATION + EMAIL
    // ==========================================

    @PostMapping("/transfer")
    public ResponseEntity<?> sendTransferNotification(
            @RequestBody TransferNotificationRequest request) {

        if (request == null) {

            return badRequest(
                    "Transfer information is required"
            );
        }

        if (request.recipientCustomerId() == null
                || request.recipientCustomerId() <= 0
                || isBlank(request.recipientEmail())
                || isBlank(request.recipientName())
                || isBlank(request.senderName())
                || isBlank(request.senderAccountNumber())
                || isBlank(request.recipientAccountNumber())
                || request.amount() == null
                || request.amount().signum() <= 0
                || request.newBalance() == null
                || isBlank(request.transactionReference())
                || isBlank(request.transactionDate())) {

            return badRequest(
                    "Invalid or missing transfer information"
            );
        }

        Notification notification =
                notificationService.createTransferNotification(
                        request.recipientCustomerId(),
                        request.recipientEmail(),
                        request.recipientName(),
                        request.senderName(),
                        request.senderAccountNumber(),
                        request.recipientAccountNumber(),
                        request.amount(),
                        request.newBalance(),
                        request.currency(),
                        request.transactionReference(),
                        request.transactionDate()
                );

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Transfer notification registered",
                        "transactionReference",
                        request.transactionReference(),
                        "notification", notification
                )
        );
    }

    // ==========================================
    // REGISTRATION REQUEST EMAIL
    // ==========================================

    @PostMapping("/registration-request")
    public ResponseEntity<String> sendRegistrationRequest(
            @RequestBody RegistrationRequest request) {

        if (request == null
                || isBlank(request.firstName())
                || isBlank(request.lastName())
                || isBlank(request.email())
                || isBlank(request.approveUrl())
                || isBlank(request.rejectUrl())) {

            return ResponseEntity.badRequest()
                    .body(
                            "Required registration information is missing"
                    );
        }

        emailService.sendAdminRegistrationRequest(
                request.firstName(),
                request.lastName(),
                request.email(),
                request.phone(),
                request.approveUrl(),
                request.rejectUrl()
        );

        // Preserve existing WebSocket event

        webSocketHandler.broadcastEvent(
                "REGISTRATION_REQUEST",
                Map.of(
                        "firstName", request.firstName(),
                        "lastName", request.lastName(),
                        "email", request.email(),
                        "phone", request.phone() != null
                                ? request.phone()
                                : ""
                )
        );

        return ResponseEntity.ok(
                "Registration request email sent"
        );
    }

    // ==========================================
    // CUSTOMER DECISION EMAIL
    // ==========================================

    @PostMapping("/customer-decision")
    public ResponseEntity<String> sendCustomerDecision(
            @RequestBody DecisionRequest request) {

        if (request == null
                || isBlank(request.email())
                || isBlank(request.status())) {

            return ResponseEntity.badRequest()
                    .body("Email and status are required");
        }

        String status = request.status()
                .trim()
                .toUpperCase(Locale.ROOT);

        if ("ACTIVE".equals(status)) {

            emailService.sendCustomerApprovalEmail(
                    request.email()
            );

        } else if ("REJECTED".equals(status)) {

            emailService.sendCustomerRejectionEmail(
                    request.email()
            );

        } else {

            return ResponseEntity.badRequest()
                    .body("Invalid customer status");
        }

        // Preserve existing WebSocket event

        webSocketHandler.broadcastEvent(
                "CUSTOMER_DECISION",
                Map.of(
                        "email", request.email(),
                        "status", status
                )
        );

        return ResponseEntity.ok(
                "Customer decision email sent"
        );
    }

    // ==========================================
    // GET ALL NOTIFICATIONS - LEGACY API
    // ==========================================

    @GetMapping
    public ResponseEntity<List<Notification>>
    getAllNotifications() {

        return ResponseEntity.ok(
                notificationService.getAllNotifications()
        );
    }

    // ==========================================
    // GET BACKOFFICE NOTIFICATIONS
    // ==========================================

    @GetMapping("/admin")
    public ResponseEntity<List<Notification>>
    getAdminNotifications() {

        return ResponseEntity.ok(
                notificationService
                        .getBackofficeNotifications()
        );
    }

    // ==========================================
    // GET ADMIN UNREAD NOTIFICATIONS
    // ==========================================

    @GetMapping("/admin/unread")
    public ResponseEntity<List<Notification>>
    getAdminUnreadNotifications() {

        return ResponseEntity.ok(
                notificationService
                        .getBackofficeUnreadNotifications()
        );
    }

    // ==========================================
    // COUNT ADMIN UNREAD NOTIFICATIONS
    // ==========================================

    @GetMapping("/admin/count")
    public ResponseEntity<Map<String, Long>>
    countAdminUnreadNotifications() {

        long count =
                notificationService
                        .countBackofficeUnreadNotifications();

        return ResponseEntity.ok(
                Map.of("count", count)
        );
    }

    // ==========================================
    // GET ADMIN NOTIFICATIONS BY CATEGORY
    // ==========================================

    @GetMapping("/admin/category/{category}")
    public ResponseEntity<List<Notification>>
    getAdminNotificationsByCategory(
            @PathVariable String category) {

        return ResponseEntity.ok(
                notificationService
                        .getBackofficeNotificationsByCategory(
                                category
                        )
        );
    }

    // ==========================================
    // MARK ADMIN NOTIFICATION AS READ
    // ==========================================

    @PatchMapping("/admin/{id}/read")
    public ResponseEntity<?> markAdminNotificationAsRead(
            @PathVariable Long id) {

        Notification notification =
                notificationService
                        .markAdminNotificationAsRead(id);

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Notification marked as read",
                        "notification", notification
                )
        );
    }

    // ==========================================
    // MARK ALL ADMIN NOTIFICATIONS AS READ
    // ==========================================

    @PatchMapping("/admin/read-all")
    public ResponseEntity<?> markAllAdminNotificationsAsRead() {

        int updated =
                notificationService
                        .markAllAdminNotificationsAsRead();

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Notifications marked as read",
                        "updated", updated
                )
        );
    }

    // ==========================================
    // GET CUSTOMER NOTIFICATIONS
    // ==========================================

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<Notification>>
    getNotificationsByCustomer(
            @PathVariable Long customerId) {

        return ResponseEntity.ok(
                notificationService
                        .getNotificationsByCustomer(customerId)
        );
    }

    // ==========================================
    // GET CUSTOMER UNREAD NOTIFICATIONS
    // ==========================================

    @GetMapping("/customer/{customerId}/unread")
    public ResponseEntity<List<Notification>>
    getCustomerUnreadNotifications(
            @PathVariable Long customerId) {

        return ResponseEntity.ok(
                notificationService
                        .getCustomerUnreadNotifications(
                                customerId
                        )
        );
    }

    // ==========================================
    // COUNT CUSTOMER UNREAD NOTIFICATIONS
    // ==========================================

    @GetMapping("/customer/{customerId}/count")
    public ResponseEntity<Map<String, Long>>
    countCustomerUnreadNotifications(
            @PathVariable Long customerId) {

        long count =
                notificationService
                        .countCustomerUnreadNotifications(
                                customerId
                        );

        return ResponseEntity.ok(
                Map.of("count", count)
        );
    }

    // ==========================================
    // MARK CUSTOMER NOTIFICATION AS READ
    // ==========================================

    @PatchMapping("/customer/{customerId}/{id}/read")
    public ResponseEntity<?> markCustomerNotificationAsRead(
            @PathVariable Long customerId,
            @PathVariable Long id) {

        Notification notification =
                notificationService
                        .markCustomerNotificationAsRead(
                                id,
                                customerId
                        );

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Notification marked as read",
                        "notification", notification
                )
        );
    }

    // ==========================================
    // MARK ALL CUSTOMER NOTIFICATIONS AS READ
    // ==========================================

    @PatchMapping("/customer/{customerId}/read-all")
    public ResponseEntity<?> markAllCustomerNotificationsAsRead(
            @PathVariable Long customerId) {

        int updated =
                notificationService
                        .markAllCustomerNotificationsAsRead(
                                customerId
                        );

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Notifications marked as read",
                        "updated", updated
                )
        );
    }

    // ==========================================
    // GET NOTIFICATIONS BY ACCOUNT
    // ==========================================

    @GetMapping("/account/{accountNumber}")
    public ResponseEntity<List<Notification>>
    getNotificationsByAccount(
            @PathVariable String accountNumber) {

        return ResponseEntity.ok(
                notificationService
                        .getNotificationsByAccount(
                                accountNumber
                        )
        );
    }

    // ==========================================
    // GET NOTIFICATIONS BY STATUS
    // ==========================================

    @GetMapping("/status/{status}")
    public ResponseEntity<List<Notification>>
    getNotificationsByStatus(
            @PathVariable String status) {

        return ResponseEntity.ok(
                notificationService
                        .getNotificationsByStatus(status)
        );
    }

    // ==========================================
    // GET NOTIFICATIONS BY TRANSACTION
    // ==========================================

    @GetMapping("/transaction/{reference}")
    public ResponseEntity<List<Notification>>
    getNotificationsByTransaction(
            @PathVariable String reference) {

        return ResponseEntity.ok(
                notificationService
                        .getNotificationsByTransaction(
                                reference
                        )
        );
    }

    // ==========================================
    // GET NOTIFICATIONS BY EVENT REFERENCE
    // ==========================================

    @GetMapping("/event/{reference}")
    public ResponseEntity<List<Notification>>
    getNotificationsByEvent(
            @PathVariable String reference) {

        return ResponseEntity.ok(
                notificationService
                        .getNotificationsByEvent(
                                reference
                        )
        );
    }

    // ==========================================
    // HANDLE VALIDATION ERRORS
    // ==========================================

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>>
    handleIllegalArgumentException(
            IllegalArgumentException ex) {

        String message = ex.getMessage();

        if (message == null || message.isBlank()) {
            message = "Invalid request";
        }

        return badRequest(message);
    }

    // ==========================================
    // ERROR RESPONSE HELPER
    // ==========================================

    private ResponseEntity<Map<String, Object>>
    badRequest(String message) {

        return ResponseEntity.badRequest()
                .body(
                        Map.of(
                                "success", false,
                                "message", message
                        )
                );
    }

    // ==========================================
    // VALIDATION HELPER
    // ==========================================

    private boolean isBlank(String value) {

        return value == null || value.isBlank();
    }

    // ==========================================
    // REGISTRATION REQUEST DTO
    // ==========================================

    public record RegistrationRequest(

            String firstName,

            String lastName,

            String email,

            String phone,

            String approveUrl,

            String rejectUrl

    ) {}

    // ==========================================
    // CUSTOMER DECISION DTO
    // ==========================================

    public record DecisionRequest(

            String email,

            String status

    ) {}

    // ==========================================
    // TRANSFER NOTIFICATION DTO
    // ==========================================

    public record TransferNotificationRequest(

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

            String transactionDate

    ) {}
}
