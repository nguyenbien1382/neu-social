package vn.neu.edu.social.auth.service;

import org.junit.jupiter.api.Test;
import vn.neu.edu.social.common.AppException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RegistrationPolicyTest {

    private final RegistrationPolicy neu = new RegistrationPolicy("st.neu.edu.vn,neu.edu.vn", "st.neu.edu.vn", "\\d{8}");
    private final RegistrationPolicy open = new RegistrationPolicy("", "", "\\d{8}");

    @Test
    void studentEmail_needsTheMatchingStudentCode() {
        assertDoesNotThrow(() -> neu.check("11221234@st.neu.edu.vn", "11221234"));
        assertThrows(AppException.class, () -> neu.check("11221234@st.neu.edu.vn", null));
        assertThrows(AppException.class, () -> neu.check("11221234@st.neu.edu.vn", "11229999"));
    }

    @Test
    void staffEmail_needsNoStudentCode() {
        assertDoesNotThrow(() -> neu.check("giangvien@neu.edu.vn", null));
    }

    @Test
    void otherDomains_areRejected_unlessTheListIsEmpty() {
        assertThrows(AppException.class, () -> neu.check("someone@gmail.com", null));
        assertDoesNotThrow(() -> open.check("someone@gmail.com", null));
    }

    @Test
    void studentCode_mustMatchTheFormat() {
        assertThrows(AppException.class, () -> open.check("someone@gmail.com", "SV-12"));
    }
}
