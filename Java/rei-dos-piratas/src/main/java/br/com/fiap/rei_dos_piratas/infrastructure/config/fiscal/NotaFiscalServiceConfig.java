package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService;
import br.com.fiap.rei_dos_piratas.application.service.impl.NotaFiscalServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayNfe;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.file_upload.GatewayUploadArquivo;
import io.awspring.cloud.s3.S3Template;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class NotaFiscalServiceConfig {

    /**
     * O armazenamento das notas é um adaptador próprio (outro bucket), montado só para este serviço: não vira
     * bean de {@code GatewayArquivo}, que continua único (imagens de produto).
     */
    @Bean
    public NotaFiscalService notaFiscalService(PedidoRepository pedidoRepository,
                                               br.com.fiap.rei_dos_piratas.domain.repository.DevolucaoRepository devolucaoRepository,
                                               GatewayNfe gatewayNfe,
                                               S3Template s3Template,
                                               @Value("${aws.s3.bucket-name-notas:}") String bucketNotas,
                                               ExecutorTransacional executorTransacional,
                                               EmailService emailService) {
        GatewayUploadArquivo armazenamentoNotas = new GatewayUploadArquivo(
                s3Template, bucketNotas, "notas fiscais", "S3_BUCKET_NAME_NOTAS_FISCAIS");
        return new NotaFiscalServiceImpl(pedidoRepository, devolucaoRepository, gatewayNfe, armazenamentoNotas,
                executorTransacional, emailService);
    }

    @Bean
    public br.com.fiap.rei_dos_piratas.application.service.RastreioNfeService rastreioNfeService(
            NotaFiscalService notaFiscalService,
            br.com.fiap.rei_dos_piratas.application.service.EventoExternoService eventoExternoService) {
        return new br.com.fiap.rei_dos_piratas.application.service.impl.RastreioNfeServiceImpl(
                notaFiscalService, eventoExternoService);
    }
}
