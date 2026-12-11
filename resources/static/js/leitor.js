// Leitor de código pela câmera (ZXing, arquivo local). Lê QR code e Code 128, identifica o componente
// e registra entrada ou saída pelo servidor (MovimentacaoService, origem "Leitor de código").
(function () {
    'use strict';

    var raiz = document.getElementById('leitor');
    if (!raiz) return;

    var urlBuscar = raiz.dataset.buscar;
    var urlMovimentar = raiz.dataset.movimentar;
    var urlDetalhe = raiz.dataset.detalhe;

    var video = document.getElementById('video');
    var seletorCamera = document.getElementById('camera');
    var botaoIniciar = document.getElementById('iniciar');
    var botaoParar = document.getElementById('parar');
    var formManual = document.getElementById('formManual');
    var textoManual = document.getElementById('textoManual');
    var aviso = document.getElementById('aviso');
    var avisoTexto = document.getElementById('avisoTexto');
    var painelResultado = document.getElementById('resultado');
    var campoQuantidade = document.getElementById('quantidade');
    var botaoEntrada = document.getElementById('entrada');
    var botaoSaida = document.getElementById('saida');
    var mensagem = document.getElementById('resMensagem');
    var mensagemTexto = document.getElementById('resMensagemTexto');

    var leitor = null;
    var componenteAtual = null;

    // ---------- mensagens ----------
    function mostrarAviso(texto) {
        avisoTexto.textContent = texto;
        aviso.hidden = false;
    }

    function limparAviso() {
        aviso.hidden = true;
    }

    function mostrarMensagem(texto, sucesso) {
        mensagemTexto.textContent = texto;
        mensagem.className = 'alerta ' + (sucesso ? 'sucesso' : 'erro');
        mensagem.hidden = false;
    }

    // ---------- câmera ----------
    function cameraDisponivel() {
        return window.isSecureContext && navigator.mediaDevices && navigator.mediaDevices.getUserMedia;
    }

    function descreverErro(erro) {
        var nome = erro && erro.name;
        if (nome === 'NotAllowedError') return 'A permissão da câmera foi negada. Libere o acesso nas configurações do navegador.';
        if (nome === 'NotFoundError') return 'Nenhuma câmera foi encontrada neste aparelho.';
        if (nome === 'NotReadableError') return 'A câmera está sendo usada por outro aplicativo.';
        return 'Não foi possível abrir a câmera. Use o campo para digitar o código.';
    }

    function listarCameras() {
        if (!leitor) return;
        leitor.listVideoInputDevices().then(function (dispositivos) {
            if (seletorCamera.options.length > 1) return;   // já preenchido
            dispositivos.forEach(function (dispositivo, indice) {
                var opcao = document.createElement('option');
                opcao.value = dispositivo.deviceId;
                opcao.textContent = dispositivo.label || ('Câmera ' + (indice + 1));
                seletorCamera.appendChild(opcao);
            });
        }).catch(function () { /* o seletor fica só com a opção padrão */ });
    }

    function pararCamera() {
        if (leitor) {
            leitor.reset();
            leitor = null;
        }
        botaoIniciar.hidden = false;
        botaoParar.hidden = true;
    }

    function iniciarCamera() {
        limparAviso();
        if (typeof ZXing === 'undefined') {
            mostrarAviso('A biblioteca ZXing não foi encontrada. Coloque o arquivo zxing.min.js em ' +
                'src/main/resources/static/js/ (veja o README).');
            return;
        }
        if (!cameraDisponivel()) {
            mostrarAviso('A câmera só funciona em HTTPS ou em localhost. Veja no README como abrir o sistema em HTTPS ' +
                'para testar no celular. Enquanto isso, digite o código no campo abaixo.');
            return;
        }

        pararCamera();
        var dicas = new Map();
        dicas.set(ZXing.DecodeHintType.POSSIBLE_FORMATS, [ZXing.BarcodeFormat.QR_CODE, ZXing.BarcodeFormat.CODE_128]);
        leitor = new ZXing.BrowserMultiFormatReader(dicas, 300);

        var restricoes = seletorCamera.value
            ? { video: { deviceId: { exact: seletorCamera.value } } }
            : { video: { facingMode: { ideal: 'environment' } } };   // câmera traseira, quando existir

        leitor.decodeFromConstraints(restricoes, video, function (resultado) {
            if (resultado) aoLer(resultado.getText());   // erros de "nada lido ainda" são normais e ignorados
        }).then(function () {
            botaoIniciar.hidden = true;
            botaoParar.hidden = false;
            listarCameras();
        }).catch(function (erro) {
            pararCamera();
            mostrarAviso(descreverErro(erro));
        });
    }

    // ---------- identificar o componente ----------
    function aoLer(texto) {
        pararCamera();   // pausa para não ler o mesmo código várias vezes
        if (navigator.vibrate) navigator.vibrate(120);
        buscar(texto);
    }

    function buscar(texto) {
        limparAviso();
        fetch(urlBuscar + '?texto=' + encodeURIComponent(texto))
            .then(function (resposta) {
                if (resposta.status === 404) throw new Error('nao-encontrado');
                if (!resposta.ok) throw new Error('falha');
                return resposta.json();
            })
            .then(mostrarComponente)
            .catch(function (erro) {
                painelResultado.hidden = true;
                mostrarAviso(erro.message === 'nao-encontrado'
                    ? 'Nenhum componente encontrado para "' + texto + '".'
                    : 'Não foi possível consultar o componente. Tente de novo.');
            });
    }

    function mostrarComponente(componente) {
        componenteAtual = componente;
        document.getElementById('resCodigo').textContent = componente.codigo;
        document.getElementById('resNome').textContent = componente.nome;
        document.getElementById('resLocal').textContent = componente.localizacao || '—';
        document.getElementById('resQuantidade').textContent = componente.quantidade;
        document.getElementById('resSituacao').textContent = '(' + componente.situacao + ')';
        document.getElementById('resFaixa').textContent = componente.minimo + ' / ' + componente.maximo;
        document.getElementById('resDetalhe').href = urlDetalhe + componente.id;
        campoQuantidade.value = 1;
        mensagem.hidden = true;
        painelResultado.hidden = false;
        painelResultado.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    // ---------- registrar entrada ou saída ----------
    function movimentar(tipo) {
        if (!componenteAtual) return;
        botaoEntrada.disabled = true;
        botaoSaida.disabled = true;

        var dados = new URLSearchParams();
        dados.set('id', componenteAtual.id);
        dados.set('tipo', tipo);
        dados.set('quantidade', campoQuantidade.value);

        fetch(urlMovimentar, {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: dados.toString()
        })
            .then(function (resposta) { return resposta.json(); })
            .then(function (resultado) {
                mostrarMensagem(resultado.mensagem, resultado.sucesso);
                if (resultado.sucesso) {
                    componenteAtual.quantidade = resultado.quantidadeAtual;
                    document.getElementById('resQuantidade').textContent = resultado.quantidadeAtual;
                }
            })
            .catch(function () { mostrarMensagem('Não foi possível registrar. Tente de novo.', false); })
            .then(function () {
                botaoEntrada.disabled = false;
                botaoSaida.disabled = false;
            });
    }

    function lerOutro() {
        painelResultado.hidden = true;
        componenteAtual = null;
        iniciarCamera();
    }

    // ---------- eventos ----------
    botaoIniciar.addEventListener('click', iniciarCamera);
    botaoParar.addEventListener('click', pararCamera);
    botaoEntrada.addEventListener('click', function () { movimentar('ENTRADA'); });
    botaoSaida.addEventListener('click', function () { movimentar('SAIDA'); });
    document.getElementById('lerOutro').addEventListener('click', lerOutro);
    formManual.addEventListener('submit', function (evento) {
        evento.preventDefault();
        var texto = textoManual.value.trim();
        if (texto) buscar(texto);
    });
    window.addEventListener('pagehide', pararCamera);   // libera a câmera ao sair da página
})();