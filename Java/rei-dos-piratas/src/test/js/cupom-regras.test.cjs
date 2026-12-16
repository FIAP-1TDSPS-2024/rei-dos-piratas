const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const code = fs.readFileSync(path.join(__dirname, '../../main/resources/static/assets/cupom-regras.js'), 'utf8');

// ---- DOM mínimo: só o que o cupom-regras.js usa (seletor de um atributo, como [data-campo], ou de tag) ----

class Elemento {
    constructor(tag, attrs = {}, filhos = []) {
        this.tag = tag;
        this.attrs = { ...attrs };
        this.filhos = [];
        this.parent = null;
        this.hidden = false;
        this.disabled = false;
        this.textContent = '';
        this.placeholder = '';
        this.listeners = {};
        this._value = attrs.value || '';
        filhos.forEach(f => this.appendChild(f));
    }
    get value() {
        if (this.tag !== 'select') return this._value;
        const escolhida = this.todos().find(o => o.tag === 'option' && o.selected);
        return escolhida ? escolhida.getAttribute('value') : '';
    }
    set value(v) {
        if (this.tag !== 'select') { this._value = v; return; }
        this.todos().filter(o => o.tag === 'option').forEach(o => { o.selected = o.getAttribute('value') === v; });
    }
    getAttribute(nome) { return nome in this.attrs ? this.attrs[nome] : null; }
    setAttribute(nome, valor) { this.attrs[nome] = String(valor); }
    removeAttribute(nome) { delete this.attrs[nome]; }
    hasAttribute(nome) { return nome in this.attrs; }
    appendChild(filho) { filho.parent = this; this.filhos.push(filho); return filho; }
    insertBefore(novo, referencia) {
        novo.parent = this;
        const i = this.filhos.indexOf(referencia);
        this.filhos.splice(i < 0 ? this.filhos.length : i, 0, novo);
        return novo;
    }
    remove() { if (this.parent) this.parent.filhos.splice(this.parent.filhos.indexOf(this), 1); this.parent = null; }
    todos() { return this.filhos.flatMap(f => [f, ...f.todos()]); }
    casa(seletor) { return seletor.startsWith('[') ? this.hasAttribute(seletor.slice(1, -1)) : this.tag === seletor; }
    querySelectorAll(seletor) { return this.todos().filter(e => e.casa(seletor)); }
    querySelector(seletor) { return this.querySelectorAll(seletor)[0] || null; }
    closest(seletor) { let e = this; while (e && !e.casa(seletor)) e = e.parent; return e; }
    cloneNode() {
        const copia = new Elemento(this.tag, this.attrs, this.filhos.map(f => f.cloneNode(true)));
        copia._value = this._value;
        copia.selected = this.selected;
        return copia;
    }
    addEventListener(tipo, handler) { (this.listeners[tipo] ||= []).push(handler); }
    disparar(tipo, alvo) { (this.listeners[tipo] || []).forEach(h => h({ target: alvo })); }
}

const el = (tag, attrs, ...filhos) => new Elemento(tag, attrs, filhos);
const opcao = (value, attrs = {}) => el('option', { value, ...attrs });

function opcoesCampo() {
    return [opcao(''),
        el('optgroup', { label: 'Produto' },
            opcao('PRODUTO_CONDICAO', { 'data-tipo': 'ENUM', 'data-opcoes': 'NOVO;USADO' }),
            opcao('PRODUTO_EM_PROMOCAO', { 'data-tipo': 'BOOLEANO', 'data-opcoes': 'true;false' })),
        el('optgroup', { label: 'Pedido' },
            opcao('PEDIDO_SUBTOTAL', { 'data-tipo': 'NUMERO', 'data-opcoes': '' }),
            opcao('PEDIDO_DATA', { 'data-tipo': 'DATA', 'data-opcoes': '' }),
            opcao('PEDIDO_UF_ENTREGA', { 'data-tipo': 'TEXTO', 'data-opcoes': '' }))];
}

function opcoesOperador() {
    return [opcao(''),
        opcao('IGUAL', { 'data-tipos': 'TEXTO NUMERO DATA BOOLEANO ENUM', 'data-aridade': 'UM' }),
        opcao('MAIOR', { 'data-tipos': 'NUMERO DATA', 'data-aridade': 'UM' }),
        opcao('CONTEM', { 'data-tipos': 'TEXTO', 'data-aridade': 'UM' }),
        opcao('EM_LISTA', { 'data-tipos': 'TEXTO NUMERO DATA ENUM', 'data-aridade': 'LISTA' }),
        opcao('ENTRE', { 'data-tipos': 'NUMERO DATA', 'data-aridade': 'DOIS' })];
}

