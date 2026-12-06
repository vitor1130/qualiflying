package br.edu.ifrs.qualiflying.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "treinador")
public class Treinador extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 120)
    public String nome;

    @Column(nullable = false, unique = true, length = 150)
    public String email;

    /** Hash BCrypt da senha (nunca a senha em texto puro). */
    @Column(nullable = false, length = 100)
    public String senha;

    @Column(length = 120)
    public String especialidade;
}
