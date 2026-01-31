package com.worksphere.secretary.infrastructure.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class XssProtectionUtilTest {

    @Test
    @SuppressWarnings("ConstantConditions")
    void testSanitize_NullInput_ReturnsNull() {
        String result = XssProtectionUtil.sanitize(null);
        assertThat(result).isNull();
    }

    @Test
    void testSanitize_ScriptTag_EncodesCorrectly() {
        String maliciousInput = "<script>alert('xss')</script>";
        String result = XssProtectionUtil.sanitize(maliciousInput);

        assertThat(result).isEqualTo("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;");
        assertThat(result).doesNotContain("<script>");
        assertThat(result).doesNotContain("</script>");
    }

    @Test
    void testSanitize_ImgTag_EncodesCorrectly() {
        String maliciousInput = "<img src=x onerror=alert('xss')>";
        String result = XssProtectionUtil.sanitize(maliciousInput);

        assertThat(result).isEqualTo("&lt;img src=x onerror=alert(&#39;xss&#39;)&gt;");
        assertThat(result).doesNotContain("<img");
        assertThat(result).contains("&lt;img");
    }

    @Test
    void testSanitize_SpecialCharacters_EncodesCorrectly() {
        String input = "User & <Company> said: \"Hello's World!\"";
        String result = XssProtectionUtil.sanitize(input);

        // OWASP encoder escapes dangerous characters for HTML contexts
        assertThat(result).contains("&amp;");
        assertThat(result).contains("&lt;");
        assertThat(result).contains("&gt;");
        assertThat(result).contains("&#39;");
        // Verify original dangerous characters are gone
        assertThat(result).doesNotContain("<Company>");
    }

    @Test
    void testSanitize_SafeInput_RemainsUnchanged() {
        String safeInput = "This is a safe string without HTML";
        String result = XssProtectionUtil.sanitize(safeInput);

        assertThat(result).isEqualTo(safeInput);
    }

    @Test
    @SuppressWarnings("ConstantConditions")
    void testSanitizeObject_NullInput_ReturnsNull() {
        String result = XssProtectionUtil.sanitizeObject(null);
        assertThat(result).isNull();
    }

    @Test
    void testSanitizeObject_MaliciousString_EncodesCorrectly() {
        Object maliciousObject = "<script>alert('xss')</script>";
        String result = XssProtectionUtil.sanitizeObject(maliciousObject);

        assertThat(result).isEqualTo("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;");
    }

    @Test
    void testSanitizeObject_Integer_ConvertsAndSanitizes() {
        Object numberObject = 12345;
        String result = XssProtectionUtil.sanitizeObject(numberObject);

        assertThat(result).isEqualTo("12345");
    }

    @Test
    void testSanitizeObject_ComplexObject_HandlesSafely() {
        Object complexObject = new Object() {
            @Override
            public String toString() {
                return "<test>value</test>";
            }
        };

        String result = XssProtectionUtil.sanitizeObject(complexObject);

        assertThat(result).isEqualTo("&lt;test&gt;value&lt;/test&gt;");
        assertThat(result).doesNotContain("<test>");
    }

    @Test
    void testSanitizeObject_ToStringThrowsException_ReturnsSafeMessage() {
        Object throwingObject = new Object() {
            @Override
            public String toString() {
                throw new RuntimeException("Intentional error");
            }
        };

        String result = XssProtectionUtil.sanitizeObject(throwingObject);

        assertThat(result).isEqualTo("[Unable to display value]");
    }

    @Test
    void testSanitize_PathTraversal_EncodesCorrectly() {
        String maliciousPath = "/../../etc/passwd";
        String result = XssProtectionUtil.sanitize(maliciousPath);

        // Should remain readable but safe for HTML contexts
        assertThat(result).isEqualTo("/../../etc/passwd");
    }

    @Test
    void testSanitize_SqlInjection_EncodesCorrectly() {
        String sqlInjection = "1' OR '1'='1";
        String result = XssProtectionUtil.sanitize(sqlInjection);

        assertThat(result).isEqualTo("1&#39; OR &#39;1&#39;=&#39;1");
        assertThat(result).doesNotContain("'");
    }

    @Test
    void testSanitize_UrlWithXss_EncodesCorrectly() {
        String maliciousUrl = "/api/users?name=<script>alert('xss')</script>";
        String result = XssProtectionUtil.sanitize(maliciousUrl);

        assertThat(result).contains("&lt;script&gt;");
        assertThat(result).doesNotContain("<script>");
    }
}
