// Lista de componentes: seleção múltipla (ações em lote) e atalhos de teclado.
(function () {
    'use strict';

    // ---------- seleção múltipla ----------
    var selecionarTodos = document.getElementById('selecionarTodos');
    var itens = Array.prototype.slice.call(document.querySelectorAll('.sel-item'));
    var contador = document.getElementById('contadorSelecao');
    var botoesLote = document.querySelectorAll('[data-requer-selecao]');

    function atualizarSelecao() {
        var marcados = itens.filter(function (caixa) { return caixa.checked; }).length;
        if (contador) contador.textContent = marcados + ' selecionado(s)';
        Array.prototype.forEach.call(botoesLote, function (botao) { botao.disabled = marcados === 0; });
        if (selecionarTodos) {
            selecionarTodos.checked = marcados > 0 && marcados === itens.length;
            selecionarTodos.indeterminate = marcados > 0 && marcados < itens.length;
        }
    }

    if (selecionarTodos) {
        selecionarTodos.addEventListener('change', function () {
            itens.forEach(function (caixa) { caixa.checked = selecionarTodos.checked; });
            atualizarSelecao();
        });
    }
    itens.forEach(function (caixa) { caixa.addEventListener('change', atualizarSelecao); });
    atualizarSelecao();

    // ---------- atalhos de teclado ----------
    // Tipos de <input> em que a pessoa NÃO digita texto: nesses os atalhos continuam valendo.
    var TIPOS_SEM_TEXTO = ['checkbox', 'radio', 'button', 'submit', 'reset', 'image'];

    function emCampoDeTexto(elemento) {
        if (!elemento) return false;
        var tag = elemento.tagName;
        if (tag === 'TEXTAREA' || tag === 'SELECT') return true;
        if (elemento.isContentEditable) return true;
        if (tag === 'INPUT') return TIPOS_SEM_TEXTO.indexOf((elemento.type || '').toLowerCase()) === -1;
        return false;
    }

    document.addEventListener('keydown', function (evento) {
        if (evento.defaultPrevented || evento.ctrlKey || evento.altKey || evento.metaKey) return;
        if (emCampoDeTexto(evento.target)) return;   // atalhos desativados enquanto se digita

        if (evento.key === '/') {
            var busca = document.querySelector('input[name="busca"][type="search"]');
            if (busca) {
                evento.preventDefault();   // evita que a própria "/" seja digitada na busca
                busca.focus();
                busca.select();
            }
        } else if (evento.key === 'n' || evento.key === 'N') {
            var novo = document.querySelector('a[href$="/componentes/novo"]');
            if (novo) {
                evento.preventDefault();
                window.location.href = novo.href;
            }
        } else if (evento.key === '?') {
            var ajuda = document.getElementById('ajudaAtalhos');
            if (ajuda) ajuda.hidden = !ajuda.hidden;
        }
    });
})();
