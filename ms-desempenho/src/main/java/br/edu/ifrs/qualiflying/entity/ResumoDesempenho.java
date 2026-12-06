package br.edu.ifrs.qualiflying.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Indicadores consolidados de desempenho de um atleta em um periodo:
 * {@code "GERAL"} (todas as sessoes) ou um mes no formato {@code "yyyy-MM"}.
 */
@Entity
@Table(name = "resumo_desempenho",
        uniqueConstraints = @UniqueConstraint(name = "uk_resumo_atleta_periodo", columnNames = {"atletaId", "periodo"}))
public class ResumoDesempenho extends PanacheEntityBase {

    public static final String PERIODO_GERAL = "GERAL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long atletaId;

    @Column(nullable = false, length = 7)
    public String periodo;

    /** Soma das distancias em km. */
    @Column(nullable = false)
    public Double distanciaTotal;

    /** Soma dos tempos em segundos. */
    @Column(nullable = false)
    public Long tempoTotal;

    /** Pace medio ponderado (tempoTotal / distanciaTotal) em min/km. */
    @Column(nullable = false)
    public Double paceMedio;

    @Column(nullable = false)
    public Integer treinosRealizados;

    /** Maior distancia de uma unica sessao no periodo, em km. */
    @Column(nullable = false)
    public Double maiorDistancia;
}
