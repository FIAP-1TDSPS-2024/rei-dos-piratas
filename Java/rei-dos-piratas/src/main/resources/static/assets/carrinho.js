/*
 * Carrinho (/web/conta/carrinho): ao mudar o número de um item, envia o formulário de quantidade na hora.
 * Os botões − e + já são envios do próprio formulário; aqui só cuidamos do campo digitado.
 * Valor vazio, não inteiro ou menor que 1 não é enviado (para tirar o item existe o botão Remover).
 */
(() => {
    function ligarQuantidade(form) {
        const campo = form.querySelector('input[name="quantidade"]');
        if (!campo) return;
        campo.addEventListener('change', () => {
            const texto = String(campo.value).trim();
            if (!/^\d+$/.test(texto) || Number(texto) < 1) return;
            form.requestSubmit();
        });
    }

    window.carrinho = { ligarQuantidade };

    const iniciar = () => document.querySelectorAll('form[data-quantidade-form]').forEach(form => ligarQuantidade(form));
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', iniciar);
    else iniciar();
})();
