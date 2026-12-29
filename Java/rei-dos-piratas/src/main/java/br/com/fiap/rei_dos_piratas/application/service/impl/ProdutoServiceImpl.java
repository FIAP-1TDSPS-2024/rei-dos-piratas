package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.application.service.UrlUploadGerada;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoImagemEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.EnderecoPublicoImagens;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.ImagemProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Paginacao;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.entity.ResultadoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.entity.Serie;
import br.com.fiap.rei_dos_piratas.domain.entity.SugestaoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ArmazenamentoArquivoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayArquivo;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
public class ProdutoServiceImpl implements ProdutoService {

    private static final int MAXIMO_AUTORES = 10;
    private static final int MAXIMO_TITULOS = 8;

    private final ProdutoRepository repository;
    private final Validator validator;
    private final GatewayArquivo gatewayArquivo;
    private final br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository informacoesFiscais;
    private final GeneroRepository generos;
    private final SerieRepository series;
    private final EnderecoPublicoImagens enderecoImagens;

    public ProdutoServiceImpl(ProdutoRepository repository, Validator validator, GatewayArquivo gatewayArquivo,
                              br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository informacoesFiscais,
                              GeneroRepository generos, SerieRepository series, EnderecoPublicoImagens enderecoImagens) {
        this.enderecoImagens = enderecoImagens;
        this.series = series;
        this.generos = generos;
        this.informacoesFiscais = informacoesFiscais;
        this.repository = repository;
        this.validator = validator;
        this.gatewayArquivo = gatewayArquivo;
    }

    @Override
    public Produto findById(Long id) {
        log.debug("[PRODUTO] Buscando produto por ID={}", id);
        try {
            return this.repository.findById(id);
        } catch (NoSuchElementException e) {
            log.warn("[PRODUTO] Produto não encontrado: ID={}", id);
            throw new ResourceNotFoundException("Não foi possível encontrar um produto com o id " + id);
        }
    }

    @Override
    public ResultadoPesquisa<Produto> pesquisar(FiltroProduto filtro, int pageNumber, int pageSize) {
        log.debug("[PRODUTO] Pesquisando produtos - página: {}, tamanho: {}", pageNumber, pageSize);
        return pesquisar(filtro, true, new Paginacao(pageNumber, pageSize));
    }

    private ResultadoPesquisa<Produto> pesquisar(FiltroProduto filtro, boolean ativos, Paginacao paginacao) {
        exigirSemViolacoes(validator.validate(filtro));
        exigirGenerosCadastrados(filtro.generos());
        exigirSerieCadastrada(filtro.serie());
        Page<Produto> exatos = ativos ? this.repository.pesquisar(filtro, paginacao)
                : this.repository.pesquisarDesativados(filtro, paginacao);
        if (exatos.numberOfPages() > 0 || !filtro.temTexto()) {
            return ResultadoPesquisa.de(exatos);
        }
        // Nada com o texto pedido: pode ser erro de digitação
        Page<Produto> parecidos = this.repository.pesquisarParecidos(filtro, ativos, paginacao);
        return parecidos.numberOfPages() > 0 ? new ResultadoPesquisa<>(parecidos, true) : ResultadoPesquisa.de(exatos);
    }

    @Override
    public List<Genero> listarGeneros() {
        return this.generos.listAll();
    }

    @Transactional
    @Override
    public Produto create(Produto produto) {
        log.info("[PRODUTO] Criando novo produto - nome='{}', preço={}, estoque={}",
                produto.getNome(), produto.getPreco(), produto.getEstoque());
        validar(produto);
        produto.setInformacaoFiscal(perfilFiscalCadastrado(produto.getInformacaoFiscal().getId()));
        produto.definirGeneros(this.generos.listAll(), null);
        produto.definirSerie(this.series.listAll(), null);
        exigirImagemValida(produto.getEnderecoImagem());
        Produto produtoCriado = this.repository.create(produto);
        log.info("[PRODUTO] Produto criado com sucesso - ID={}, nome='{}'", produtoCriado.getId(), produtoCriado.getNome());
        return produtoCriado;
    }

