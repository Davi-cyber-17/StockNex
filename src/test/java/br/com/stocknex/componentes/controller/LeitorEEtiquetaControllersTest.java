package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.etiqueta.EtiquetaService;
import br.com.stocknex.componentes.service.LeitorService;
import br.com.stocknex.componentes.service.LeitorService.Resultado;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Respostas do leitor (JSON) e validações da tela de impressão de etiquetas (sem banco de dados)
@ExtendWith(MockitoExtension.class)
class LeitorEEtiquetaControllersTest {

    @Mock private LeitorService leitorService;
    @Mock private EtiquetaService etiquetaService;

    @Test
    void codigoNaoEncontradoDevolve404ComMensagem() {
        when(leitorService.buscar("XYZ")).thenReturn(Optional.empty());

        ResponseEntity<?> resposta = new LeitorController(leitorService).buscar("XYZ");

        assertEquals(404, resposta.getStatusCode().value());
    }

    @Test
    void quantidadeComTextoDevolve400ESemChamarOServico() {
        ResponseEntity<Resultado> resposta = new LeitorController(leitorService).movimentar(7L, "ENTRADA", "dez");

        assertEquals(400, resposta.getStatusCode().value());
        assertFalse(resposta.getBody().sucesso());
        assertTrue(resposta.getBody().mensagem().contains("quantidade inteira"));
        verify(leitorService, never()).movimentar(any(), any(), anyInt());
    }

    @Test
    void erroDeRegraDoServicoViraMensagemNa400() {
        when(leitorService.movimentar(7L, "SAIDA", 50))
                .thenThrow(new IllegalArgumentException("Quantidade maior que o estoque."));

        ResponseEntity<Resultado> resposta = new LeitorController(leitorService).movimentar(7L, "SAIDA", "50");

        assertEquals(400, resposta.getStatusCode().value());
        assertEquals("Quantidade maior que o estoque.", resposta.getBody().mensagem());
    }

    @Test
    void movimentacaoValidaDevolve200() {
        when(leitorService.movimentar(7L, "ENTRADA", 5)).thenReturn(new Resultado(true, "ok", 15));

        ResponseEntity<Resultado> resposta = new LeitorController(leitorService).movimentar(7L, "ENTRADA", " 5 ");

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(15, resposta.getBody().quantidadeAtual());
    }

    @Test
    void formatoOuTamanhoInvalidosVoltamParaAsOpcoesComMensagem() {
        EtiquetaController controller = new EtiquetaController(etiquetaService);
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

        String destino = controller.imprimir(List.of(3L, 4L), "FOLHA", "AMBOS", "1", "50x30", "http://x", new ExtendedModelMap(), redirect);

        assertEquals("redirect:/etiquetas/opcoes?ids=3&ids=4", destino);
        assertNotNull(redirect.getFlashAttributes().get("erro"));

        destino = controller.imprimir(List.of(3L), "TERMICA", "AMBOS", "1", "99x99", "http://x", new ExtendedModelMap(), redirect);
        assertEquals("redirect:/etiquetas/opcoes?ids=3", destino);
    }

    @Test
    void copiasComTextoEConteudoInvalidoViramMensagem() {
        EtiquetaController controller = new EtiquetaController(etiquetaService);
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

        controller.imprimir(List.of(3L), "A4", "AMBOS", "muitas", "50x30", "http://x", new ExtendedModelMap(), redirect);
        assertTrue(((String) redirect.getFlashAttributes().get("erro")).contains("número inteiro"));

        controller.imprimir(List.of(3L), "A4", "HOLOGRAMA", "1", "50x30", "http://x", new ExtendedModelMap(), redirect);
        assertTrue(((String) redirect.getFlashAttributes().get("erro")).contains("QR code"));
    }

    @Test
    void semSelecaoVoltaParaALista() {
        EtiquetaController controller = new EtiquetaController(etiquetaService);
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();
        when(etiquetaService.montar(any(), any(), anyInt(), any()))
                .thenThrow(new IllegalArgumentException("Selecione pelo menos um componente."));

        String destino = controller.imprimir(null, "A4", "AMBOS", "1", "50x30", "http://x", new ExtendedModelMap(), redirect);

        assertEquals("redirect:/componentes", destino);
    }

    @Test
    void impressaoValidaMontaAPaginaComTamanhoDaEtiquetaTermica() {
        EtiquetaController controller = new EtiquetaController(etiquetaService);
        ExtendedModelMap model = new ExtendedModelMap();
        when(etiquetaService.montar(any(), eq(EtiquetaService.Conteudo.AMBOS), eq(2), eq("http://x")))
                .thenReturn(List.of());

        String destino = controller.imprimir(List.of(3L), "TERMICA", "AMBOS", "2", "50x30", "http://x", model, new RedirectAttributesModelMap());

        assertEquals("etiquetas/imprimir", destino);
        assertEquals(true, model.get("termica"));
        assertEquals(50, model.get("largura"));
        assertEquals(30, model.get("altura"));
    }
}