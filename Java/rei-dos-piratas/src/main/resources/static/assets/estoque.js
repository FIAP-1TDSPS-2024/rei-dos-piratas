/*
 * Estoque em massa (/web/produtos/estoque/editar): grava cada linha sem recarregar a página.
 * + e − mandam a diferença (somada, se forem vários cliques); o valor digitado vai com o que estava na tela, e o
 * servidor recusa (409) se o estoque já for outro. Sem resposta do servidor nada é reenviado, porque a diferença
 * poderia ser somada duas vezes: a linha relê o valor gravado.
 * Se este arquivo não carregar, os mesmos botões enviam o formulário da linha (com o CSRF do web-auth.js).
 */
(() => {
    const TELA = '/web/produtos/estoque/editar';
    const ESPERA_CLIQUES = 400;
    const MAXIMO = 999999;

    function ligarLinha(linha, status) {
        const campo = linha.querySelector('input[name="estoque"]');
        const esperado = linha.querySelector('input[name="estoqueEsperado"]');
        const marca = linha.querySelector('[data-marca]');
        const erro = linha.querySelector('[data-erro]');
        const produtoId = Number(linha.dataset.produto);

        let gravado = Number(esperado.value); // último valor confirmado pelo servidor
        let emEnvio = 0;                      // diferença já enviada, ainda sem resposta
        let cliques = 0;                      // diferença dos + e − ainda não enviada
        let digitado = null;                  // valor digitado ainda não enviado
        let editando = false;                 // a pessoa está escrevendo no campo
        let ocupado = false;
        let timer = null;

        const exibido = () => (digitado ?? gravado + emEnvio) + cliques;

        function mostrar() {
            esperado.value = String(gravado);
            if (!editando) campo.value = String(exibido());
        }

        function falhar(mensagem) {
            erro.textContent = mensagem;
            erro.hidden = false;
            status.textContent = `${linha.dataset.nome}: ${mensagem}`;
            return false;
        }

        async function reler() {
            try {
                const resposta = await window.webAuth.fetch(`${TELA}?produto=${produtoId}`, { cache: 'no-store' });
                const dados = await resposta.json();
                if (!resposta.ok || !Number.isInteger(dados.estoque)) return false;
                gravado = dados.estoque;
                return true;
            } catch (e) {
                return false;
            }
        }

        async function semConfirmacao() {
            return falhar(await reler()
                ? `Sem resposta do servidor. O estoque gravado agora é ${gravado}. Confira antes de repetir.`
                : 'Sem resposta do servidor. Recarregue a página para ver o estoque gravado.');
        }

        /** Devolve true só se o servidor confirmou a gravação. */
        async function gravar(mudanca) {
            let resposta, dados;
            try {
                resposta = await window.webAuth.fetch(TELA, {
                    method: 'POST', keepalive: true,
                    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
                    body: JSON.stringify({ produto_id: produtoId, ...mudanca }),
                });
                dados = await resposta.json();
            } catch (e) {
                return semConfirmacao();
            }
            if (resposta.ok) {
                gravado = dados.estoque;
                erro.hidden = true;
                erro.textContent = '';
                const hora = /T(\d{2}):(\d{2})/.exec(dados.atualizado_em || '');
                if (hora) {
                    marca.textContent = `Atualizado: ${dados.estoque_anterior} → ${dados.estoque}, às ${hora[1]}h${hora[2]}`;
                    marca.classList.add('font-bold', 'text-green-800');
                    status.textContent = `${linha.dataset.nome}: estoque atualizado de ${dados.estoque_anterior} para ${dados.estoque}.`;
                }
                return true;
            }
            if (resposta.status >= 500) return semConfirmacao();
            if (resposta.status === 409 && Number.isInteger(dados.estoque_atual)) gravado = dados.estoque_atual;
            else await reler();
            return falhar(dados.message || 'Não foi possível gravar. Confira o valor e tente de novo.');
        }

        /** Um envio por vez: o que chega durante um envio espera a resposta dele. */
        async function enviarPendentes() {
            if (ocupado) return;
            ocupado = true;
            linha.setAttribute('aria-busy', 'true');
            while (digitado !== null || (cliques !== 0 && timer === null)) {
                let mudanca;
                if (digitado !== null) {
                    mudanca = { estoque: digitado, estoque_esperado: gravado };
                    emEnvio = digitado - gravado;
                    digitado = null;
                } else {
                    mudanca = { ajuste: cliques };
                    emEnvio = cliques;
                    cliques = 0;
                }
                const gravou = await gravar(mudanca);
                emEnvio = 0;
                if (!gravou) descartarPendentes();
                mostrar();
            }
            linha.removeAttribute('aria-busy');
            ocupado = false;
        }

        function pararTimer() {
            clearTimeout(timer);
            timer = null;
        }

        function descartarPendentes() {
            pararTimer();
            cliques = 0;
            digitado = null;
        }

        function somar(diferenca) {
            const novo = exibido() + diferenca;
            if (novo < 0 || novo > MAXIMO) return;
            cliques += diferenca;
            mostrar();
            pararTimer();
            timer = setTimeout(() => { timer = null; enviarPendentes(); }, ESPERA_CLIQUES);
        }

        function confirmarCampo() {
            if (!editando) return;
            editando = false;
            const texto = String(campo.value).trim();
            if (!/^\d{1,6}$/.test(texto)) {
                falhar(`Digite um número de 0 a ${MAXIMO}.`);
            } else if (Number(texto) !== exibido()) {
                descartarPendentes(); // o valor digitado substitui os cliques que a pessoa já via somados
                digitado = Number(texto);
                enviarPendentes();
            }
            mostrar();
        }

        campo.addEventListener('input', () => { editando = true; });
        campo.addEventListener('change', confirmarCampo);
        // Enter no campo vira um clique no primeiro botão do formulário. Tem de parar aqui: o web-auth.js captura o
        // submit no documento, antes da linha, e enviaria o formulário de novo.
        linha.querySelector('button[data-gravar]').addEventListener('click', evento => {
            evento.preventDefault();
            confirmarCampo();
        });
        linha.querySelectorAll('button[name="ajuste"]').forEach(botao => botao.addEventListener('click', evento => {
            evento.preventDefault();
            confirmarCampo();
            somar(Number(botao.value));
        }));
        return () => ocupado || editando || cliques !== 0 || digitado !== null;
    }

    function iniciar() {
        const status = document.querySelector('[data-estoque-status]');
        const pendentes = Array.from(document.querySelectorAll('tr[data-produto]'), linha => ligarLinha(linha, status));
        window.addEventListener('beforeunload', evento => {
            if (pendentes.some(pendente => pendente())) evento.preventDefault();
        });
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', iniciar);
    else iniciar();
})();
