const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const arquivo = path.join(__dirname, '../../main/resources/static/assets/pesquisa.js');

// ---- DOM mínimo: só o que o pesquisa.js usa ----

class Elemento {
    constructor(filhos = []) { this.filhos = filhos; this.listeners = {}; this.value = ''; this.focado = 0; this.attrs = {}; }
    addEventListener(tipo, h) { (this.listeners[tipo] ||= []).push(h); }
    disparar(tipo, evento = {}) { return Promise.all((this.listeners[tipo] || []).map(h => h({ target: this, ...evento }))); }
    contains(outro) { return outro === this || this.filhos.some(f => f.contains(outro)); }
    setAttribute(nome, valor) { this.attrs[nome] = String(valor); }
    removeAttribute(nome) { delete this.attrs[nome]; }
    getAttribute(nome) { return this.attrs[nome] ?? null; }
    querySelector() { return this.filhos[0] || null; }
    replaceChildren(...novos) { this.filhos = novos; }
    focus() { this.focado++; }
}

function carregar({ autores = [], titulos = [], menus = [], fetch } = {}) {
    const visitados = [];
    const window = { location: { assign: url => visitados.push(url) } };
    const listas = {};
    const document = Object.assign(new Elemento(), {
        readyState: 'complete',
        querySelectorAll: s => (s === '[data-sugerir-autor]' ? autores : s === '[data-menu-filtros]' ? menus : s === '[data-sugerir-titulo]' ? titulos : []),
        getElementById: id => (listas[id] ||= new Elemento()),
        createElement: () => new Elemento(),
    });
    const timers = [];
    vm.runInNewContext(fs.readFileSync(arquivo, 'utf8'), {
        window, document, fetch, encodeURIComponent,
        setTimeout: f => timers.push(f), clearTimeout: id => { if (id) timers[id - 1] = null; },
    });
    const passarTempo = async () => {
        for (const f of timers.splice(0)) if (f) await f();
    };
    return { document, listas, passarTempo, visitados };
}

const campoAutor = () => Object.assign(new Elemento(), { attrs: { list: 'lista' } });
const resposta = nomes => ({ ok: true, json: async () => nomes });

test('sugere autores depois da pausa na digitação, com o texto escapado', async () => {
    const campo = campoAutor();
    const pedidos = [];
    const { listas, passarTempo } = carregar({ autores: [campo], fetch: async url => { pedidos.push(url); return resposta(['Eiichiro Oda']); } });

    campo.value = 'o'; campo.disparar('input');
    campo.value = 'od & x'; campo.disparar('input');
    await passarTempo();

    assert.deepEqual(pedidos, ['/produtos/autores?busca=od%20%26%20x']);
    assert.deepEqual(listas.lista.filhos.map(o => o.value), ['Eiichiro Oda']);
});

test('menos de duas letras limpa as sugestões sem consultar', async () => {
    const campo = campoAutor();
    const { listas, passarTempo } = carregar({ autores: [campo], fetch: async () => assert.fail('não deveria consultar') });

    campo.value = ' o '; campo.disparar('input');
    await passarTempo();

    assert.equal(listas.lista.filhos.length, 0);
});

test('resposta atrasada de um texto antigo é ignorada', async () => {
    const campo = campoAutor();
    let responder;
    const { listas, passarTempo } = carregar({ autores: [campo], fetch: () => new Promise(r => { responder = r; }) });

    campo.value = 'od'; campo.disparar('input');
    const espera = passarTempo();
    campo.value = 'toriyama';
    responder(resposta(['Eiichiro Oda']));
    await espera;

    assert.equal(listas.lista.filhos.length, 0);
});

test('falha na consulta não atrapalha a digitação', async () => {
    const campo = campoAutor();
    const { passarTempo } = carregar({ autores: [campo], fetch: async () => { throw new Error('sem rede'); } });

    campo.value = 'od'; campo.disparar('input');
    await assert.doesNotReject(passarTempo());
});

test('menu de filtros fecha com clique fora ou Esc, e o Esc devolve o foco ao botão', () => {
    const botao = new Elemento();
    const menu = Object.assign(new Elemento([botao]), { open: true });
    const { document } = carregar({ menus: [menu] });

    document.disparar('click', { target: botao });
    assert.equal(menu.open, true);
    document.disparar('click', { target: new Elemento() });
    assert.equal(menu.open, false);

    menu.open = true;
    document.disparar('keydown', { key: 'Escape' });
    assert.equal(menu.open, false);
    assert.equal(botao.focado, 1);
});

