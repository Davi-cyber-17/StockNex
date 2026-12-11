package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Estante dentro de um setor. O nome só precisa ser único dentro do mesmo pai.
@Entity
@Table(name = "estantes", uniqueConstraints = @UniqueConstraint(columnNames = {"setor_id", "nome"}))
public class Estante {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o nome da estante.")
    @Size(max = 60, message = "O nome da estante deve ter no máximo 60 caracteres.")
    @Column(nullable = false, length = 60)
    private String nome;

    // O pai é escolhido no formulário (o controller valida e preenche)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "setor_id", nullable = false)
    private Setor setor;

    // Texto completo do local, ex.: "Setor A / Estante 02"
    public String getCaminho() {
        return setor.getNome() + " / " + nome;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public Setor getSetor() { return setor; }
    public void setSetor(Setor setor) { this.setor = setor; }
}