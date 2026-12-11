// Tela de opções das etiquetas: mostra só os campos que fazem sentido e lembra o endereço do sistema.
(function () {
    'use strict';

    var CHAVE_ENDERECO = 'stocknex-endereco-do-sistema';
    var formato = document.getElementById('formato');
    var conteudo = document.getElementById('conteudo');
    var blocoTamanho = document.getElementById('blocoTamanho');
    var blocoEndereco = document.getElementById('blocoEndereco');
    var endereco = document.getElementById('endereco');
    var formulario = document.getElementById('formEtiquetas');
    if (!formato || !formulario) return;

    function atualizar() {
        blocoTamanho.hidden = formato.value !== 'TERMICA';
        blocoEndereco.hidden = conteudo.value === 'BARRAS';   // só o código de barras não precisa do endereço
    }

    // Se você já informou o endereço do computador na rede antes, ele volta preenchido
    try {
        var salvo = localStorage.getItem(CHAVE_ENDERECO);
        if (salvo) endereco.value = salvo;
    } catch (e) { /* navegador sem armazenamento: segue com o endereço sugerido */ }

    formulario.addEventListener('submit', function () {
        try {
            if (endereco.value.trim()) localStorage.setItem(CHAVE_ENDERECO, endereco.value.trim());
        } catch (e) { /* ignora */ }
    });

    formato.addEventListener('change', atualizar);
    conteudo.addEventListener('change', atualizar);
    atualizar();
})();