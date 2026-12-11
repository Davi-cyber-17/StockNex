package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Uma contagem física. Serve para o inventário pontual e para o periódico (mesma estrutura):
// o periódico só tem periodicidade e, ao ser fechado, gera a próxima ocorrência.
@Entity
@Table(name = "inventarios")
public class Inventario {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o nome do inventário.")
    @Size(max = 120, message = "O nome do inventário deve ter no máximo 120 caracteres.")
    @Column(nullable = false, length = 120)
    private String nome;

    @NotNull(message = "Escolha o tipo do inventário.")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoInventario tipo;

    // Só no periódico
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PeriodicidadeInventario periodicidade;

    @NotNull(message = "Escolha quais componentes entram na contagem.")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EscopoInventario escopo;

    // Setor ou categoria do escopo, guardados como id + nome (sem chave estrangeira):
    // assim excluir o setor ou a categoria depois não quebra o histórico.
    private Long escopoId;

    @Column(length = 120)
    private String escopoNome;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Column(nullable = false)
    private LocalDate dataPrevista;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusInventario status = StatusInventario.AGENDADO;

    private LocalDateTime criadoEm;
    private LocalDateTime iniciadoEm;
    private LocalDateTime fechadoEm;

    public boolean isPeriodico() {
        return tipo == TipoInventario.PERIODICO;
    }

    public String getDataPrevistaFormatada() {
        return dataPrevista == null ? "" : dataPrevista.format(DATA);
    }

    public String getIniciadoEmFormatado() {
        return iniciadoEm == null ? "" : iniciadoEm.format(DATA_HORA);
    }

    public String getFechadoEmFormatado() {
        return fechadoEm == null ? "" : fechadoEm.format(DATA_HORA);
    }

    public String getEscopoDescricao() {
        if (escopo == null) return "";
        return escopo == EscopoInventario.TODOS || escopoNome == null
                ? escopo.getRotulo() : escopo.getRotulo() + ": " + escopoNome;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public TipoInventario getTipo() { return tipo; }
    public void setTipo(TipoInventario tipo) { this.tipo = tipo; }
    public PeriodicidadeInventario getPeriodicidade() { return periodicidade; }
    public void setPeriodicidade(PeriodicidadeInventario periodicidade) { this.periodicidade = periodicidade; }
    public EscopoInventario getEscopo() { return escopo; }
    public void setEscopo(EscopoInventario escopo) { this.escopo = escopo; }
    public Long getEscopoId() { return escopoId; }
    public void setEscopoId(Long escopoId) { this.escopoId = escopoId; }
    public String getEscopoNome() { return escopoNome; }
    public void setEscopoNome(String escopoNome) { this.escopoNome = escopoNome; }
    public LocalDate getDataPrevista() { return dataPrevista; }
    public void setDataPrevista(LocalDate dataPrevista) { this.dataPrevista = dataPrevista; }
    public StatusInventario getStatus() { return status; }
    public void setStatus(StatusInventario status) { this.status = status; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(LocalDateTime criadoEm) { this.criadoEm = criadoEm; }
    public LocalDateTime getIniciadoEm() { return iniciadoEm; }
    public void setIniciadoEm(LocalDateTime iniciadoEm) { this.iniciadoEm = iniciadoEm; }
    public LocalDateTime getFechadoEm() { return fechadoEm; }
    public void setFechadoEm(LocalDateTime fechadoEm) { this.fechadoEm = fechadoEm; }
}
