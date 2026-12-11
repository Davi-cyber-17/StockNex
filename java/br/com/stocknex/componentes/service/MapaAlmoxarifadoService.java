package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.*;
import br.com.stocknex.componentes.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Monta a árvore do almoxarifado (setor > estante > prateleira > gaveta > componentes)
// para a tela do mapa. Faz só 5 consultas, sem N+1.
@Service
public class MapaAlmoxarifadoService {

    // Pequenos "pacotes de dados" para a tela (cada nível guarda seus filhos)
    public record GavetaMapa(Gaveta gaveta, List<Componente> componentes) {}
    public record PrateleiraMapa(Prateleira prateleira, List<GavetaMapa> gavetas) {}
    public record EstanteMapa(Estante estante, List<PrateleiraMapa> prateleiras) {}
    public record SetorMapa(Setor setor, List<EstanteMapa> estantes) {}

    private final SetorRepository setorRepository;
    private final EstanteRepository estanteRepository;
    private final PrateleiraRepository prateleiraRepository;
    private final GavetaRepository gavetaRepository;
    private final ComponenteRepository componenteRepository;

    public MapaAlmoxarifadoService(SetorRepository setorRepository, EstanteRepository estanteRepository,
                                   PrateleiraRepository prateleiraRepository, GavetaRepository gavetaRepository,
                                   ComponenteRepository componenteRepository) {
        this.setorRepository = setorRepository;
        this.estanteRepository = estanteRepository;
        this.prateleiraRepository = prateleiraRepository;
        this.gavetaRepository = gavetaRepository;
        this.componenteRepository = componenteRepository;
    }

    @Transactional(readOnly = true)
    public List<SetorMapa> montar() {
        return montarMapa(setorRepository.findAllByOrderByNomeAsc(),
                estanteRepository.listarComCaminho(),
                prateleiraRepository.listarComCaminho(),
                gavetaRepository.listarComCaminho(),
                componenteRepository.listarComGaveta());
    }

    // Quantos componentes ainda usam só o texto de localização (sem gaveta)
    @Transactional(readOnly = true)
    public long contarSemGaveta() {
        return componenteRepository.countByGavetaIsNull();
    }

    // Só organiza listas já carregadas (por isso é fácil de testar, sem banco).
    // Setores sem estantes e gavetas vazias também aparecem no mapa.
    public List<SetorMapa> montarMapa(List<Setor> setores, List<Estante> estantes,
                                      List<Prateleira> prateleiras, List<Gaveta> gavetas,
                                      List<Componente> componentes) {
        Map<Long, List<Componente>> componentesPorGaveta = new LinkedHashMap<>();
        for (Componente c : componentes) {
            componentesPorGaveta.computeIfAbsent(c.getGaveta().getId(), id -> new ArrayList<>()).add(c);
        }

        Map<Long, List<GavetaMapa>> gavetasPorPrateleira = new LinkedHashMap<>();
        for (Gaveta g : gavetas) {
            List<Componente> itens = componentesPorGaveta.getOrDefault(g.getId(), new ArrayList<>());
            gavetasPorPrateleira.computeIfAbsent(g.getPrateleira().getId(), id -> new ArrayList<>())
                    .add(new GavetaMapa(g, itens));
        }

        Map<Long, List<PrateleiraMapa>> prateleirasPorEstante = new LinkedHashMap<>();
        for (Prateleira p : prateleiras) {
            List<GavetaMapa> filhas = gavetasPorPrateleira.getOrDefault(p.getId(), new ArrayList<>());
            prateleirasPorEstante.computeIfAbsent(p.getEstante().getId(), id -> new ArrayList<>())
                    .add(new PrateleiraMapa(p, filhas));
        }

        Map<Long, List<EstanteMapa>> estantesPorSetor = new LinkedHashMap<>();
        for (Estante e : estantes) {
            List<PrateleiraMapa> filhas = prateleirasPorEstante.getOrDefault(e.getId(), new ArrayList<>());
            estantesPorSetor.computeIfAbsent(e.getSetor().getId(), id -> new ArrayList<>())
                    .add(new EstanteMapa(e, filhas));
        }

        List<SetorMapa> mapa = new ArrayList<>();
        for (Setor s : setores) {
            mapa.add(new SetorMapa(s, estantesPorSetor.getOrDefault(s.getId(), new ArrayList<>())));
        }
        return mapa;
    }
}