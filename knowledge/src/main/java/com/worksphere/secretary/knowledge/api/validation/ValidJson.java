package com.worksphere.secretary.knowledge.api.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = ValidJsonValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidJson {
    String message() default "must be valid JSON";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
