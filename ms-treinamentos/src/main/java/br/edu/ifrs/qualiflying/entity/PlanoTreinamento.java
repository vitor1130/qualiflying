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

/**
 * Plano de treinamento de um atleta. Referencia atleta, treinador (ms-atletas) e prova
 * apenas por IDs logicos, sem relacionamentos JPA.
 */
@Entity
@Table(name = "plano_treinamento")
public class PlanoTreinamento extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    /** ID logico do atleta (ms-atletas). */
    @Column(nullable = false)
    public Long atletaId;

    /** ID logico do treinador (ms-atletas), extraido do JWT. */
    @Column(nullable = false)
    public Long treinadorId;

    /** ID logico da prova-alvo (opcional). */
    public Long provaId;

    @Column(nullable = false, length = 120)
    public String nome;

    @Column(length = 255)
    public String objetivo;

    @Column(nullable = false)
    public LocalDate dataInicio;

    @Column(nullable = false)
    public LocalDate dataFim;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public StatusPlano status = StatusPlano.ATIVO;
}
