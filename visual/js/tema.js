// Modo claro/escuro. Este arquivo vai no <head> de todas as páginas: o tema é aplicado antes de a página
// aparecer (sem "piscar"), e o botão de alternar é criado quando a página termina de carregar.
(function () {
    'use strict';

    var CHAVE = 'stocknex-tema';
    var html = document.documentElement;

    function lerPreferencia() {
        try {
            var salvo = localStorage.getItem(CHAVE);
            if (salvo === 'claro' || salvo === 'escuro') return salvo;
        } catch (e) { /* navegador sem armazenamento */ }
        // Sem escolha salva, segue o tema do sistema operacional
        return window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'escuro' : 'claro';
    }

    function aplicar(tema) {
        html.setAttribute('data-tema', tema);
    }

    aplicar(lerPreferencia());

    document.addEventListener('DOMContentLoaded', function () {
        var topo = document.querySelector('.topo');
        if (!topo) return;

        var botao = document.createElement('button');
        botao.type = 'button';
        botao.className = 'alternar-tema';

        function atualizarBotao() {
            var escuro = html.getAttribute('data-tema') === 'escuro';
            botao.textContent = escuro ? '☀ Claro' : '☾ Escuro';
            botao.setAttribute('aria-label', escuro ? 'Mudar para o tema claro' : 'Mudar para o tema escuro');
        }

        botao.addEventListener('click', function () {
            var novo = html.getAttribute('data-tema') === 'escuro' ? 'claro' : 'escuro';
            aplicar(novo);
            try { localStorage.setItem(CHAVE, novo); } catch (e) { /* ignora */ }
            atualizarBotao();
            window.dispatchEvent(new Event('stocknex-tema'));   // os gráficos se redesenham com as novas cores
        });

        atualizarBotao();
        topo.appendChild(botao);
    });
})();