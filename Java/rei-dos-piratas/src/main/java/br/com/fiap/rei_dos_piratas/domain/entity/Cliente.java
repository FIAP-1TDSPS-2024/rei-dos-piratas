package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.validator.constraints.br.CPF;

import java.time.Instant;
import java.time.LocalDate;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EmailNaoConfirmadoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class Cliente extends Usuario{

    @Past
    @NotNull(message = "A data de nascimento não pode ser nula")
    private LocalDate dataNascimento;

    @NotNull(message = "O sexo do usuário não pode ser nulo")
    private SexoEnum sexo;

    @CPF(message = "Insira um CPF válido")
    private String cpf;

    @Pattern(regexp = "[0-9]{11}", message = "O celular do usuário deve ter 11 dígitos com DDD, sendo apenas números")
    private String celular;

    @NotNull(message = "O cliente deve possuir um carrinho")
    private Carrinho carrinho;

    /** ID do cliente na API de pagamentos. Opcional. */
    private String idCobranca;

    /** Contas em provedores externos (login com Google). No maximo uma por provedor. */
    @Setter(lombok.AccessLevel.NONE)
    private List<VinculoLoginExterno> vinculos = new ArrayList<>();

    public List<VinculoLoginExterno> getVinculos() {
        return List.copyOf(vinculos);
    }

    public void setVinculos(List<VinculoLoginExterno> vinculos) {
        this.vinculos = new ArrayList<>(vinculos == null ? List.of() : vinculos);
    }

    public void vincular(IdentidadeExterna identidade) {
        boolean provedorJaVinculado = vinculos.stream().anyMatch(v -> v.provedor() == identidade.provedor());
        if (provedorJaVinculado) {
            throw new RegraDeNegocioException("A conta ja esta vinculada a esse provedor.");
        }
        vinculos.add(identidade.vinculo());
    }

    /** Vazio enquanto o cliente cadastrado com senha nao abrir o link de confirmacao. */
    private Instant emailConfirmadoEm;

    /** Registra a confirmacao; uma segunda confirmacao mantem o primeiro instante. Nao reativa conta excluida. */
    public void confirmarEmail(Instant agora) {
        if (emailConfirmadoEm == null) {
            emailConfirmadoEm = agora;
        }
    }

    public boolean emailConfirmado() {
        return emailConfirmadoEm != null;
    }

    @Override
    public void exigirEmailConfirmado() {
        if (!emailConfirmado()) {
            throw new EmailNaoConfirmadoException();
        }
    }

    @Override
    public boolean possuiLoginExterno() {
        return !vinculos.isEmpty();
    }

    public Cliente(
            String userName,
            String nomeCompleto,
            String email,
            String senha,
            LocalDate dataNascimento,
            SexoEnum sexo,
            String cpf,
            String celular) {
        super(userName, nomeCompleto, email, senha, null);
        this.dataNascimento = dataNascimento;
        this.sexo = sexo;
        this.cpf = cpf;
        this.celular = celular;
        this.carrinho = new Carrinho(
                null,
                new ArrayList<>()
        );
    }

    public Cliente(
                   Long id,
                   String userName,
                   String nomeCompleto,
                   String email,
                   String senha,
                   boolean usuarioAtivo,
                   LocalDate dataCadastro,
                   Perfil perfil,
                   LocalDate dataNascimento,
                   SexoEnum sexo,
                   String cpf,
                   String celular,
                   Carrinho carrinho) {
        super(userName, id, nomeCompleto, email, senha, usuarioAtivo, dataCadastro, perfil);
        this.dataNascimento = dataNascimento;
        this.sexo = sexo;
        this.cpf = cpf;
        this.celular = celular;
        this.carrinho = carrinho;
    }
}
