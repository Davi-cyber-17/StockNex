package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Gaveta dentro de uma prateleira (nível mais baixo; é onde o componente fica). O nome só precisa ser único dentro do mesmo pai.
@Entity
@Table(name = "gavetas", uniqueConstraints = @UniqueConstraint(columnNames = {"prateleira_id", "nome"}))
public class Gaveta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o nome da gaveta.")
    @Size(max = 60, message = "O nome da gaveta deve ter no máximo 60 caracteres.")
    @Column(nullable = false, length = 60)
    private String nome;

    // O pai é escolhido no formulário (o controller valida e preenche)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prateleira_id", nullable = false)
    private Prateleira prateleira;

    // Texto completo do local, ex.: "Setor A / Estante 02"
    public String getCaminho() {
        return prateleira.getCaminho() + " / " + nome;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public Prateleira getPrateleira() { return prateleira; }
    public void setPrateleira(Prateleira prateleira) { this.prateleira = prateleira; }
}