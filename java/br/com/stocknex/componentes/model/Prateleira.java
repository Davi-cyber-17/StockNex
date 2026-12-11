package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Prateleira dentro de uma estante. O nome só precisa ser único dentro do mesmo pai.
@Entity
@Table(name = "prateleiras", uniqueConstraints = @UniqueConstraint(columnNames = {"estante_id", "nome"}))
public class Prateleira {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o nome da prateleira.")
    @Size(max = 60, message = "O nome da prateleira deve ter no máximo 60 caracteres.")
    @Column(nullable = false, length = 60)
    private String nome;

    // O pai é escolhido no formulário (o controller valida e preenche)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estante_id", nullable = false)
    private Estante estante;

    // Texto completo do local, ex.: "Setor A / Estante 02"
    public String getCaminho() {
        return estante.getCaminho() + " / " + nome;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public Estante getEstante() { return estante; }
    public void setEstante(Estante estante) { this.estante = estante; }
}