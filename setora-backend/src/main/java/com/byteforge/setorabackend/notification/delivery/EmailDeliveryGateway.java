package com.byteforge.setorabackend.notification.delivery;

import com.byteforge.setorabackend.notification.NotificationMessage;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Slf4j
@Component
public class EmailDeliveryGateway implements DeliveryGateway {

    private static final String LOGO_ID = "setoraLogo";
    private static final ClassPathResource LOGO = new ClassPathResource("mail/setora-logo.png");
    private static final String FOOTER = "This is a generated message, please do not reply.";

    private static final String ACCENT = "#45CDB5";
    private static final String TEXT = "#1F2328";
    private static final String MUTED = "#6B7280";

    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String from;
    private final String redirectTo;

    public EmailDeliveryGateway(
            JavaMailSender mailSender,
            @Value("${setora.mail.enabled:false}") boolean enabled,
            @Value("${setora.mail.from:}") String fromAddress,
            @Value("${setora.mail.from-name:Setora}") String fromName,
            @Value("${setora.mail.redirect-to:}") String redirectTo) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        // shown as "Setora" in the inbox; the address is still the authenticated Gmail account
        this.from = (fromName == null || fromName.isBlank()) ? fromAddress : fromName + " <" + fromAddress + ">";
        this.redirectTo = redirectTo;
    }

    // runs on its own thread, outside any database transaction
    @Async
    @Override
    public void deliver(NotificationMessage message) {
        if (message.email() == null || message.email().isBlank()) {
            log.debug("No email address, skipping email for {}", message.kind());
            return;
        }

        if (!enabled) {
            log.info("EMAIL (sending disabled) to {}: {} - {}", message.email(), message.title(), message.body());
            return;
        }

        // in development every email can go to one inbox, the seeded users have fake addresses
        String to = (redirectTo == null || redirectTo.isBlank()) ? message.email() : redirectTo;

        mailSender.send(buildMail(message, to));
        log.info("EMAIL sent to {} (recipient {}): {}", to, message.email(), message.title());
    }

    private MimeMessage buildMail(NotificationMessage message, String to) {
        try {
            MimeMessage mail = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mail, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(message.title());
            // plain text for clients without HTML, HTML for the rest
            helper.setText(message.body() + "\n\n" + FOOTER, toHtml(message));
            helper.addInline(LOGO_ID, LOGO, "image/png");
            // standard marker for automated mail, stops out-of-office auto replies
            mail.setHeader("Auto-Submitted", "auto-generated");
            return mail;
        } catch (MessagingException e) {
            throw new MailPreparationException("Could not build the email for " + message.kind(), e);
        }
    }

    /**
     * Lays the notification body out as an HTML email: logo, title, the first line as intro,
     * "Label: value" lines as a details table, any other line as a paragraph. Inline styles only,
     * since most mail clients ignore style sheets.
     */
    private String toHtml(NotificationMessage message) {
        String[] lines = message.body().split("\n");
        StringBuilder intro = new StringBuilder();
        StringBuilder details = new StringBuilder();

        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            int separator = line.indexOf(": ");
            if (separator > 0) {
                details.append("""
                        <tr>
                          <td style="padding:8px 0;color:%s;font-size:14px;width:110px;vertical-align:top;">%s</td>
                          <td style="padding:8px 0;color:%s;font-size:14px;font-weight:600;">%s</td>
                        </tr>
                        """.formatted(
                        MUTED, escape(line.substring(0, separator)), TEXT, escape(line.substring(separator + 2))));
            } else {
                intro.append("""
                        <p style="margin:0 0 16px;color:%s;font-size:15px;line-height:22px;">%s</p>
                        """.formatted(TEXT, escape(line)));
            }
        }

        String detailsTable = details.isEmpty() ? "" : """
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                       style="border-top:1px solid #E5E7EB;border-bottom:1px solid #E5E7EB;margin:8px 0 24px;">
                  %s
                </table>
                """.formatted(details);

        return """
                <!DOCTYPE html>
                <html>
                <body style="margin:0;padding:0;background:#F4F5F7;font-family:Arial,Helvetica,sans-serif;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#F4F5F7;padding:24px 12px;">
                    <tr><td align="center">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                             style="max-width:520px;background:#FFFFFF;border-radius:8px;border-top:4px solid %s;">
                        <tr><td align="center" style="padding:28px 32px 8px;">
                          <img src="cid:%s" alt="Setora" width="90" style="display:block;border:0;">
                        </td></tr>
                        <tr><td style="padding:16px 32px 8px;">
                          <h1 style="margin:0 0 16px;color:%s;font-size:20px;">%s</h1>
                          %s
                          %s
                        </td></tr>
                      </table>
                      <p style="max-width:520px;margin:16px auto 0;color:%s;font-size:12px;line-height:18px;text-align:center;">
                        %s
                      </p>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(ACCENT, LOGO_ID, TEXT, escape(message.title()), intro, detailsTable, MUTED, FOOTER);
    }

    // names come from users (business, service, employee), never trust them in HTML
    private String escape(String text) {
        return HtmlUtils.htmlEscape(text);
    }
}
