package vn.neu.edu.social.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.common.AppException;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Who may sign up. Only NEU addresses are accepted (app.registration.allowed-email-domains; leave it
 * empty to accept any address). A student address (app.registration.student-email-domain, e.g.
 * 11221234@st.neu.edu.vn) must come with the student code, and the code must be the part before the @.
 */
@Component
public class RegistrationPolicy {

    private final List<String> allowedDomains;
    private final String studentDomain;
    private final Pattern studentCodePattern;

    public RegistrationPolicy(@Value("${app.registration.allowed-email-domains:}") String allowedDomains,
                              @Value("${app.registration.student-email-domain:}") String studentDomain,
                              @Value("${app.registration.student-code-pattern:\\d{8}}") String studentCodePattern) {
        this.allowedDomains = Arrays.stream(allowedDomains.split(","))
                .map(String::trim).map(String::toLowerCase).filter(d -> !d.isEmpty()).toList();
        this.studentDomain = studentDomain.trim().toLowerCase();
        this.studentCodePattern = Pattern.compile(studentCodePattern);
    }

    /** email is already trimmed and lower-cased; studentCode may be null. */
    public void check(String email, String studentCode) {
        int at = email.lastIndexOf('@');
        if (at <= 0 || at == email.length() - 1) {
            throw bad("Email không hợp lệ");
        }
        String local = email.substring(0, at);
        String domain = email.substring(at + 1);

        if (!allowedDomains.isEmpty() && !allowedDomains.contains(domain)) {
            throw bad("Chỉ chấp nhận email của Trường Đại học Kinh tế Quốc dân (" + String.join(", ", allowedDomains.stream().map(d -> "@" + d).toList()) + ")");
        }
        if (studentCode != null && !studentCodePattern.matcher(studentCode).matches()) {
            throw bad("Mã sinh viên không đúng định dạng");
        }
        if (!studentDomain.isEmpty() && domain.equals(studentDomain)) {
            if (studentCode == null) {
                throw bad("Vui lòng nhập mã sinh viên");
            }
            if (!studentCode.equalsIgnoreCase(local)) {
                throw bad("Mã sinh viên phải trùng với email sinh viên (" + local + "@" + studentDomain + ")");
            }
        }
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
