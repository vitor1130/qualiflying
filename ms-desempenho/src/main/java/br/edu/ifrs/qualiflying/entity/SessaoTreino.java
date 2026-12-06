package br.edu.ifrs.qualiflying.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Sessao de treino efetivamente realizada por um atleta. Referencia o atleta (ms-atletas)
 * e o treino prescrito (ms-treinamentos) apenas pelos IDs logicos {@code atletaId} e {@code treinoId}.
 */
@Entity
@Table(name = "sessao_treino", indexes = @Index(name = "idx_sessao_atleta", columnList = "atletaId"))
public class SessaoTreino extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long atletaId;

    @Column(nullable = false)
    public Long treinoId;

    @Column(nullable = false)
    public LocalDate data;

    /** Distancia percorrida em quilometros. */
    @Column(nullable = false)
    public Double distancia;

    /** Tempo total da sessao em segundos. */
    @Column(nullable = false)
    public Integer tempo;

    /** Pace medio em min/km (2 casas), calculado a partir de tempo e distancia. */
    @Column(nullable = false)
    public Double paceMedio;

    /** Frequencia cardiaca media (bpm). */
    public Integer frequenciaCardiaca;

    public Integer calorias;

    /** Percepcao subjetiva de esforco (escala 1 a 10). */
    public Integer percepcaoEsforco;

    @Column(length = 500)
    public String observacoes;
}
