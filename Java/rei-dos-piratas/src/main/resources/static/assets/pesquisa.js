/*
 * Barra de pesquisa do cabeçalho. A pesquisa funciona sem este arquivo (formulário GET e <details>); aqui ficam só:
 *  - o menu de filtros fechar com clique fora ou Esc;
 *  - as sugestões de título na barra (data-sugerir-titulo, lista em aria-controls): clique, ou setas e Enter, abrem o
 *    produto ou a vitrine da série;
 *  - as sugestões de autor, em qualquer campo com data-sugerir-autor e list="<id do datalist>".
 */
(() => {
    const ESPERA_MS = 250;

    /** Consulta a rota depois da pausa na digitação e entrega a lista (vazia com menos de duas letras). */
    function sugerir(campo, rota, mostrar) {
        let timer;
        campo.addEventListener('input', () => {
            clearTimeout(timer);
            const texto = campo.value.trim();
            if (texto.length < 2) {
                mostrar([]);
                return;
            }
            timer = setTimeout(async () => {
                try {
                    const resposta = await fetch(rota + '?busca=' + encodeURIComponent(texto));
                    if (!resposta.ok) return;
                    const sugestoes = await resposta.json();
                    // Resposta atrasada: o texto já é outro
                    if (campo.value.trim() === texto) mostrar(sugestoes);
                } catch (erro) {
                    // Sem sugestão, a digitação continua normal
                }
            }, ESPERA_MS);
        });
    }

    function ligarAutor(campo) {
        const lista = document.getElementById(campo.getAttribute('list'));
        sugerir(campo, '/produtos/autores', nomes => lista.replaceChildren(...nomes.map(nome => {
            const opcao = document.createElement('option');
            opcao.value = nome;
            return opcao;
        })));
    }

    function ligarTitulo(campo) {
        const lista = document.getElementById(campo.getAttribute('aria-controls'));
        let opcoes = [];
        let escolhida = -1;

        function escolher(indice) {
            escolhida = indice;
            opcoes.forEach((opcao, i) => opcao.setAttribute('aria-selected', i === indice));
            if (indice < 0) campo.removeAttribute('aria-activedescendant');
            else campo.setAttribute('aria-activedescendant', opcoes[indice].id);
        }

        function abrir(aberta) {
            lista.hidden = !aberta;
            campo.setAttribute('aria-expanded', aberta);
            escolher(-1);
        }

        const enderecoDe = ({ tipo, id }) => tipo === 'SERIE' ? '/web/produtos?serie=' + id : '/web/produtos/' + id;
        const irPara = endereco => window.location.assign(endereco);

        sugerir(campo, '/produtos/sugestoes', titulos => {
            opcoes = titulos.map((sugestao, i) => {
                const endereco = enderecoDe(sugestao);
                const opcao = document.createElement('li');
                opcao.id = lista.id + '-' + i;
                opcao.endereco = endereco;
                opcao.textContent = sugestao.nome
                    + (sugestao.tipo === 'SERIE' ? ' (' + lista.getAttribute('data-rotulo-serie') + ')' : '');
                opcao.className = 'px-4 py-2 cursor-pointer hover:bg-gray-100 aria-selected:bg-yellow-100';
                opcao.setAttribute('role', 'option');
                // Sem isto o campo perderia o foco e a lista fecharia antes do clique
                opcao.addEventListener('mousedown', evento => evento.preventDefault());
                opcao.addEventListener('click', () => irPara(endereco));
                return opcao;
            });
            lista.replaceChildren(...opcoes);
            // A resposta pode chegar depois de a pessoa sair do campo
            abrir(opcoes.length > 0 && document.activeElement === campo);
        });

        campo.addEventListener('blur', () => abrir(false));
        campo.addEventListener('keydown', evento => {
            if (lista.hidden) return;
            if (evento.key === 'ArrowDown') escolher((escolhida + 1) % opcoes.length);
            else if (evento.key === 'ArrowUp') escolher(escolhida <= 0 ? opcoes.length - 1 : escolhida - 1);
            else if (evento.key === 'Escape') abrir(false);
            else if (evento.key === 'Enter' && escolhida >= 0) irPara(opcoes[escolhida].endereco);
            else return;
            evento.preventDefault();
        });
    }

    function ligarMenu(menu) {
        document.addEventListener('click', evento => {
            if (menu.open && !menu.contains(evento.target)) menu.open = false;
        });
        document.addEventListener('keydown', evento => {
            if (evento.key !== 'Escape' || !menu.open) return;
            menu.open = false;
            menu.querySelector('summary').focus();
        });
    }

    const iniciar = () => {
        document.querySelectorAll('[data-sugerir-titulo]').forEach(campo => ligarTitulo(campo));
        document.querySelectorAll('[data-sugerir-autor]').forEach(campo => ligarAutor(campo));
        document.querySelectorAll('[data-menu-filtros]').forEach(menu => ligarMenu(menu));
    };
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', iniciar);
    else iniciar();
})();
