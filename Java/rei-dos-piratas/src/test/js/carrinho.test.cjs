const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const code = fs.readFileSync(path.join(__dirname, '../../main/resources/static/assets/carrinho.js'), 'utf8');

// ---- DOM mínimo: só o que o carrinho.js usa ----

class Campo {
    constructor(value, min = '1') {
        this.value = value;
        this.min = min;
        this.listeners = {};
    }
    addEventListener(tipo, handler) { (this.listeners[tipo] ||= []).push(handler); }
    disparar(tipo) { for (const handler of this.listeners[tipo] || []) handler({ target: this }); }
}

class Formulario {
    constructor(campo) {
        this.campo = campo;
        this.enviado = 0;
    }
    querySelector(seletor) { return seletor === 'input[name="quantidade"]' ? this.campo : null; }
    requestSubmit() { this.enviado++; }
}

function carregar(formularios = []) {
    const window = {};
    const document = {
        readyState: 'complete',
        addEventListener() {},
        querySelectorAll: seletor => (seletor === 'form[data-quantidade-form]' ? formularios : []),
    };
    vm.runInNewContext(code, { window, document });
    return window.carrinho;
}

test('mudar o número envia o formulário com a nova quantidade', () => {
    const campo = new Campo('3');
    const form = new Formulario(campo);
    carregar([form]);

    campo.disparar('change');

    assert.equal(form.enviado, 1);
});

test('campo vazio ou inválido não envia o formulário', () => {
    for (const valor of ['', 'abc', '-2', '0']) {
        const campo = new Campo(valor);
        const form = new Formulario(campo);
        carregar([form]);

        campo.disparar('change');

        assert.equal(form.enviado, 0, `valor "${valor}" não deveria enviar`);
    }
});

test('formulário sem campo de quantidade é ignorado sem erro', () => {
    const form = new Formulario(null);
    assert.doesNotThrow(() => carregar([form]));
});
