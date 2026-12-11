package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Fornecedor de componentes (quem vende)
@Entity
@Table(name = "fornecedores")
public class Fornecedor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o nome do fornecedor.")
    @Size(max = 120, message = "O nome do fornecedor deve ter no máximo 120 caracteres.")
    @Column(nullable = false, unique = true, length = 120)
    private String nome;

    @Size(max = 120, message = "O contato deve ter no máximo 120 caracteres.")
    @Column(length = 120)
    private String contato;   // telefone ou e-mail (opcional)

    @Size(max = 255, message = "O site deve ter no máximo 255 caracteres.")
    private String site;      // opcional

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getContato() { return contato; }
    public void setContato(String contato) { this.contato = contato; }
    public String getSite() { return site; }
    public void setSite(String site) { this.site = site; }
}
