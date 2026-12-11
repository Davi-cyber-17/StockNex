package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Inventario;
import br.com.stocknex.componentes.service.InventarioService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

// Entrega à tela de componentes (a tela inicial) a lista de inventários vencidos para o lembrete.
// Fica aqui para não mexer no ComponenteController.listar.
@ControllerAdvice(assignableTypes = ComponenteController.class)
public class LembreteInventarioAdvice {
    private final InventarioService service;

    public LembreteInventarioAdvice(InventarioService service) {
        this.service = service;
    }

    @ModelAttribute("inventariosVencidos")
    public List<Inventario> inventariosVencidos(HttpServletRequest request) {
        // Só consulta quando a tela é aberta (GET); nos envios de formulário não precisa
        if (!"GET".equals(request.getMethod())) return List.of();
        return service.vencidos();
    }
}
