package org.example.queuecarebackend.validation;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.example.queuecarebackend.organization.dto.OrganizationRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RequestValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void organizationRequestRejectsMissingNameAndMalformedEmail() {
        var violations = validator.validate(new OrganizationRequest("", "khong-phai-email", "123"));

        assertThat(violations)
                .extracting(violation -> violation.getMessage())
                .contains("Tên tổ chức không được để trống", "Email không đúng định dạng", "Số điện thoại không hợp lệ");
    }
}
