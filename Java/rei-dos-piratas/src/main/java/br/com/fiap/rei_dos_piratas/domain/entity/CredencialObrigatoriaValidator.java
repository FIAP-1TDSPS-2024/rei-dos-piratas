package br.com.fiap.rei_dos_piratas.domain.entity;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CredencialObrigatoriaValidator implements ConstraintValidator<CredencialObrigatoria, Usuario> {
    @Override
    public boolean isValid(Usuario usuario, ConstraintValidatorContext context) {
        if (usuario == null || usuario.getSenha() != null || usuario.possuiLoginExterno()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("senha").addConstraintViolation();
        return false;
    }
}
