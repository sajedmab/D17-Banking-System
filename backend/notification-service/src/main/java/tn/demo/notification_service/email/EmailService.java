
package tn.demo.notification_service.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;

    @Value("${app.admin.email}")
    private String adminEmail;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    // Send HTML registration request to administrator
    public void sendAdminRegistrationRequest(
            String firstName,
            String lastName,
            String customerEmail,
            String phone,
            String approveUrl,
            String rejectUrl) {

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper =
                    new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(senderEmail);
            helper.setTo(adminEmail);
            helper.setSubject("Nouvelle demande de création de compte");

            String html =
                    "<h2>Nouvelle demande d'inscription</h2>" +
                    "<p>Une nouvelle demande attend votre validation.</p>" +
                    "<ul>" +
                    "<li><b>Nom :</b> " + escapeHtml(lastName) + "</li>" +
                    "<li><b>Prénom :</b> " + escapeHtml(firstName) + "</li>" +
                    "<li><b>Email :</b> " + escapeHtml(customerEmail) + "</li>" +
                    "<li><b>Téléphone :</b> " + escapeHtml(phone) + "</li>" +
                    "</ul>" +
                    "<p><b>Statut :</b> PENDING</p>" +
                    "<a href=\"" + escapeHtml(approveUrl) + "\" " +
                    "style=\"background:#16a34a;color:white;padding:12px 22px;" +
                    "text-decoration:none;border-radius:6px;display:inline-block;\">" +
                    "VALIDER</a> " +
                    "<a href=\"" + escapeHtml(rejectUrl) + "\" " +
                    "style=\"background:#dc2626;color:white;padding:12px 22px;" +
                    "text-decoration:none;border-radius:6px;display:inline-block;\">" +
                    "NON VALIDE</a>";

            helper.setText(html, true);
            mailSender.send(message);

        } catch (MessagingException e) {
            throw new RuntimeException("Unable to create admin email", e);
        }
    }

    // Send confirmation to customer
    public void sendCustomerApprovalEmail(String customerEmail) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(customerEmail);
        message.setSubject("Confirmation de votre compte");

        message.setText(
                "Bonjour,\n\n" +
                "Votre compte de démonstration a été approuvé.\n" +
                "Vous pouvez maintenant accéder à l'application.\n\n" +
                "Merci."
        );

        mailSender.send(message);
    }

    // Send rejection email to customer
    public void sendCustomerRejectionEmail(String customerEmail) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(customerEmail);
        message.setSubject("Réponse à votre demande");

        message.setText(
                "Bonjour,\n\n" +
                "Votre demande de création de compte de démonstration " +
                "n'a malheureusement pas été acceptée.\n\n" +
                "Merci."
        );

        mailSender.send(message);
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
