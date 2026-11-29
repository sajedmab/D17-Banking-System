
package tn.demo.notification_service.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@Service
public class TransferEmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;

    public TransferEmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendTransferReceivedEmail(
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
    ) {

        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "Recipient email is required"
            );
        }

        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Invalid transfer amount"
            );
        }

        if (newBalance == null) {
            throw new IllegalArgumentException(
                    "New balance is required"
            );
        }

        if (currency == null || currency.isBlank()) {
            currency = "TND";
        }

        String formattedAmount = formatAmount(amount);
        String formattedBalance = formatAmount(newBalance);

        String maskedSenderAccount =
                maskAccount(senderAccountNumber);

        String maskedRecipientAccount =
                maskAccount(recipientAccountNumber);

        String subject = "D17 - Confirmation de virement reçu";

        // ==========================================
        // PLAIN TEXT VERSION
        // ==========================================

        String plainText = """
                Bonjour %s,

                Nous vous confirmons la réception d'un virement
                sur votre compte D17.

                Montant reçu : %s %s
                Expéditeur : %s
                Compte expéditeur : %s
                Compte bénéficiaire : %s
                Référence : %s
                Date : %s
                Statut : Effectué

                Votre solde actualisé : %s %s

                Cette notification concerne une opération
                effectuée sur votre compte D17.

                Si vous ne reconnaissez pas cette opération,
                veuillez contacter votre service client.

                Cordialement,
                Service Notifications D17
                """.formatted(
                recipientName,
                formattedAmount,
                currency,
                senderName,
                maskedSenderAccount,
                maskedRecipientAccount,
                transactionReference,
                transactionDate,
                formattedBalance,
                currency
        );

        // ==========================================
        // HTML VERSION
        // ==========================================

        String html = """
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport"
                          content="width=device-width, initial-scale=1.0">
                    <title>Notification D17</title>
                </head>

                <body style="
                    margin:0;
                    padding:24px 12px;
                    background-color:#f3f5f8;
                    font-family:Arial,Helvetica,sans-serif;
                    color:#1f2937;
                ">

                    <table role="presentation"
                           width="100%%"
                           cellspacing="0"
                           cellpadding="0">

                        <tr>
                            <td align="center">

                                <table role="presentation"
                                       width="100%%"
                                       cellspacing="0"
                                       cellpadding="0"
                                       style="
                                           max-width:560px;
                                           background:#ffffff;
                                           border:1px solid #e5e7eb;
                                           border-radius:12px;
                                       ">

                                    <tr>
                                        <td style="
                                            padding:26px;
                                            background:#173b91;
                                            color:#ffffff;
                                            border-radius:12px 12px 0 0;
                                        ">

                                            <div style="
                                                font-size:28px;
                                                font-weight:bold;
                                            ">
                                                D17
                                            </div>

                                            <div style="
                                                font-size:13px;
                                                margin-top:6px;
                                            ">
                                                Service Notifications
                                            </div>

                                        </td>
                                    </tr>

                                    <tr>
                                        <td style="padding:28px;">

                                            <h2 style="
                                                font-size:22px;
                                                margin:0 0 20px;
                                            ">
                                                Virement reçu
                                            </h2>

                                            <p>Bonjour %s,</p>

                                            <p style="line-height:1.6;">
                                                Nous vous confirmons la
                                                réception d'un virement
                                                sur votre compte D17.
                                            </p>

                                            <div style="
                                                background:#f0fdf4;
                                                border:1px solid #bbf7d0;
                                                border-radius:8px;
                                                padding:22px;
                                                text-align:center;
                                                margin:24px 0;
                                            ">

                                                <div style="
                                                    font-size:14px;
                                                    color:#166534;
                                                ">
                                                    Montant reçu
                                                </div>

                                                <div style="
                                                    font-size:30px;
                                                    font-weight:bold;
                                                    color:#15803d;
                                                    margin-top:10px;
                                                ">
                                                    +%s %s
                                                </div>

                                            </div>

                                            <h3 style="font-size:16px;">
                                                Détails du virement
                                            </h3>

                                            <table width="100%%"
                                                   cellspacing="0"
                                                   cellpadding="10"
                                                   style="
                                                       font-size:13px;
                                                       border-collapse:collapse;
                                                   ">

                                                <tr style="background:#f8fafc;">
                                                    <td>Expéditeur</td>
                                                    <td align="right">
                                                        <strong>%s</strong>
                                                    </td>
                                                </tr>

                                                <tr>
                                                    <td>Compte expéditeur</td>
                                                    <td align="right">%s</td>
                                                </tr>

                                                <tr style="background:#f8fafc;">
                                                    <td>Compte bénéficiaire</td>
                                                    <td align="right">%s</td>
                                                </tr>

                                                <tr>
                                                    <td>Référence</td>
                                                    <td align="right">%s</td>
                                                </tr>

                                                <tr style="background:#f8fafc;">
                                                    <td>Date</td>
                                                    <td align="right">%s</td>
                                                </tr>

                                                <tr>
                                                    <td>Statut</td>
                                                    <td align="right"
                                                        style="color:#15803d;">
                                                        Effectué
                                                    </td>
                                                </tr>

                                            </table>

                                            <div style="
                                                margin-top:24px;
                                                padding:20px;
                                                background:#eff6ff;
                                                border-radius:8px;
                                            ">

                                                <div style="
                                                    color:#475569;
                                                    font-size:13px;
                                                ">
                                                    Votre solde actualisé
                                                </div>

                                                <div style="
                                                    font-size:25px;
                                                    color:#173b91;
                                                    font-weight:bold;
                                                    margin-top:8px;
                                                ">
                                                    %s %s
                                                </div>

                                            </div>

                                            <p style="
                                                margin-top:24px;
                                                font-size:13px;
                                                line-height:1.6;
                                                color:#64748b;
                                            ">
                                                Si vous ne reconnaissez pas
                                                cette opération, veuillez
                                                contacter votre service client.
                                            </p>

                                            <p style="font-size:14px;">
                                                Cordialement,<br>
                                                Service Notifications D17
                                            </p>

                                        </td>
                                    </tr>

                                    <tr>
                                        <td style="
                                            padding:20px;
                                            background:#f8fafc;
                                            border-top:1px solid #e5e7eb;
                                            text-align:center;
                                            font-size:12px;
                                            color:#64748b;
                                            border-radius:0 0 12px 12px;
                                        ">

                                            Notification automatique D17.
                                            <br>
                                            Ce message concerne une
                                            opération sur votre compte.

                                        </td>
                                    </tr>

                                </table>

                            </td>
                        </tr>

                    </table>

                </body>
                </html>
                """.formatted(
                escapeHtml(recipientName),
                escapeHtml(formattedAmount),
                escapeHtml(currency),
                escapeHtml(senderName),
                escapeHtml(maskedSenderAccount),
                escapeHtml(maskedRecipientAccount),
                escapeHtml(transactionReference),
                escapeHtml(transactionDate),
                escapeHtml(formattedBalance),
                escapeHtml(currency)
        );

        // ==========================================
        // SEND EMAIL
        // ==========================================

        try {

            MimeMessage message =
                    mailSender.createMimeMessage();

            MimeMessageHelper helper =
                    new MimeMessageHelper(
                            message,
                            true,
                            "UTF-8"
                    );

            helper.setFrom(
                    senderEmail,
                    "D17 Notifications"
            );

            helper.setReplyTo(senderEmail);

            helper.setTo(recipientEmail.trim());

            helper.setSubject(subject);

            // Plain Text + HTML
            helper.setText(plainText, html);

            mailSender.send(message);

        } catch (
                MessagingException |
                UnsupportedEncodingException e
        ) {

            throw new RuntimeException(
                    "Unable to send transfer email",
                    e
            );
        }
    }

    // ==========================================
    // FORMAT AMOUNT
    // ==========================================

    private String formatAmount(BigDecimal amount) {

        DecimalFormatSymbols symbols =
                new DecimalFormatSymbols(Locale.FRANCE);

        DecimalFormat formatter =
                new DecimalFormat("#,##0.000", symbols);

        return formatter.format(amount);
    }

    // ==========================================
    // MASK ACCOUNT NUMBER
    // ==========================================

    private String maskAccount(String accountNumber) {

        if (accountNumber == null ||
                accountNumber.isBlank()) {
            return "Non disponible";
        }

        if (accountNumber.length() <= 4) {
            return "****";
        }

        return "**** " + accountNumber.substring(
                accountNumber.length() - 4
        );
    }

    // ==========================================
    // HTML SECURITY
    // ==========================================

    private String escapeHtml(String value) {

        return value == null
                ? ""
                : HtmlUtils.htmlEscape(value);
    }
}
