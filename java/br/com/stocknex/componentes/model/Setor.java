package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Setor do almoxarifado (ex.: Setor A). É o nível mais alto da localização estruturada.
@Entity
@Table(name = "setores")
public class Setor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o nome do setor.")
    @Size(max = 60, message = "O nome do setor deve ter no máximo 60 caracteres.")
    @Column(nullable = false, unique = true, length = 60)
    private String nome;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
}