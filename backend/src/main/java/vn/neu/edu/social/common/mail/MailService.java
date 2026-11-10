package vn.neu.edu.social.common.mail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail-from}")
    private String from;

    public void sendCode(String to, String subject, String code, int minutes) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText("Mã xác thực của bạn là: " + code
                + "\nMã có hiệu lực trong " + minutes + " phút."
                + "\nNếu bạn không yêu cầu mã này, hãy bỏ qua email.");
        mailSender.send(message);
    }
}
