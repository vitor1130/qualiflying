package br.edu.ifrs.qualiflying.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "atleta")
public class Atleta extends PanacheEntityBase {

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

    public LocalDate dataNascimento;

    public Double peso;

    public Double altura;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    public NivelAtleta nivel;

    @Column(length = 255)
    public String objetivo;
}
