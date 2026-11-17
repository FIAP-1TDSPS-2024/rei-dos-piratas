package br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal;

import lombok.Data;
import lombok.NoArgsConstructor;

/** Formulário mutável do painel (binding Thymeleaf); a validação é do domínio, no serviço. */
@Data
@NoArgsConstructor
public class InformacaoFiscalWebForm {

    private Long id;
    private String nome;
    private String descricao;
    private Long ncmId;
    private Long origemId;
    private Long cfopEstadualId;
    private Long cfopInterestadualId;
    private Long csosnId;
    private Long unidadeId;
    private Long cstPisId;
    private Long cstCofinsId;
    private Long cestId;

    public static InformacaoFiscalWebForm fromOutDto(InformacaoFiscalOutDto dto) {
        InformacaoFiscalWebForm form = new InformacaoFiscalWebForm();
        form.setId(dto.id());
        form.setNome(dto.nome());
        form.setDescricao(dto.descricao());
        form.setNcmId(id(dto.ncm()));
        form.setOrigemId(id(dto.origem()));
        form.setCfopEstadualId(id(dto.cfopEstadual()));
        form.setCfopInterestadualId(id(dto.cfopInterestadual()));
        form.setCsosnId(id(dto.csosn()));
        form.setUnidadeId(id(dto.unidade()));
        form.setCstPisId(id(dto.cstPis()));
        form.setCstCofinsId(id(dto.cstCofins()));
        form.setCestId(id(dto.cest()));
        return form;
    }

    public InformacaoFiscalInDto toInDto() {
        return new InformacaoFiscalInDto(nome, descricao, ncmId, origemId, cfopEstadualId, cfopInterestadualId, csosnId,
                unidadeId, cstPisId, cstCofinsId, cestId);
    }

    private static Long id(CodigoFiscalOutDto codigo) {
        return codigo == null ? null : codigo.id();
    }
}
