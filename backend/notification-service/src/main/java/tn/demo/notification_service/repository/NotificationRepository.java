
package tn.demo.notification_service.repository;

import tn.demo.notification_service.entity.Notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    // ==========================================
    // EXISTING METHODS
    // ==========================================

    List<Notification> findByCustomerId(
            Long customerId
    );

    List<Notification> findByAccountNumber(
            String accountNumber
    );

    List<Notification> findByStatus(
            String status
    );

    List<Notification> findByTransactionReference(
            String transactionReference
    );

    // ==========================================
    // ALL NOTIFICATIONS
    // ==========================================

    List<Notification> findAllByOrderByCreatedAtDesc();

    // ==========================================
    // CUSTOMER NOTIFICATIONS
    // ==========================================

    List<Notification>
    findByCustomerIdOrderByCreatedAtDesc(
            Long customerId
    );

    List<Notification>
    findByCustomerIdAndRecipientRoleOrderByCreatedAtDesc(
            Long customerId,
            String recipientRole
    );

    List<Notification>
    findByCustomerIdAndRecipientRoleAndStatusOrderByCreatedAtDesc(
            Long customerId,
            String recipientRole,
            String status
    );

    // ==========================================
    // ADMIN NOTIFICATIONS
    // ==========================================

    List<Notification>
    findByRecipientRoleOrderByCreatedAtDesc(
            String recipientRole
    );

    List<Notification>
    findByRecipientRoleAndStatusOrderByCreatedAtDesc(
            String recipientRole,
            String status
    );

    // ==========================================
    // FILTER BY CATEGORY
    // ==========================================

    List<Notification>
    findByCategoryOrderByCreatedAtDesc(
            String category
    );

    List<Notification>
    findByRecipientRoleAndCategoryOrderByCreatedAtDesc(
            String recipientRole,
            String category
    );

    // ==========================================
    // FILTER BY TYPE
    // ==========================================

    List<Notification>
    findByTypeOrderByCreatedAtDesc(
            String type
    );

    // ==========================================
    // FILTER BY SOURCE SERVICE
    // ==========================================

    List<Notification>
    findBySourceServiceOrderByCreatedAtDesc(
            String sourceService
    );

    // ==========================================
    // FILTER BY ACCOUNT
    // ==========================================

    List<Notification>
    findByAccountNumberOrderByCreatedAtDesc(
            String accountNumber
    );

    // ==========================================
    // EVENT REFERENCE
    // ==========================================

    List<Notification> findByEventReference(
            String eventReference
    );

    boolean existsByEventReferenceAndTypeAndRecipientRole(
            String eventReference,
            String type,
            String recipientRole
    );

    boolean existsByEventReferenceAndTypeAndRecipientRoleAndCustomerId(
            String eventReference,
            String type,
            String recipientRole,
            Long customerId
    );

    // ==========================================
    // UNREAD NOTIFICATIONS COUNTER
    // ==========================================

    long countByStatus(
            String status
    );

    long countByRecipientRoleAndStatus(
            String recipientRole,
            String status
    );

    long countByCustomerIdAndRecipientRoleAndStatus(
            Long customerId,
            String recipientRole,
            String status
    );

    // ==========================================
    // MARK AS READ - SCOPED LOOKUP
    // ==========================================

    Optional<Notification> findByIdAndRecipientRole(
            Long id,
            String recipientRole
    );

    Optional<Notification>
    findByIdAndCustomerIdAndRecipientRole(
            Long id,
            Long customerId,
            String recipientRole
    );

    // ==========================================
    // LEGACY NOTIFICATIONS
    // ==========================================

    List<Notification>
    findByRecipientRoleIsNullOrderByCreatedAtDesc();

    // ==========================================
    // BACKOFFICE NOTIFICATIONS
    // ==========================================

    @Query("""
            SELECT n
            FROM Notification n
            WHERE n.recipientRole = 'ADMIN'
               OR n.recipientRole IS NULL
            ORDER BY n.createdAt DESC, n.id DESC
            """)
    List<Notification> findBackofficeNotifications();

    // ==========================================
    // BACKOFFICE UNREAD COUNTER
    // ==========================================

    @Query("""
            SELECT COUNT(n)
            FROM Notification n
            WHERE n.status = 'UNREAD'
              AND (
                    n.recipientRole = 'ADMIN'
                    OR n.recipientRole IS NULL
                  )
            """)
    long countBackofficeUnreadNotifications();
}
