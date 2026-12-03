package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.AuthResponse;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.CadastroLoginExternoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.IdentidadeExternaInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.LoginExternoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.LoginExternoPendenteOutDto;

public interface LoginExternoController {
    LoginExternoOutDto entrar(IdentidadeExternaInDto identidade);
    LoginExternoPendenteOutDto consultarCadastro(String token);
    LoginExternoPendenteOutDto consultarVinculo(String token);
    AuthResponse concluirCadastro(String token, CadastroLoginExternoInDto dados);
    AuthResponse confirmarVinculo(String token, String senha);
}
