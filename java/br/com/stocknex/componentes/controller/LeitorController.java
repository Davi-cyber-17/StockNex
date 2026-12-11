package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.service.LeitorService;
import br.com.stocknex.componentes.service.LeitorService.Resultado;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// Leitor de código de barras e QR pela câmera do celular (a leitura é feita no navegador, com ZXing).
// /leitor é a tela; /leitor/buscar e /leitor/movimentar respondem JSON para o JavaScript da tela.
@Controller
@RequestMapping("/leitor")
public class LeitorController {
    private final LeitorService service;

    public LeitorController(LeitorService service) {
        this.service = service;
    }

    @GetMapping
    public String leitor() {
        return "leitor/leitor";
    }

    @GetMapping("/buscar")
    @ResponseBody
    public ResponseEntity<?> buscar(@RequestParam(required = false) String texto) {
        return service.buscar(texto)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(404)
                        .body(Map.of("mensagem", "Nenhum componente encontrado para o código lido.")));
    }

    @PostMapping("/movimentar")
    @ResponseBody
    public ResponseEntity<Resultado> movimentar(@RequestParam Long id, @RequestParam String tipo,
                                                @RequestParam(required = false) String quantidade) {
        try {
            return ResponseEntity.ok(service.movimentar(id, tipo, lerQuantidade(quantidade)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new Resultado(false, e.getMessage(), null));
        }
    }

    // Texto ou decimal vira mensagem de erro (nunca erro 500)
    private int lerQuantidade(String texto) {
        try {
            return Integer.parseInt(texto == null ? "" : texto.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe uma quantidade inteira de 1 a 1.000.000.");
        }
    }
}