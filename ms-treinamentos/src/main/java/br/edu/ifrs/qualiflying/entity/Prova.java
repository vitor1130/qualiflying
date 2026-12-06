package br.edu.ifrs.qualiflying.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "prova")
public class Prova extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 120)
    public String nome;

    @Column(nullable = false)
    public LocalDate data;

    /** Distancia em quilometros. */
    @Column(nullable = false)
    public Double distancia;

    @Column(length = 150)
    public String local;

    @Column(length = 255)
    public String objetivo;
}
