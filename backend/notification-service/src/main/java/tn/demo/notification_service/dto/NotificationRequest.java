
package tn.demo.notification_service.dto;

public record NotificationRequest(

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

) {
}
