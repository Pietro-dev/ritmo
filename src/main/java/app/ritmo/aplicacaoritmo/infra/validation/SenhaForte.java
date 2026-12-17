package app.ritmo.aplicacaoritmo.infra.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = SenhaForteValidator.class)
public @interface SenhaForte {
    String message() default "A senha deve ter no mínimo 8 caracteres e incluir maiúscula, minúscula, número e símbolo.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
