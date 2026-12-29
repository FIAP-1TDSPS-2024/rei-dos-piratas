const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const arquivo = path.join(__dirname, '../../main/resources/static/assets/estoque.js');

// ---- DOM mínimo: só o que o estoque.js usa ----

class Elemento {
    constructor(atributos = {}) {
        this.value = '';
        this.textContent = '';
        this.hidden = false;
        this.dataset = {};
        this.atributos = {};
        this.listeners = {};
        this.classList = { add() {}, remove() {} };
        Object.assign(this, atributos);
    }
    set innerHTML(valor) { throw new Error(`innerHTML não pode ser usado: ${valor}`); }
    setAttribute(nome, valor) { this.atributos[nome] = valor; }
    removeAttribute(nome) { delete this.atributos[nome]; }
    addEventListener(tipo, handler) { (this.listeners[tipo] ||= []).push(handler); }
    disparar(tipo) {
        const evento = { target: this, prevenido: false, preventDefault() { this.prevenido = true; } };
        for (const handler of this.listeners[tipo] || []) handler(evento);
        return evento;
    }
}

const espera = () => new Promise(resolve => setImmediate(resolve));
const resposta = (status, corpo) => ({ ok: status < 400, status, json: async () => corpo });
const gravou = (anterior, estoque) => resposta(200, {
    produto_id: 7, estoque_anterior: anterior, estoque, atualizado_em: '2026-12-29T14:32:00-03:00',
});

/** Uma linha com estoque 10. `servidor` recebe cada chamada; os temporizadores só andam com `passarTempo`. */
function montar(servidor, nome = 'Naruto 3') {
    const partes = {
        'button[data-gravar]': new Elemento(),
        'input[name="estoque"]': new Elemento({ value: '10' }),
        'input[name="estoqueEsperado"]': new Elemento({ value: '10' }),
        '[data-marca]': new Elemento(),
        '[data-erro]': new Elemento({ hidden: true }),
    };
    const botoes = { menos: new Elemento({ value: '-1' }), mais: new Elemento({ value: '1' }) };
    const linha = new Elemento({
        dataset: { produto: '7', nome },
        querySelector: seletor => partes[seletor],
        querySelectorAll: seletor => (seletor === 'button[name="ajuste"]' ? [botoes.menos, botoes.mais] : []),
    });
    const aviso = new Elemento();
    const pedidos = [];
    let timers = [];
    const window = new Elemento({
        webAuth: {
            fetch: async (url, opcoes = {}) => {
                const pedido = { url, metodo: opcoes.method || 'GET', corpo: opcoes.body && JSON.parse(opcoes.body) };
                pedidos.push(pedido);
                return servidor(pedido, pedidos.length);
            },
        },
    });
    const document = {
        readyState: 'complete',
        addEventListener() {},
        querySelector: () => aviso,
        querySelectorAll: () => [linha],
    };
    vm.runInNewContext(fs.readFileSync(arquivo, 'utf8'), {
        window, document,
        setTimeout: fn => { timers.push(fn); return fn; },
        clearTimeout: fn => { timers = timers.filter(t => t !== fn); },
    });
    return {
        botoes, pedidos, linha, aviso, window,
        gravar: partes['button[data-gravar]'],
        campo: partes['input[name="estoque"]'],
        marca: partes['[data-marca]'],
        erro: partes['[data-erro]'],
        async passarTempo() { const agora = timers; timers = []; agora.forEach(fn => fn()); await espera(); },
        async digitar(valor) { this.campo.value = valor; this.campo.disparar('input'); this.campo.disparar('change'); await espera(); },
    };
}

test('cliques seguidos são somados e enviados de uma vez como diferença', async () => {
    const tela = montar(() => gravou(10, 13));

    assert.equal(tela.botoes.mais.disparar('click').prevenido, true);
    tela.botoes.mais.disparar('click');
    tela.botoes.mais.disparar('click');
    assert.equal(tela.campo.value, '13');
    assert.equal(tela.pedidos.length, 0);
    await tela.passarTempo();

    assert.deepEqual(tela.pedidos.map(p => p.corpo), [{ produto_id: 7, ajuste: 3 }]);
});

test('a marca só aparece depois da resposta do servidor', async () => {
    let responder;
    const tela = montar(() => new Promise(resolve => { responder = resolve; }));

    tela.botoes.mais.disparar('click');
    await tela.passarTempo();
    assert.equal(tela.marca.textContent, '');

    responder(gravou(10, 11));
    await espera();
    assert.equal(tela.marca.textContent, 'Atualizado: 10 → 11, às 14h32');
    assert.match(tela.aviso.textContent, /Naruto 3.*10.*11/);
});

test('clique durante o envio vai no envio seguinte', async () => {
    const respostas = [];
    const tela = montar(() => new Promise(resolve => respostas.push(resolve)));

    tela.botoes.mais.disparar('click');
    await tela.passarTempo();
    tela.botoes.mais.disparar('click');
    await tela.passarTempo();
    assert.equal(tela.pedidos.length, 1);
    assert.equal(tela.campo.value, '12');

    respostas[0](gravou(10, 11));
    await espera();
    assert.deepEqual(tela.pedidos.map(p => p.corpo.ajuste), [1, 1]);
});