function linhaCondicao(campo = '', operador = '', valor = '') {
    const selectCampo = el('select', { 'data-campo': '' }, ...opcoesCampo());
    const selectOperador = el('select', { 'data-operador': '' }, ...opcoesOperador());
    selectCampo.value = campo;
    selectOperador.value = operador;
    return el('div', { 'data-condicao': '' }, selectCampo, selectOperador,
        el('input', { 'data-valor': '', value: valor }), el('button', { 'data-remover-condicao': '' }));
}

function grupo(...linhas) {
    return el('div', { 'data-grupo': '' }, el('p', { 'data-titulo-grupo': '' }), el('button', { 'data-remover-grupo': '' }),
        ...linhas, el('button', { 'data-adicionar-condicao': '' }));
}

function montar(...grupos) {
    const modeloGrupo = el('template', { 'data-modelo-grupo': '' });
    modeloGrupo.content = { firstElementChild: grupo() };
    const modeloCondicao = el('template', { 'data-modelo-condicao': '' });
    modeloCondicao.content = { firstElementChild: linhaCondicao() };
    const container = el('div', { 'data-grupos': '' }, ...grupos, el('button', { 'data-adicionar-grupo': '' }));
    // os modelos ficam fora da contagem de grupos (no HTML real ficam dentro de <template>)
    container.modelos = { '[data-modelo-grupo]': modeloGrupo, '[data-modelo-condicao]': modeloCondicao };
    const querySelector = container.querySelector.bind(container);
    container.querySelector = s => container.modelos[s] || querySelector(s);
    return container;
}

function carregar() {
    const window = {};
    const document = { readyState: 'loading', addEventListener() {}, querySelectorAll: () => [] };
    vm.runInNewContext(code, { window, document });
    return window.cupomRegras;
}

const nomes = container => container.querySelectorAll('[data-condicao]').map(linha =>
    ['[data-campo]', '[data-operador]', '[data-valor]'].map(s => linha.querySelector(s).getAttribute('name')));
const operadoresVisiveis = linha => linha.querySelector('[data-operador]').querySelectorAll('[data-aridade]')
    .filter(o => !o.hidden).map(o => o.getAttribute('value'));

test('dica do valor segue o tipo do campo e a aridade do operador', () => {
    const { dicaValor } = carregar();
    assert.equal(dicaValor('NUMERO', 'DOIS'), 'mínimo;máximo (ex.: 50;200)');
    assert.equal(dicaValor('DATA', 'DOIS'), 'AAAA-MM-DD;AAAA-MM-DD');
    assert.equal(dicaValor('TEXTO', 'LISTA'), 'valores separados por ; (ex.: SP;RJ)');
    assert.equal(dicaValor('DATA', 'UM'), 'AAAA-MM-DD');
    assert.equal(dicaValor('BOOLEANO', 'UM'), 'true ou false');
    assert.equal(dicaValor('NUMERO', 'UM'), 'número (ex.: 100 ou 99.90)');
    assert.equal(dicaValor('ENUM', 'UM'), 'escolha um valor da lista');
    assert.equal(dicaValor('', ''), '');
});

test('campo numérico só mostra operadores que aceitam número', () => {
    const { atualizarCondicao } = carregar();
    const linha = linhaCondicao('PEDIDO_SUBTOTAL');

    atualizarCondicao(linha, false);

    assert.deepEqual(operadoresVisiveis(linha), ['IGUAL', 'MAIOR', 'EM_LISTA', 'ENTRE']);
});

test('trocar o campo limpa o operador que não vale para o novo tipo', () => {
    const { atualizarCondicao } = carregar();
    const linha = linhaCondicao('PRODUTO_EM_PROMOCAO', 'ENTRE');

    atualizarCondicao(linha, true);

    assert.equal(linha.querySelector('[data-operador]').value, '');
    assert.deepEqual(operadoresVisiveis(linha), ['IGUAL']);
});

test('operador compatível continua escolhido', () => {
    const { atualizarCondicao } = carregar();
    const linha = linhaCondicao('PEDIDO_SUBTOTAL', 'ENTRE');

    atualizarCondicao(linha, true);

    assert.equal(linha.querySelector('[data-operador]').value, 'ENTRE');
    assert.equal(linha.querySelector('[data-valor]').placeholder, 'mínimo;máximo (ex.: 50;200)');
});

test('campo com opções liga a lista de sugestões; sem opções, desliga', () => {
    const { atualizarCondicao } = carregar();
    const linha = linhaCondicao('PRODUTO_CONDICAO', 'IGUAL');

    atualizarCondicao(linha, false);
    assert.equal(linha.querySelector('[data-valor]').getAttribute('list'), 'opcoes-PRODUTO_CONDICAO');

    linha.querySelector('[data-campo]').value = 'PEDIDO_UF_ENTREGA';
    atualizarCondicao(linha, true);
    assert.equal(linha.querySelector('[data-valor]').getAttribute('list'), null);
});

