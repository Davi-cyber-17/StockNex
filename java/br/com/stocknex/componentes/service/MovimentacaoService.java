package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.Movimentacao;
import br.com.stocknex.componentes.model.OrigemMovimentacao;
import br.com.stocknex.componentes.model.TipoMovimentacao;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Único ponto de entrada para alterar o estoque.
// Cada método muda a quantidade e grava a movimentação na mesma transação (tudo ou nada).
@Service
public class MovimentacaoService {
    private final MovimentacaoRepository movimentacaoRepository;
    private final ComponenteRepository componenteRepository;

    public MovimentacaoService(MovimentacaoRepository movimentacaoRepository,
                               ComponenteRepository componenteRepository) {
        this.movimentacaoRepository = movimentacaoRepository;
        this.componenteRepository = componenteRepository;
    }

    // Soma ao estoque e registra ENTRADA
    @Transactional
    public void entrada(Componente c, int quantidade, OrigemMovimentacao origem, String observacao) {
        validarQuantidade(quantidade);
        int saldoAnterior = saldoAtual(c);
        c.setQuantidade(saldoAnterior + quantidade);
        componenteRepository.save(c);
        registrar(c, TipoMovimentacao.ENTRADA, origem, quantidade, saldoAnterior, observacao);
    }

    // Subtrai do estoque e registra SAIDA
    @Transactional
    public void saida(Componente c, int quantidade, OrigemMovimentacao origem, String observacao) {
        baixar(c, quantidade, TipoMovimentacao.SAIDA, origem, observacao);
    }

    // Igual à saída, mas registra BAIXA_BOM (usada nas próximas fases)
    @Transactional
    public void baixaBom(Componente c, int quantidade, OrigemMovimentacao origem, String observacao) {
        baixar(c, quantidade, TipoMovimentacao.BAIXA_BOM, origem, observacao);
    }

    // Define o estoque como novaQuantidade e registra a diferença (diferença 0 não registra nada)
    @Transactional
    public void ajustarPara(Componente c, int novaQuantidade, TipoMovimentacao tipoAjuste,
                            OrigemMovimentacao origem, String observacao) {
        if (tipoAjuste != TipoMovimentacao.AJUSTE_MANUAL && tipoAjuste != TipoMovimentacao.AJUSTE_INVENTARIO) {
            throw new IllegalArgumentException("O tipo do ajuste deve ser AJUSTE_MANUAL ou AJUSTE_INVENTARIO.");
        }
        if (novaQuantidade < 0) {
            throw new IllegalArgumentException("A nova quantidade não pode ser negativa.");
        }
        int saldoAnterior = saldoAtual(c);
        int diferenca = novaQuantidade - saldoAnterior;
        if (diferenca == 0) return; // nada mudou, nada a registrar

        c.setQuantidade(novaQuantidade);
        componenteRepository.save(c);
        registrar(c, tipoAjuste, origem, Math.abs(diferenca), saldoAnterior, observacao);
    }

    // Só registra o histórico de uma alteração que JÁ foi gravada (edição manual).
    // Não mexe de novo na quantidade do componente.
    @Transactional
    public void registrarAjusteJaAplicado(Componente c, int quantidadeAnterior, OrigemMovimentacao origem) {
        int diferenca = saldoAtual(c) - quantidadeAnterior;
        if (diferenca == 0) return;
        registrar(c, TipoMovimentacao.AJUSTE_MANUAL, origem, Math.abs(diferenca), quantidadeAnterior, null);
    }

    // Registra a ENTRADA "Saldo inicial" de um componente novo, sem somar a quantidade de novo
    @Transactional
    public void registrarSaldoInicial(Componente c, OrigemMovimentacao origem) {
        int saldo = saldoAtual(c);
        if (saldo <= 0) return;
        registrar(c, TipoMovimentacao.ENTRADA, origem, saldo, 0, "Saldo inicial");
    }

    // Parte comum de SAIDA e BAIXA_BOM
    private void baixar(Componente c, int quantidade, TipoMovimentacao tipo,
                        OrigemMovimentacao origem, String observacao) {
        validarQuantidade(quantidade);
        int saldoAnterior = saldoAtual(c);
        if (quantidade > saldoAnterior) {
            throw new IllegalArgumentException("Estoque insuficiente de " + c.getNome()
                    + ": disponível " + saldoAnterior + ", solicitado " + quantidade + ".");
        }
        c.setQuantidade(saldoAnterior - quantidade);
        componenteRepository.save(c);
        registrar(c, tipo, origem, quantidade, saldoAnterior, observacao);
    }

    // Monta e grava a movimentação; o saldo após é a quantidade atual do componente
    private void registrar(Componente c, TipoMovimentacao tipo, OrigemMovimentacao origem,
                           int quantidade, int saldoAnterior, String observacao) {
        Movimentacao m = new Movimentacao();
        m.setComponente(c);
        m.setTipo(tipo);
        m.setOrigem(origem);
        m.setQuantidade(quantidade);
        m.setSaldoAnterior(saldoAnterior);
        m.setSaldoApos(saldoAtual(c));
        m.setObservacao(observacao);
        movimentacaoRepository.save(m);
    }

    private void validarQuantidade(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero.");
        }
    }

    private int saldoAtual(Componente c) {
        return c.getQuantidade() == null ? 0 : c.getQuantidade();
    }
}