test('o − não passa de zero', async () => {
    const tela = montar(() => gravou(10, 0));
    for (let i = 0; i < 12; i++) tela.botoes.menos.disparar('click');
    await tela.passarTempo();

    assert.equal(tela.pedidos[0].corpo.ajuste, -10);
});

test('valor digitado vai com o que estava na tela, e o mesmo valor não é enviado', async () => {
    const tela = montar(() => gravou(10, 25));

    await tela.digitar('10');
    assert.equal(tela.pedidos.length, 0);
    await tela.digitar('25');

    assert.deepEqual(tela.pedidos.map(p => p.corpo), [{ produto_id: 7, estoque: 25, estoque_esperado: 10 }]);
});

// No Enter o navegador simula um clique no primeiro botão. O submit não serve: o web-auth.js o captura antes e reenvia.
test('Enter não recarrega a página nem envia duas vezes', async () => {
    const tela = montar(() => gravou(10, 25));

    await tela.digitar('25');
    assert.equal(tela.gravar.disparar('click').prevenido, true);
    await espera();

    assert.equal(tela.pedidos.length, 1);
});

test('valor inválido volta ao gravado com aviso, sem enviar', async () => {
    for (const valor of ['', 'abc', '-2', '1.5', '1000000']) {
        const tela = montar(() => gravou(10, 25));
        await tela.digitar(valor);

        assert.equal(tela.pedidos.length, 0, `valor "${valor}" não deveria enviar`);
        assert.equal(tela.campo.value, '10');
        assert.equal(tela.erro.hidden, false);
    }
});

test('conflito mostra o estoque atual e o próximo envio parte dele', async () => {
    const tela = montar((pedido, n) => (n === 1
        ? resposta(409, { message: 'O estoque mudou. Agora são 8 unidades.', estoque_atual: 8 }) : gravou(8, 25)));

    await tela.digitar('25');
    assert.equal(tela.campo.value, '8');
    assert.equal(tela.erro.textContent, 'O estoque mudou. Agora são 8 unidades.');
    assert.equal(tela.marca.textContent, '');

    await tela.digitar('25');
    assert.equal(tela.pedidos[1].corpo.estoque_esperado, 8);
    assert.equal(tela.erro.hidden, true);
});

test('sem resposta do servidor não reenvia: relê o valor gravado e avisa', async () => {
    const tela = montar(pedido => {
        if (pedido.metodo === 'POST') throw new Error('rede');
        return resposta(200, { estoque: 11 });
    });

    tela.botoes.mais.disparar('click');
    await tela.passarTempo();
    await espera();

    assert.deepEqual(tela.pedidos.map(p => p.metodo), ['POST', 'GET']);
    assert.match(tela.pedidos[1].url, /\?produto=7$/);
    assert.equal(tela.campo.value, '11');
    assert.match(tela.erro.textContent, /Sem resposta.*11/);
});

test('sem resposta nem na releitura, pede para recarregar', async () => {
    const tela = montar(() => { throw new Error('rede'); });

    tela.botoes.mais.disparar('click');
    await tela.passarTempo();
    await espera();

    assert.equal(tela.pedidos.length, 2);
    assert.match(tela.erro.textContent, /Recarregue a página/);
});

test('recusa do servidor mostra a mensagem e o valor gravado', async () => {
    const tela = montar(pedido => (pedido.metodo === 'POST'
        ? resposta(400, { message: 'O estoque não pode ficar negativo: há 0 unidades.' }) : resposta(200, { estoque: 0 })));

    tela.botoes.menos.disparar('click');
    await tela.passarTempo();
    await espera();

    assert.equal(tela.campo.value, '0');
    assert.match(tela.erro.textContent, /negativo/);
});

test('resposta não apaga o que a pessoa está digitando', async () => {
    let responder;
    const tela = montar(() => new Promise(resolve => { responder = resolve; }));
    tela.botoes.mais.disparar('click');
    await tela.passarTempo();

    tela.campo.value = '4';
    tela.campo.disparar('input');
    responder(gravou(10, 11));
    await espera();

    assert.equal(tela.campo.value, '4');
});

test('sair da página com mudança por gravar pede confirmação', async () => {
    const tela = montar(() => gravou(10, 11));
    assert.equal(tela.window.disparar('beforeunload').prevenido, false);

    tela.botoes.mais.disparar('click');
    assert.equal(tela.window.disparar('beforeunload').prevenido, true);

    await tela.passarTempo();
    assert.equal(tela.window.disparar('beforeunload').prevenido, false);
});

test('nome do produto é escrito como texto, nunca como HTML', async () => {
    const tela = montar(() => gravou(10, 11), '<img src=x onerror=alert(1)>');
    tela.botoes.mais.disparar('click');
    await tela.passarTempo();

    assert.ok(tela.aviso.textContent.startsWith('<img src=x onerror=alert(1)>'));
});
