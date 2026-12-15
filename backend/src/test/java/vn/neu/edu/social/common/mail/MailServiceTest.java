package vn.neu.edu.social.common.mail;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MailServiceTest {

    @Mock JavaMailSender mailSender;
    @InjectMocks MailService mailService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(mailService, "from", "no-reply@neu-social.local");
        ReflectionTestUtils.setField(mailService, "frontendUrl", "https://neusocial.me/");
    }

    @Test
    void sendPasswordChangedAlert_includesFormattedTimeAndForgotPasswordLink() {
        LocalDateTime changedAt = LocalDateTime.of(2026, 12, 15, 19, 45);

        mailService.sendPasswordChangedAlert("11223344@st.neu.edu.vn", changedAt);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage msg = captor.getValue();
        assertEquals("no-reply@neu-social.local", msg.getFrom());
        assertArrayEquals(new String[]{"11223344@st.neu.edu.vn"}, msg.getTo());
        assertEquals("Mật khẩu NEU Social của bạn đã được thay đổi", msg.getSubject());
        assertNotNull(msg.getText());
        assertTrue(msg.getText().contains("19:45 15/12/2026"));
        assertTrue(msg.getText().contains("https://neusocial.me/forgot-password?email=11223344@st.neu.edu.vn"));
    }

    @Test
    void sendPasswordChangedAlert_whenFrontendUrlBlank_omitsLinkGracefully() {
        ReflectionTestUtils.setField(mailService, "frontendUrl", "   ");

        mailService.sendPasswordChangedAlert("11223344@st.neu.edu.vn", LocalDateTime.of(2026, 12, 15, 8, 5));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        String text = captor.getValue().getText();
        assertNotNull(text);
        assertTrue(text.contains("08:05 15/12/2026"));
        assertTrue(text.contains("Quên mật khẩu"));
        assertFalse(text.contains("/forgot-password"));
    }

    @Test
    void sendCode_sendsExpectedMessageAndIsAsyncOnMailExecutor() throws NoSuchMethodException {
        Method method = MailService.class.getMethod("sendCode", String.class, String.class, String.class, int.class);
        Async async = method.getAnnotation(Async.class);
        assertNotNull(async);
        assertEquals("mailExecutor", async.value());

        mailService.sendCode("11223344@st.neu.edu.vn", "Kích hoạt tài khoản NEU Social", "654321", 15);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage msg = captor.getValue();
        assertEquals("no-reply@neu-social.local", msg.getFrom());
        assertArrayEquals(new String[]{"11223344@st.neu.edu.vn"}, msg.getTo());
        assertEquals("Kích hoạt tài khoản NEU Social", msg.getSubject());
        assertNotNull(msg.getText());
        assertTrue(msg.getText().contains("654321"));
        assertTrue(msg.getText().contains("15 phút"));
    }

    @Test
    void sendCode_whenSmtpFails_logsAndDoesNotThrow() {
        doThrow(new MailSendException("SMTP timeout")).when(mailSender).send(any(SimpleMailMessage.class));

        assertDoesNotThrow(() ->
                mailService.sendCode("11223344@st.neu.edu.vn", "Kích hoạt tài khoản NEU Social", "654321", 15));
    }
}
