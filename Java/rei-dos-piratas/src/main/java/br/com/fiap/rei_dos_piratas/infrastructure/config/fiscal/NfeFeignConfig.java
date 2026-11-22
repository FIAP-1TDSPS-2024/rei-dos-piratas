package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

/**
 * Configuração do client da SysVelox (NfeAppClient).
 * Propositalmente sem @Configuration: assim a chave da API e o decodificador de erros ficam restritos
 * a este client e não vazam para os demais (nem o token do Melhor Envio chega aqui).
 */
public class NfeFeignConfig {

    @Bean
    public RequestInterceptor bearerAuthRequestInterceptor(@Value("${app.nfe.api-key}") String apiKey) {
        // A API KEY do ambiente (sk_test_/sk_live_) vai como Bearer Token no header Authorization.
        return template -> template.header("Authorization", "Bearer " + apiKey);
    }

    @Bean
    public ErrorDecoder sysveloxErrorDecoder() {
        return new SysveloxErrorDecoder();
    }
}
