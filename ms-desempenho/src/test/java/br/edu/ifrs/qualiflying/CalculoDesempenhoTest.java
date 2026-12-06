package br.edu.ifrs.qualiflying;

import br.edu.ifrs.qualiflying.entity.SessaoTreino;
import br.edu.ifrs.qualiflying.service.CalculoDesempenho;
import br.edu.ifrs.qualiflying.service.CalculoDesempenho.Agregado;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Testes unitarios (JUnit puro) das funcoes de calculo de desempenho. */
class CalculoDesempenhoTest {

    private static SessaoTreino sessao(double distancia, int tempo) {
        SessaoTreino s = new SessaoTreino();
        s.distancia = distancia;
        s.tempo = tempo;
        s.data = LocalDate.of(2026, 1, 1);
        return s;
    }

    // ------------------------------------------------------------ pace

    @Test
    void pace10kmEm3000sEh5_00() {
        double pace = CalculoDesempenho.calcularPace(3000, 10.0);
        assertEquals(5.0, pace);
        assertEquals("05:00", CalculoDesempenho.formatarPace(pace));
    }

    @Test
    void pace5kmEm1575sEh5_25() {
        double pace = CalculoDesempenho.calcularPace(1575, 5.0);
        assertEquals(5.25, pace);
        assertEquals("05:15", CalculoDesempenho.formatarPace(pace));
    }

    @Test
    void paceArredondaEmDuasCasasHalfUp() {
        // 307.5 s / 60 = 5.125 exatamente -> HALF_UP = 5.13 (HALF_EVEN daria 5.12)
        assertEquals(5.13, CalculoDesempenho.calcularPace(307.5, 1.0));
        // 1000 s em 3 km = 5.5555... -> 5.56
        assertEquals(5.56, CalculoDesempenho.calcularPace(1000, 3.0));
        // 3000 s em 7 km = 7.142857... -> 7.14
        assertEquals(7.14, CalculoDesempenho.calcularPace(3000, 7.0));
    }

    @Test
    void arredondarUsaHalfUp() {
        assertEquals(2.35, CalculoDesempenho.arredondar(2.345));
        assertEquals(2.34, CalculoDesempenho.arredondar(2.344));
        assertEquals(-2.35, CalculoDesempenho.arredondar(-2.345));
        assertEquals(1.0, CalculoDesempenho.arredondar(0.999));
    }

    @Test
    void paceComDistanciaZeroNulaOuNegativaOuTempoNuloEhZero() {
        assertEquals(0.0, CalculoDesempenho.calcularPace(3000, 0.0));
        assertEquals(0.0, CalculoDesempenho.calcularPace(3000, null));
        assertEquals(0.0, CalculoDesempenho.calcularPace(3000, -5.0));
        assertEquals(0.0, CalculoDesempenho.calcularPace(null, 10.0));
    }

    // ------------------------------------------------------------ formatacao

    @Test
    void formatarPace() {
        assertNull(CalculoDesempenho.formatarPace(null));
        assertEquals("00:00", CalculoDesempenho.formatarPace(0.0));
        assertEquals("04:30", CalculoDesempenho.formatarPace(4.5));
        assertEquals("05:20", CalculoDesempenho.formatarPace(5.33)); // 319.8 s -> 320 s
        assertEquals("12:06", CalculoDesempenho.formatarPace(12.1));
    }

    // ------------------------------------------------------------ agregacao

    @Test
    void agregarUsaPacePonderadoEDiferenteDaMediaSimples() {
        Agregado a = CalculoDesempenho.agregar(List.of(sessao(10.0, 3000), sessao(2.0, 840)));

        assertEquals(12.0, a.distanciaTotal());
        assertEquals(3840L, a.tempoTotal());
        assertEquals(5.33, a.paceMedio()); // (3840/60)/12 = 5.333...
        assertEquals(2, a.treinosRealizados());
        assertEquals(10.0, a.maiorDistancia());

        double mediaSimples = (CalculoDesempenho.calcularPace(3000, 10.0) + CalculoDesempenho.calcularPace(840, 2.0)) / 2;
        assertEquals(6.0, mediaSimples);
        assertNotEquals(mediaSimples, a.paceMedio());
    }

    @Test
    void agregarArredondaDistanciaTotal() {
        Agregado a = CalculoDesempenho.agregar(List.of(sessao(0.1, 60), sessao(0.2, 60)));
        assertEquals(0.3, a.distanciaTotal()); // 0.1 + 0.2 = 0.30000000000000004
        assertEquals(120L, a.tempoTotal());
        assertEquals(6.67, a.paceMedio()); // 2 min / 0.3 km
        assertEquals(0.2, a.maiorDistancia());
    }

    @Test
    void agregarListaVaziaOuNulaRetornaZeros() {
        for (Agregado a : new Agregado[]{CalculoDesempenho.agregar(List.of()), CalculoDesempenho.agregar(null)}) {
            assertEquals(0.0, a.distanciaTotal());
            assertEquals(0L, a.tempoTotal());
            assertEquals(0.0, a.paceMedio());
            assertEquals(0, a.treinosRealizados());
            assertEquals(0.0, a.maiorDistancia());
        }
    }

    @Test
    void agregarIgnoraElementosNulos() {
        Agregado a = CalculoDesempenho.agregar(Arrays.asList(sessao(5.0, 1575), null));
        assertEquals(1, a.treinosRealizados());
        assertEquals(5.25, a.paceMedio());
    }

    // ------------------------------------------------------------ variacao

    @Test
    void variacaoPercentual() {
        assertEquals(-10.0, CalculoDesempenho.variacaoPercentual(5.0, 4.5));
        assertEquals(50.0, CalculoDesempenho.variacaoPercentual(10.0, 15.0));
        assertEquals(33.33, CalculoDesempenho.variacaoPercentual(3.0, 4.0));
        assertEquals(-11.42, CalculoDesempenho.variacaoPercentual(5.08, 4.5));
        assertEquals(0.0, CalculoDesempenho.variacaoPercentual(5.0, 5.0));
    }

    @Test
    void variacaoPercentualNulaQuandoAnteriorNuloOuZero() {
        assertNull(CalculoDesempenho.variacaoPercentual(null, 5.0));
        assertNull(CalculoDesempenho.variacaoPercentual(0.0, 5.0));
        assertNull(CalculoDesempenho.variacaoPercentual(5.0, null));
    }

    // ------------------------------------------------------------ periodo

    @Test
    void periodoMensal() {
        assertEquals("2026-03", CalculoDesempenho.periodoMensal(LocalDate.of(2026, 3, 15)));
        assertEquals("2026-12", CalculoDesempenho.periodoMensal(LocalDate.of(2026, 12, 31)));
        assertThrows(NullPointerException.class, () -> CalculoDesempenho.periodoMensal(null));
    }
}
