package br.com.fiap.rei_dos_piratas.domain.entity;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * O usuario precisa de alguma forma de entrar: senha ou login externo (Google).
 * A violacao e registrada no campo "senha", como o antigo @NotNull.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CredencialObrigatoriaValidator.class)
public @interface CredencialObrigatoria {
    String message() default "A senha não pode ser nula";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
