package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.entity.SessaoTreino;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * Funcoes puras (sem estado e sem acesso a banco) para os calculos de desempenho.
 * Unidades: distancia em km, tempo em segundos, pace em min/km.
 */
public final class CalculoDesempenho {

    private static final DateTimeFormatter FORMATO_MES = DateTimeFormatter.ofPattern("yyyy-MM");

    private CalculoDesempenho() {
    }

    /** Indicadores agregados de um conjunto de sessoes. */
    public record Agregado(double distanciaTotal, long tempoTotal, double paceMedio,
                           int treinosRealizados, double maiorDistancia) {
    }

    /**
     * Pace medio em min/km, arredondado em 2 casas: {@code (tempoSegundos / 60) / distanciaKm}.
     * Retorna 0.0 quando a distancia e nula ou nao positiva, ou o tempo e nulo.
     */
    public static double calcularPace(Number tempoSegundos, Double distanciaKm) {
        if (tempoSegundos == null || distanciaKm == null || distanciaKm <= 0) {
            return 0.0;
        }
        return arredondar((tempoSegundos.doubleValue() / 60.0) / distanciaKm);
    }

    /**
     * Formata um pace decimal (min/km) como {@code "mm:ss"}. Ex.: 5.25 -> "05:15".
     * Retorna {@code null} para pace nulo.
     */
    public static String formatarPace(Double paceMinPorKm) {
        if (paceMinPorKm == null) {
            return null;
        }
        long totalSegundos = Math.round(paceMinPorKm * 60.0);
        return String.format("%02d:%02d", totalSegundos / 60, totalSegundos % 60);
    }

    /**
     * Agrega as sessoes: distancia total, tempo total, pace medio ponderado
     * ({@code tempoTotal / distanciaTotal}, nao a media simples dos paces), quantidade e maior distancia.
     */
    public static Agregado agregar(List<SessaoTreino> sessoes) {
        double distanciaTotal = 0.0;
        long tempoTotal = 0L;
        double maiorDistancia = 0.0;
        int quantidade = 0;
        if (sessoes != null) {
            for (SessaoTreino s : sessoes) {
                if (s == null) {
                    continue;
                }
                double distancia = s.distancia != null ? s.distancia : 0.0;
                distanciaTotal += distancia;
                tempoTotal += s.tempo != null ? s.tempo : 0;
                maiorDistancia = Math.max(maiorDistancia, distancia);
                quantidade++;
            }
        }
        double distanciaArredondada = arredondar(distanciaTotal);
        return new Agregado(distanciaArredondada, tempoTotal, calcularPace(tempoTotal, distanciaTotal),
                quantidade, arredondar(maiorDistancia));
    }

    /**
     * Variacao percentual de {@code anterior} para {@code atual}, em 2 casas.
     * Retorna {@code null} se algum valor for nulo ou se {@code anterior} for zero.
     */
    public static Double variacaoPercentual(Double anterior, Double atual) {
        if (anterior == null || atual == null || anterior == 0.0) {
            return null;
        }
        return arredondar((atual - anterior) / anterior * 100.0);
    }

    /** Periodo mensal no formato {@code "yyyy-MM"}. */
    public static String periodoMensal(LocalDate data) {
        return Objects.requireNonNull(data, "data").format(FORMATO_MES);
    }

    /** Arredonda para 2 casas decimais (HALF_UP). */
    public static double arredondar(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