    @Transactional
    @Override
    public Produto update(Produto produto) {
        log.info("[PRODUTO] Atualizando produto ID={}", produto.getId());
        validar(produto);
        produto.setInformacaoFiscal(perfilFiscalCadastrado(produto.getInformacaoFiscal().getId()));
        Produto atual = buscarAtual(produto.getId());
        produto.definirGeneros(this.generos.listAll(), atual);
        produto.definirSerie(this.series.listAll(), atual);
        if (atual != null) {
            // Quem cadastrou não muda na edição (nem a API nem o formulário informam)
            produto.setFuncionario(atual.getFuncionario());
        }
        if (atual != null && !atual.isAtivo()) {
            // Editar não reativa: o formulário e a API não trazem o campo "ativo"
            produto.desativar();
        }
        if (atual == null || !Objects.equals(atual.getEnderecoImagem(), produto.getEnderecoImagem())) {
            exigirImagemValida(produto.getEnderecoImagem());
        }
        Produto produtoAtualizado = this.repository.update(produto);
        if (produtoAtualizado == null) {
            log.error("[PRODUTO] Falha ao atualizar produto ID={} - registro não encontrado", produto.getId());
            throw new ResourceNotFoundException("Não foi possível encontrar um produto com o id " + produto.getId() + ". Crie um novo produto.");
        }
        log.info("[PRODUTO] Produto ID={} atualizado com sucesso - nome='{}'", produtoAtualizado.getId(), produtoAtualizado.getNome());
        return produtoAtualizado;
    }

    @Transactional
    @Override
    public void reativar(Long id) {
        Produto produto = findById(id);
        produto.reativar();
        this.repository.update(produto);
        log.info("[PRODUTO] Produto ID={} reativado", id);
    }

    @Override
    public ResultadoPesquisa<Produto> listarDesativados(FiltroProduto filtro, int pageNumber, int pageSize) {
        log.debug("[PRODUTO] Listando produtos desativados - página: {}, tamanho: {}", pageNumber, pageSize);
        return pesquisar(filtro, false, new Paginacao(pageNumber, pageSize));
    }

    @Override
    public List<String> sugerirAutores(String trecho) {
        return sugerir(trecho, limpo -> this.repository.sugerirAutores(limpo, MAXIMO_AUTORES));
    }

    @Override
    public List<SugestaoPesquisa> sugerirTitulos(String trecho) {
        return sugerir(trecho, limpo -> {
            List<SugestaoPesquisa> sugestoes = new ArrayList<>(this.repository.sugerirSeries(limpo, MAXIMO_TITULOS));
            int restantes = MAXIMO_TITULOS - sugestoes.size();
            if (restantes > 0) {
                sugestoes.addAll(this.repository.sugerirTitulos(limpo, restantes));
            }
            return sugestoes;
        });
    }

    /** Chamado a cada pausa da digitação: texto fora do tamanho não é erro, só não sugere. */
    private static <T> List<T> sugerir(String trecho, Function<String, List<T>> consulta) {
        String limpo = trecho == null ? "" : trecho.trim();
        return limpo.length() < 2 || limpo.length() > 100 ? List.of() : consulta.apply(limpo);
    }

    @Transactional
    @Override
    public void delete(Long id) {
        // Não apaga: carrinhos, pedidos e devoluções referenciam o produto
        Produto produto = findById(id);
        produto.desativar();
        this.repository.update(produto);
        log.info("[PRODUTO] Produto ID={} desativado", id);
    }

    @Override
    public UrlUploadGerada gerarUrlPreAssinadaUpload(String contentType) {
        TipoImagemEnum tipo = TipoImagemEnum.doContentType(contentType);
        String key = ImagemProduto.novaChave(tipo);
        log.info("[PRODUTO] Gerando URL de upload de imagem - tipo={}", tipo);
        String url = gatewayArquivo.gerarUrlPreAssinadaUpload(key, tipo.contentType(), ImagemProduto.VALIDADE_UPLOAD).toString();
        return new UrlUploadGerada(key, url);
    }

