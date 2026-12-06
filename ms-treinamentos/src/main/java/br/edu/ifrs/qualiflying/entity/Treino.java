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

/** Treino prescrito dentro de um plano (referenciado apenas pelo ID logico {@code planoId}). */
@Entity
@Table(name = "treino")
public class Treino extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long planoId;

    @Column(nullable = false)
    public LocalDate data;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public TipoTreino tipo;

    /** Distancia em quilometros. */
    public Double distancia;

    /** Duracao em minutos. */
    public Integer duracao;

    /** Pace alvo no formato mm:ss (por km). */
    @Column(length = 5)
    public String paceAlvo;

    @Column(length = 500)
    public String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public StatusTreino status = StatusTreino.PLANEJADO;
}
