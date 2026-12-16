package br.com.fiap.rei_dos_piratas.infrastructure.config.pedido;

import br.com.fiap.rei_dos_piratas.application.service.CupomPedidoService;
import br.com.fiap.rei_dos_piratas.application.service.impl.CupomPedidoServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.repository.CupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.UsoCupomRepository;
import java.time.Clock;
import br.com.fiap.rei_dos_piratas.application.service.CartaoService;
import br.com.fiap.rei_dos_piratas.application.service.ClienteService;
import br.com.fiap.rei_dos_piratas.application.service.EmissaoNotaFiscalService;
import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService;
import br.com.fiap.rei_dos_piratas.application.service.EnderecoService;
import br.com.fiap.rei_dos_piratas.application.service.EstornoPagamentoService;
import br.com.fiap.rei_dos_piratas.application.service.FreteService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.application.service.impl.PedidoServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.entity.RegraBoleto;
import br.com.fiap.rei_dos_piratas.domain.entity.RegraParcelamento;
import br.com.fiap.rei_dos_piratas.domain.repository.DadosEmpresaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayFrete;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayPagamento;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PedidoServiceConfig {

    @Bean
    public CupomPedidoService cupomPedidoService(CupomRepository cupomRepository, UsoCupomRepository usoCupomRepository,
                                                 PedidoRepository pedidoRepository) {
        return new CupomPedidoServiceImpl(cupomRepository, usoCupomRepository, pedidoRepository, Clock.systemUTC());
    }

    @Bean
    public PedidoService pedidoService(PedidoRepository repository,
                                       ProdutoRepository produtoRepository,
                                       EnderecoService enderecoService,
                                       DadosEmpresaRepository dadosEmpresaRepository,
                                       FreteService freteService,
                                       GatewayFrete gatewayFrete,
                                       ClienteService clienteService,
                                       GatewayPagamento gatewayPagamento,
                                       UsuarioAtualService usuarioAtual,
                                       CartaoService cartaoService,
                                       RegraParcelamento regraParcelamento,
                                       RegraBoleto regraBoleto,
                                       ExecutorTransacional executorTransacional,
                                       EstornoPagamentoService estornoPagamentoService,
                                       EmissaoNotaFiscalService emissaoNotaFiscalService,
                                       NotaFiscalService notaFiscalService,
                                       EmailService emailService,
                                       CupomPedidoService cupomPedidoService,
                                       @Value("${app.email.url-loja}") String urlLoja) {
        return new PedidoServiceImpl(repository, produtoRepository, enderecoService, dadosEmpresaRepository, freteService, gatewayFrete, clienteService, gatewayPagamento, usuarioAtual,
                cartaoService, regraParcelamento, regraBoleto, executorTransacional, estornoPagamentoService,
                emissaoNotaFiscalService, notaFiscalService, emailService, cupomPedidoService, urlLoja);
    }

}
