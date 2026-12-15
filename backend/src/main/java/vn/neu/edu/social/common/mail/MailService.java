package vn.neu.edu.social.common.mail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
@Slf4j
public class MailService {

    private static final DateTimeFormatter CHANGED_AT_FORMAT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final JavaMailSender mailSender;

    @Value("${app.mail-from}")
    private String from;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Async("mailExecutor")
    public void sendCode(String to, String subject, String code, int minutes) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText("Mã xác thực của bạn là: " + code
                + "\nMã có hiệu lực trong " + minutes + " phút."
                + "\nNếu bạn không yêu cầu mã này, hãy bỏ qua email.");
        sendSafely(message, "verification", to);
    }

    @Async("mailExecutor")
    public void sendPasswordChangedAlert(String to, LocalDateTime changedAt) {
        String baseUrl = frontendUrl == null ? "" : frontendUrl.trim().replaceAll("/+$", "");
        StringBuilder body = new StringBuilder()
                .append("Mật khẩu tài khoản NEU Social của bạn vừa được thay đổi vào lúc ")
                .append(changedAt.format(CHANGED_AT_FORMAT))
                .append(".\n\nNếu đây là bạn thực hiện, bạn có thể bỏ qua email này.\n")
                .append("Nếu không phải bạn thực hiện, hãy đặt lại mật khẩu ngay để bảo vệ tài khoản");
        if (!baseUrl.isEmpty()) {
            String forgotUrl = UriComponentsBuilder.fromUriString(baseUrl)
                    .path("/forgot-password")
                    .queryParam("email", to)
                    .build()
                    .encode()
                    .toUriString();
            body.append(":\n").append(forgotUrl);
        } else {
            body.append(" bằng chức năng Quên mật khẩu.");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject("Mật khẩu NEU Social của bạn đã được thay đổi");
        message.setText(body.toString());
        sendSafely(message, "password changed alert", to);
    }

    private void sendSafely(SimpleMailMessage message, String kind, String to) {
        try {
            mailSender.send(message);
        } catch (Exception e) {
            log.error("Failed to send {} email to {}", kind, to, e);
        }
    }
}
