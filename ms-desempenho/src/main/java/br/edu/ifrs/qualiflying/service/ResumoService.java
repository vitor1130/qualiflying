package br.edu.ifrs.qualiflying.service;

import br.edu.ifrs.qualiflying.dto.EvolucaoItem;
import br.edu.ifrs.qualiflying.dto.EvolucaoResponse;
import br.edu.ifrs.qualiflying.dto.ResumoResponse;
import br.edu.ifrs.qualiflying.entity.ResumoDesempenho;
import br.edu.ifrs.qualiflying.entity.SessaoTreino;
import br.edu.ifrs.qualiflying.repository.ResumoDesempenhoRepository;
import br.edu.ifrs.qualiflying.repository.SessaoTreinoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Mantem os resumos de desempenho (GERAL + mensais) e monta a evolucao mensal.
 * Os resumos sao recalculados do zero a partir das sessoes do atleta, garantindo consistencia
 * mesmo quando uma sessao muda de mes ou e removida.
 */
@ApplicationScoped
public class ResumoService {

    private static final Logger LOG = Logger.getLogger(ResumoService.class);

    @Inject
    SessaoTreinoRepository sessaoRepository;

    @Inject
    ResumoDesempenhoRepository resumoRepository;

    @Transactional
    public void recalcular(Long atletaId) {
        sessaoRepository.flush();
        List<SessaoTreino> sessoes = sessaoRepository.findByAtletaId(atletaId);

        resumoRepository.deleteByAtletaId(atletaId);
        if (sessoes.isEmpty()) {
            LOG.debugf("Resumos do atleta %d removidos (sem sessoes)", atletaId);
            return;
        }

        resumoRepository.persist(novoResumo(atletaId, ResumoDesempenho.PERIODO_GERAL, sessoes));

        Map<String, List<SessaoTreino>> porMes = sessoes.stream()
                .collect(Collectors.groupingBy(s -> CalculoDesempenho.periodoMensal(s.data),
                        TreeMap::new, Collectors.toList()));
        porMes.forEach((periodo, doMes) -> resumoRepository.persist(novoResumo(atletaId, periodo, doMes)));

        LOG.debugf("Resumos do atleta %d recalculados: %d sessoes, %d meses", atletaId, (Integer) sessoes.size(), (Integer) porMes.size());
    }

    /** Resumo GERAL do atleta; zerado se nao houver sessoes. */
    public ResumoResponse buscarResumoGeral(Long atletaId) {
        return resumoRepository.findByAtletaIdAndPeriodo(atletaId, ResumoDesempenho.PERIODO_GERAL)
                .map(ResumoResponse::from)
                .orElseGet(() -> ResumoResponse.vazio(atletaId, ResumoDesempenho.PERIODO_GERAL));
    }

    /** Resumos mensais em ordem cronologica com variacao percentual em relacao ao mes anterior. */
    public EvolucaoResponse buscarEvolucao(Long atletaId) {
        List<EvolucaoItem> itens = new ArrayList<>();
        ResumoDesempenho anterior = null;
        for (ResumoDesempenho r : resumoRepository.listarMensais(atletaId)) {
            Double variacaoPace = anterior == null ? null
                    : CalculoDesempenho.variacaoPercentual(anterior.paceMedio, r.paceMedio);
            Double variacaoDistancia = anterior == null ? null
                    : CalculoDesempenho.variacaoPercentual(anterior.distanciaTotal, r.distanciaTotal);
            itens.add(new EvolucaoItem(r.periodo, r.distanciaTotal, r.tempoTotal, r.paceMedio,
                    CalculoDesempenho.formatarPace(r.paceMedio), r.treinosRealizados, r.maiorDistancia,
                    variacaoPace, variacaoDistancia));
            anterior = r;
        }
        return new EvolucaoResponse(atletaId, itens);
    }

    private static ResumoDesempenho novoResumo(Long atletaId, String periodo, List<SessaoTreino> sessoes) {
        CalculoDesempenho.Agregado a = CalculoDesempenho.agregar(sessoes);
        ResumoDesempenho r = new ResumoDesempenho();
        r.atletaId = atletaId;
        r.periodo = periodo;
        r.distanciaTotal = a.distanciaTotal();
        r.tempoTotal = a.tempoTotal();
        r.paceMedio = a.paceMedio();
        r.treinosRealizados = a.treinosRealizados();
        r.maiorDistancia = a.maiorDistancia();
        return r;
    }
}
