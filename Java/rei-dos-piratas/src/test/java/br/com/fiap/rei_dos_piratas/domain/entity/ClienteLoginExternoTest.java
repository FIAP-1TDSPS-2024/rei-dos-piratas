package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

class ClienteLoginExternoTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void fecharValidator() {
        factory.close();
    }

    private final IdentidadeExterna google =
            new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-1", "luffy@gmail.com", true, "Monkey D. Luffy");

    private Cliente cliente(String senha) {
        return new Cliente("luffy", "Monkey D. Luffy", "luffy@gmail.com", senha,
                LocalDate.of(2000, 5, 5), SexoEnum.M, "52998224725", "11999999999");
    }

    @Test
    void deveVincularIdentidadeExterna() {
        Cliente cliente = cliente("senha-forte");

        cliente.vincular(google);

        assertThat(cliente.getVinculos()).containsExactly(new VinculoLoginExterno(ProvedorIdentidade.GOOGLE, "sub-1"));
        assertThat(cliente.possuiLoginExterno()).isTrue();
    }

    @Test
    void deveRecusarSegundoVinculoComOMesmoProvedor() {
        Cliente cliente = cliente("senha-forte");
        cliente.vincular(google);

        var outraConta = new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-2", "luffy@gmail.com", true, "Luffy");

        assertThatThrownBy(() -> cliente.vincular(outraConta)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void clienteSemSenhaESemLoginExternoTemViolacaoNaSenha() {
        var violacoes = validator.validate(cliente(null));

        assertThat(violacoes).extracting(v -> v.getPropertyPath().toString()).containsExactly("senha");
    }

    @Test
    void clienteSoComLoginExternoNaoPrecisaDeSenha() {
        Cliente cliente = cliente(null);
        cliente.vincular(google);

        assertThat(validator.validate(cliente)).isEmpty();
    }

    @Test
    void clienteComSenhaContinuaValido() {
        assertThat(validator.validate(cliente("senha-forte"))).isEmpty();
    }
}