// ---- Títulos na barra principal ----

const TITULOS = [{ tipo: 'PRODUTO', id: 7, nome: 'Naruto Volume 1' }, { tipo: 'PRODUTO', id: 9, nome: '<b>Naruto</b> Volume 2' }];

async function comSugestoes(titulos = TITULOS) {
    const campo = Object.assign(new Elemento(), { attrs: { 'aria-controls': 'titulos' } });
    const pedidos = [];
    const pagina = carregar({ titulos: [campo], fetch: async url => { pedidos.push(url); return resposta(titulos); } });
    pagina.document.activeElement = campo;
    pagina.document.getElementById('titulos').hidden = true;
    pagina.document.getElementById('titulos').attrs['data-rotulo-serie'] = 'série';
    campo.value = 'nar'; campo.disparar('input');
    await pagina.passarTempo();
    const tecla = key => {
        const evento = { key, evitado: false, preventDefault() { this.evitado = true; } };
        campo.listeners.keydown.forEach(h => h(evento));
        return evento;
    };
    return { ...pagina, campo, pedidos, tecla, lista: pagina.listas.titulos };
}

test('mostra os títulos como texto, sem interpretar HTML', async () => {
    const { lista, campo, pedidos } = await comSugestoes();

    assert.deepEqual(pedidos, ['/produtos/sugestoes?busca=nar']);
    assert.equal(lista.hidden, false);
    assert.equal(campo.getAttribute('aria-expanded'), 'true');
    assert.deepEqual(lista.filhos.map(o => o.textContent), TITULOS.map(t => t.nome));
});

test('clicar num título abre o produto', async () => {
    const { lista, visitados } = await comSugestoes();

    lista.filhos[1].disparar('click');

    assert.deepEqual(visitados, ['/web/produtos/9']);
});

test('setas escolhem, dão a volta e Enter abre o escolhido', async () => {
    const { lista, campo, tecla, visitados } = await comSugestoes();

    tecla('ArrowDown'); tecla('ArrowDown'); tecla('ArrowDown');
    assert.equal(lista.filhos[0].getAttribute('aria-selected'), 'true');
    assert.equal(lista.filhos[1].getAttribute('aria-selected'), 'false');
    assert.equal(campo.getAttribute('aria-activedescendant'), lista.filhos[0].id);
    tecla('ArrowUp');

    assert.equal(tecla('Enter').evitado, true);
    assert.deepEqual(visitados, ['/web/produtos/9']);
});

test('Enter sem título escolhido faz a pesquisa normal', async () => {
    const { tecla, visitados } = await comSugestoes();

    assert.equal(tecla('Enter').evitado, false);
    assert.deepEqual(visitados, []);
});

test('Esc fecha a lista sem apagar o texto; com ela fechada, fica com o navegador', async () => {
    const { lista, campo, tecla } = await comSugestoes();

    assert.equal(tecla('Escape').evitado, true);
    assert.equal(lista.hidden, true);
    assert.equal(campo.getAttribute('aria-expanded'), 'false');
    assert.equal(tecla('Escape').evitado, false);
});

test('sair do campo fecha a lista, e resposta que chega depois não a reabre', async () => {
    const { lista, campo, document, passarTempo } = await comSugestoes();

    campo.disparar('blur');
    assert.equal(lista.hidden, true);

    campo.value = 'naru'; campo.disparar('input');
    document.activeElement = null;
    await passarTempo();
    assert.equal(lista.hidden, true);
});

test('sem título ou com menos de duas letras a lista fica fechada', async () => {
    assert.equal((await comSugestoes([])).lista.hidden, true);

    const { lista, campo } = await comSugestoes();
    campo.value = 'n'; campo.disparar('input');
    assert.equal(lista.hidden, true);
});

test('série aparece identificada e abre a vitrine com os volumes dela', async () => {
    const { lista, visitados } = await comSugestoes([{ tipo: 'SERIE', id: 5, nome: 'Naruto' }]);

    assert.equal(lista.filhos[0].textContent, 'Naruto (série)');
    lista.filhos[0].disparar('click');

    assert.deepEqual(visitados, ['/web/produtos?serie=5']);
});