test('sem campo escolhido todos os operadores aparecem', () => {
    const { atualizarCondicao } = carregar();
    const linha = linhaCondicao();

    atualizarCondicao(linha, false);

    assert.equal(operadoresVisiveis(linha).length, 5);
});

test('renumerar dá nomes contínuos aos campos e títulos aos grupos', () => {
    const { renumerar } = carregar();
    const container = montar(grupo(linhaCondicao('PEDIDO_SUBTOTAL'), linhaCondicao('PEDIDO_DATA')), grupo(linhaCondicao()));

    renumerar(container);

    assert.deepEqual(nomes(container), [
        ['grupos[0].condicoes[0].campo', 'grupos[0].condicoes[0].operador', 'grupos[0].condicoes[0].valor'],
        ['grupos[0].condicoes[1].campo', 'grupos[0].condicoes[1].operador', 'grupos[0].condicoes[1].valor'],
        ['grupos[1].condicoes[0].campo', 'grupos[1].condicoes[0].operador', 'grupos[1].condicoes[0].valor']]);
    assert.deepEqual(container.querySelectorAll('[data-titulo-grupo]').map(t => t.textContent), ['Grupo 1', 'OU grupo 2']);
});

test('adicionar grupo cria o grupo com uma condição, já numerada', () => {
    const { ligar } = carregar();
    const container = montar(grupo(linhaCondicao('PEDIDO_SUBTOTAL')));
    ligar(container);

    container.disparar('click', container.querySelector('[data-adicionar-grupo]'));

    assert.equal(container.querySelectorAll('[data-grupo]').length, 2);
    assert.equal(nomes(container)[1][0], 'grupos[1].condicoes[0].campo');
});

test('adicionar condição entra no fim do grupo clicado', () => {
    const { ligar } = carregar();
    const container = montar(grupo(linhaCondicao('PEDIDO_SUBTOTAL')), grupo(linhaCondicao('PEDIDO_DATA')));
    ligar(container);

    container.disparar('click', container.querySelectorAll('[data-adicionar-condicao]')[0]);

    const primeiro = container.querySelectorAll('[data-grupo]')[0];
    assert.equal(primeiro.querySelectorAll('[data-condicao]').length, 2);
    assert.deepEqual(nomes(container).map(n => n[2]),
        ['grupos[0].condicoes[0].valor', 'grupos[0].condicoes[1].valor', 'grupos[1].condicoes[0].valor']);
});

test('remover a última condição remove o grupo e renumera os seguintes', () => {
    const { ligar } = carregar();
    const container = montar(grupo(linhaCondicao('PEDIDO_SUBTOTAL')), grupo(linhaCondicao('PEDIDO_DATA')));
    ligar(container);

    container.disparar('click', container.querySelectorAll('[data-remover-condicao]')[0]);

    assert.equal(container.querySelectorAll('[data-grupo]').length, 1);
    assert.equal(container.querySelector('[data-campo]').value, 'PEDIDO_DATA');
    assert.equal(nomes(container)[0][0], 'grupos[0].condicoes[0].campo');
});

test('remover grupo renumera os outros', () => {
    const { ligar } = carregar();
    const container = montar(grupo(linhaCondicao('PEDIDO_SUBTOTAL')), grupo(linhaCondicao('PEDIDO_DATA')));
    ligar(container);

    container.disparar('click', container.querySelectorAll('[data-remover-grupo]')[0]);

    assert.deepEqual(nomes(container), [['grupos[0].condicoes[0].campo', 'grupos[0].condicoes[0].operador',
        'grupos[0].condicoes[0].valor']]);
});

test('trocar o campo pela tela atualiza a linha', () => {
    const { ligar } = carregar();
    const linha = linhaCondicao('PEDIDO_SUBTOTAL', 'ENTRE');
    const container = montar(grupo(linha));
    ligar(container);

    linha.querySelector('[data-campo]').value = 'PEDIDO_UF_ENTREGA';
    container.disparar('change', linha.querySelector('[data-campo]'));

    assert.equal(linha.querySelector('[data-operador]').value, '');
});

test('ao ligar, as linhas gravadas recebem filtro e dicas sem perder o operador', () => {
    const { ligar } = carregar();
    const linha = linhaCondicao('PEDIDO_SUBTOTAL', 'MAIOR', '100');
    const container = montar(grupo(linha));

    ligar(container);

    assert.equal(linha.querySelector('[data-operador]').value, 'MAIOR');
    assert.equal(linha.querySelector('[data-valor]').placeholder, 'número (ex.: 100 ou 99.90)');
    assert.deepEqual(operadoresVisiveis(linha), ['IGUAL', 'MAIOR', 'EM_LISTA', 'ENTRE']);
});