    @Override
    public String urlPublicaDaImagem(String key) {
        // Só imagens de produto: o endpoint é público e não informa o endereço de outros objetos
        ImagemProduto.exigirChave(key);
        String url = enderecoImagens.url(key);
        if (url == null) {
            log.error("[PRODUTO] Endereço das imagens não configurado (IMAGENS_URL_BASE ou S3_BUCKET_NAME_PRODUTOS)");
            throw new ArmazenamentoArquivoException("Endereço das imagens não configurado. Avise o suporte.");
        }
        return url;
    }

    @Override
    public String urlDaImagem(String enderecoImagem) {
        if (ImagemProduto.ehUrlLegada(enderecoImagem)) {
            return enderecoImagem;
        }
        if (!ImagemProduto.ehChave(enderecoImagem)) {
            return null;
        }
        return enderecoImagens.url(enderecoImagem);
    }

    private void exigirImagemValida(String enderecoImagem) {
        ImagemProduto.exigirChave(enderecoImagem);
        if (!gatewayArquivo.existe(enderecoImagem)) {
            log.warn("[PRODUTO] Imagem informada ainda não foi enviada ao armazenamento");
            throw new RegraDeNegocioException("A imagem do produto ainda não foi enviada. Selecione a imagem novamente.");
        }
        // Conferido aqui porque o navegador envia direto ao S3: a checagem da tela pode ser contornada
        ImagemProduto.exigirTamanhoMinimo(gatewayArquivo.dimensoesDaImagem(enderecoImagem)
                .orElseThrow(() -> new RegraDeNegocioException(
                        "O arquivo enviado não é uma imagem válida. Envie uma imagem PNG, JPEG ou WEBP.")));
    }

    /** O produto chega só com o id do perfil (API ou formulário): usa o perfil cadastrado. */
    private br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal perfilFiscalCadastrado(Long id) {
        try {
            return informacoesFiscais.findById(id);
        } catch (NoSuchElementException e) {
            log.warn("[PRODUTO] Perfil fiscal ID={} não encontrado", id);
            throw new RegraDeNegocioException("O perfil fiscal " + id + " não existe. Escolha um perfil fiscal cadastrado.");
        }
    }

    private void exigirGenerosCadastrados(List<String> codigos) {
        if (!codigos.isEmpty() && !this.generos.listAll().stream().map(Genero::codigo).toList().containsAll(codigos)) {
            throw new RegraDeNegocioException("O gênero informado não existe. Escolha um gênero cadastrado.");
        }
    }

    private void exigirSerieCadastrada(Long id) {
        if (id != null && this.series.listAll().stream().noneMatch(serie -> serie.id().equals(id))) {
            throw Serie.inexistente();
        }
    }

    private Produto buscarAtual(Long id) {
        if (id == null) {
            return null;
        }
        try {
            return this.repository.findById(id);
        } catch (NoSuchElementException e) {
            throw new ResourceNotFoundException("Não foi possível encontrar um produto com o id " + id + ". Crie um novo produto.");
        }
    }

    /**
     * Valida o objeto Produto contra as anotações da entidade de domínio.
     * Lança ValidacaoException com o mapa campo → mensagem caso haja violações.
     * Centraliza a validação para qualquer entrada (API REST ou formulário web).
     */
    private void validar(Produto produto) {
        exigirSemViolacoes(validator.validate(produto));
    }

    private <T> void exigirSemViolacoes(Set<ConstraintViolation<T>> violacoes) {
        if (!violacoes.isEmpty()) {
            log.warn("[PRODUTO] Validação falhou - {} violação(ões)", violacoes.size());
            Map<String, String> erros = violacoes.stream()
                    .collect(Collectors.toMap(
                            v -> v.getPropertyPath().toString(),
                            ConstraintViolation::getMessage,
                            (m1, m2) -> m1   // em caso de duplicata, mantém a primeira
                    ));
            throw new ValidacaoException(erros);
        }
    }
}
