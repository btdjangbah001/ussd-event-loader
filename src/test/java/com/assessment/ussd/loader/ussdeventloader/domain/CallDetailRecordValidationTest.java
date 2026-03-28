package com.assessment.ussd.loader.ussdeventloader.domain;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CallDetailRecordValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validate_whenRecordIsValid_hasNoViolations() {
        CallDetailRecord record = baseRecord();

        Set<ConstraintViolation<CallDetailRecord>> violations = validator.validate(record);

        assertThat(violations).isEmpty();
    }

    @Test
    void validate_whenRequiredFieldsMissing_hasViolations() {
        CallDetailRecord record = baseRecord();
        record.setRecordDate(null);
        record.setStatus(" ");
        record.setType(null);
        record.setExternalId(" ");

        Set<ConstraintViolation<CallDetailRecord>> violations = validator.validate(record);

        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("recordDate", "status", "type", "externalId");
    }

    @Test
    void validate_whenLengthLimitsExceeded_hasViolations() {
        CallDetailRecord record = baseRecord();
        record.setStatus("X".repeat(31));
        record.setType("Y".repeat(31));
        record.setExternalId("Z".repeat(151));

        Set<ConstraintViolation<CallDetailRecord>> violations = validator.validate(record);

        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("status", "type", "externalId");
    }

    private CallDetailRecord baseRecord() {
        return CallDetailRecord.builder()
                .recordDate(LocalDateTime.now())
                .status("OK")
                .type("REQUEST")
                .externalId("EXT-VALID")
                .build();
    }
}
