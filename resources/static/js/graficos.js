// Tela de gráficos: busca os dados em /graficos/dados/... e desenha com o Chart.js (arquivo local).
(function () {
    'use strict';

    var cartoes = document.querySelectorAll('.cartao-grafico');

    function mostrarAviso(cartao, texto) {
        var aviso = cartao.querySelector('.grafico-vazio');
        var canvas = cartao.querySelector('canvas');
        aviso.textContent = texto;
        aviso.hidden = false;
        canvas.hidden = true;
    }

    // Sem o arquivo da biblioteca não dá para desenhar: avisa onde colocá-lo
    if (typeof Chart === 'undefined') {
        Array.prototype.forEach.call(cartoes, function (cartao) {
            mostrarAviso(cartao, 'A biblioteca Chart.js não foi encontrada. Coloque o arquivo chart.umd.min.js em ' +
                'src/main/resources/static/js/ (veja o README).');
        });
        return;
    }

    var numero = new Intl.NumberFormat('pt-BR');

    // Usa as cores do tema (variáveis do CSS); se não existirem, usa um valor padrão
    function cor(variavel, padrao) {
        var valor = getComputedStyle(document.documentElement).getPropertyValue(variavel).trim();
        return valor || padrao;
    }

    // Textos e linhas dos gráficos seguem o tema (claro ou escuro) atual da página
    function ajustarCoresDoTema() {
        Chart.defaults.color = cor('--texto-suave', '#666666');
        Chart.defaults.borderColor = cor('--borda', 'rgba(0, 0, 0, 0.1)');
    }

    function configuracao(tipo, pontos) {
        var rotulos = pontos.map(function (p) { return p.rotulo; });
        var valores = pontos.map(function (p) { return p.valor; });
        var azul = cor('--azul-600', '#2563EB');
        var ciano = cor('--ciano', '#06B6D4');
        var opcoes = {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false }, tooltip: { callbacks: {} } },
            scales: { y: { beginAtZero: true, ticks: { callback: function (v) { return numero.format(v); } } } }
        };

        if (tipo === 'categoria') {
            opcoes.plugins.tooltip.callbacks.label = function (contexto) {
                return numero.format(contexto.parsed.y) + ' unidade(s) em ' + pontos[contexto.dataIndex].itens + ' item(ns)';
            };
            return { type: 'bar', data: { labels: rotulos, datasets: [{ data: valores, backgroundColor: azul }] }, options: opcoes };
        }

        if (tipo === 'movimentados') {
            opcoes.indexAxis = 'y';   // barras deitadas: os nomes dos componentes ficam legíveis
            opcoes.scales = { x: { beginAtZero: true, ticks: { precision: 0 } } };
            opcoes.plugins.tooltip.callbacks.label = function (contexto) {
                return numero.format(contexto.parsed.x) + ' movimentação(ões)';
            };
            return { type: 'bar', data: { labels: rotulos, datasets: [{ data: valores, backgroundColor: ciano }] }, options: opcoes };
        }

        // consumo por mês
        opcoes.plugins.tooltip.callbacks.label = function (contexto) {
            return numero.format(contexto.parsed.y) + ' unidade(s) consumida(s)';
        };
        return {
            type: 'line',
            data: { labels: rotulos, datasets: [{ data: valores, borderColor: azul, backgroundColor: azul + '33',
                    fill: true, tension: 0.25, pointRadius: 3 }] },
            options: opcoes
        };
    }

    function iniciar(cartao) {
        var canvas = cartao.querySelector('canvas');
        var aviso = cartao.querySelector('.grafico-vazio');
        var seletor = cartao.querySelector('select[data-parametro]');
        var grafico = null;
        var ultimosPontos = null;

        function desenhar(pontos) {
            ultimosPontos = pontos;
            var semDados = !pontos.length || pontos.every(function (p) { return p.valor === 0; });
            if (grafico) { grafico.destroy(); grafico = null; }
            if (semDados) {
                mostrarAviso(cartao, 'Ainda não há dados para este gráfico.');
                return;
            }
            aviso.hidden = true;
            canvas.hidden = false;
            ajustarCoresDoTema();
            grafico = new Chart(canvas, configuracao(canvas.dataset.tipo, pontos));
        }

        function buscar() {
            var url = canvas.dataset.url;
            if (seletor) url += '?' + seletor.dataset.parametro + '=' + encodeURIComponent(seletor.value);
            fetch(url)
                .then(function (resposta) {
                    if (!resposta.ok) throw new Error('Falha ao carregar');
                    return resposta.json();
                })
                .then(desenhar)
                .catch(function () { mostrarAviso(cartao, 'Não foi possível carregar os dados deste gráfico.'); });
        }

        if (seletor) seletor.addEventListener('change', buscar);
        // Ao trocar o tema, redesenha com as novas cores (sem buscar os dados de novo)
        window.addEventListener('stocknex-tema', function () { if (ultimosPontos) desenhar(ultimosPontos); });
        buscar();
    }

    Array.prototype.forEach.call(cartoes, iniciar);
})();
