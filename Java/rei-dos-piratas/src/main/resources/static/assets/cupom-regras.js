// Condições do cupom no painel (cupom-form.html): grupos (OU) de condições (E).
// Só ajuda a montar o formulário: filtra operadores pelo tipo do campo, sugere valores e mantém os nomes
// grupos[i].condicoes[j].* contínuos. Quem valida as condições é o servidor (domínio).
(function () {
    const DICAS_DOIS = { NUMERO: 'mínimo;máximo (ex.: 50;200)', DATA: 'AAAA-MM-DD;AAAA-MM-DD' };
    const DICAS_UM = {
        NUMERO: 'número (ex.: 100 ou 99.90)',
        DATA: 'AAAA-MM-DD',
        BOOLEANO: 'true ou false',
        ENUM: 'escolha um valor da lista',
        GENERO: 'escolha um gênero da lista',
        TEXTO: 'texto'
    };

    function dicaValor(tipo, aridade) {
        if (!tipo) return '';
        if (aridade === 'DOIS') return DICAS_DOIS[tipo] || '';
        if (aridade === 'LISTA') return 'valores separados por ; (ex.: SP;RJ)';
        return DICAS_UM[tipo] || '';
    }

    const todos = (raiz, seletor) => Array.from(raiz.querySelectorAll(seletor));

    function escolhida(select) {
        return todos(select, 'option').find(o => o.getAttribute('value') === select.value && select.value !== '') || null;
    }

    /** Ajusta a linha ao campo escolhido. limparOperador: só quando o usuário troca o campo. */
    function atualizarCondicao(linha, limparOperador) {
        const campo = linha.querySelector('[data-campo]');
        const operador = linha.querySelector('[data-operador]');
        const valor = linha.querySelector('[data-valor]');
        const opcaoCampo = escolhida(campo);
        const tipo = opcaoCampo ? opcaoCampo.getAttribute('data-tipo') : '';

        todos(operador, 'option').filter(o => o.getAttribute('value')).forEach(o => {
            const aceita = !tipo || (o.getAttribute('data-tipos') || '').split(' ').includes(tipo);
            o.hidden = !aceita;
            o.disabled = !aceita;
        });
        const opcaoOperador = escolhida(operador);
        if (limparOperador && opcaoOperador && opcaoOperador.disabled) {
            operador.value = '';
        }

        const aridade = escolhida(operador) ? escolhida(operador).getAttribute('data-aridade') : '';
        valor.placeholder = dicaValor(tipo, aridade || 'UM');
        if (opcaoCampo && opcaoCampo.getAttribute('data-opcoes')) {
            valor.setAttribute('list', 'opcoes-' + campo.value);
        } else {
            valor.removeAttribute('list');
        }
    }

    function renumerar(container) {
        todos(container, '[data-grupo]').forEach((grupo, g) => {
            const titulo = grupo.querySelector('[data-titulo-grupo]');
            if (titulo) titulo.textContent = g === 0 ? 'Grupo 1' : 'OU grupo ' + (g + 1);
            todos(grupo, '[data-condicao]').forEach((linha, c) => {
                const prefixo = 'grupos[' + g + '].condicoes[' + c + '].';
                linha.querySelector('[data-campo]').setAttribute('name', prefixo + 'campo');
                linha.querySelector('[data-operador]').setAttribute('name', prefixo + 'operador');
                linha.querySelector('[data-valor]').setAttribute('name', prefixo + 'valor');
            });
        });
    }

    function clonar(container, seletorModelo) {
        return container.querySelector(seletorModelo).content.firstElementChild.cloneNode(true);
    }

    function adicionarCondicao(container, grupo) {
        const linha = clonar(container, '[data-modelo-condicao]');
        grupo.insertBefore(linha, grupo.querySelector('[data-adicionar-condicao]'));
        atualizarCondicao(linha, false);
    }

    function ligar(container) {
        todos(container, '[data-condicao]').forEach(linha => atualizarCondicao(linha, false));
        renumerar(container);

        container.addEventListener('click', event => {
            const alvo = event.target;
            if (!alvo || !alvo.closest) return;
            const adicionarGrupo = alvo.closest('[data-adicionar-grupo]');
            const adicionarNoGrupo = alvo.closest('[data-adicionar-condicao]');
            const removerCondicao = alvo.closest('[data-remover-condicao]');
            const removerGrupo = alvo.closest('[data-remover-grupo]');
            if (adicionarGrupo) {
                const grupo = clonar(container, '[data-modelo-grupo]');
                container.insertBefore(grupo, adicionarGrupo);
                adicionarCondicao(container, grupo);
            } else if (adicionarNoGrupo) {
                adicionarCondicao(container, adicionarNoGrupo.closest('[data-grupo]'));
            } else if (removerCondicao) {
                const grupo = removerCondicao.closest('[data-grupo]');
                removerCondicao.closest('[data-condicao]').remove();
                if (grupo.querySelectorAll('[data-condicao]').length === 0) grupo.remove();
            } else if (removerGrupo) {
                removerGrupo.closest('[data-grupo]').remove();
            } else {
                return;
            }
            renumerar(container);
        });

        container.addEventListener('change', event => {
            const alvo = event.target;
            if (!alvo || !alvo.closest) return;
            const linha = alvo.closest('[data-condicao]');
            if (!linha) return;
            atualizarCondicao(linha, alvo === linha.querySelector('[data-campo]'));
        });
    }

    window.cupomRegras = { dicaValor, atualizarCondicao, renumerar, ligar };

    const iniciar = () => document.querySelectorAll('[data-grupos]').forEach(container => ligar(container));
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', iniciar);
    else iniciar();
})();
