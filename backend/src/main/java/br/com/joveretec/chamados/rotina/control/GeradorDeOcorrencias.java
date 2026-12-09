package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.chamado.entity.StatusChamado;
import br.com.joveretec.chamados.rotina.entity.Rotina;
import br.com.joveretec.chamados.rotina.entity.RotinaOcorrenciaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.Iterator;

/**
 * Materializa as ocorrências da rotina até o período atual (inclusive; nenhuma antes da data de
 * início) e marca como não
 * realizadas as pendentes cujo prazo seguinte já passou. Idempotente: pode rodar quantas vezes
 * for preciso (consulta, job diário, catch-up), em paralelo, sem duplicar períodos.
 */
@ApplicationScoped
public class GeradorDeOcorrencias {

    /** Limite de segurança por execução (ex.: rotina diária depois de anos sem sincronizar). */
    static final int MAXIMO_POR_EXECUCAO = 1000;

    private final RotinaOcorrenciaRepository ocorrencias;

    public GeradorDeOcorrencias(RotinaOcorrenciaRepository ocorrencias) {
        this.ocorrencias = ocorrencias;
    }

    /** @return quantas ocorrências foram criadas agora */
    @Transactional
    public int sincronizar(Rotina rotina, LocalDate hoje) {
        int criadas = 0;
        if (rotina.isAtiva() && rotina.getChamado().getStatus() != StatusChamado.CONCLUIDO
                && !rotina.getChamado().isExcluido()) {
            criadas = gerar(rotina, hoje);
        }
        ocorrencias.marcarNaoRealizadas(rotina.getId(), hoje);
        return criadas;
    }

    private int gerar(Rotina rotina, LocalDate hoje) {
        LocalDate inicio = rotina.getGerarAPartirDe();
        LocalDate ultimo = ocorrencias.ultimoPrazo(rotina.getId()).orElse(null);
        if (ultimo != null && !ultimo.isBefore(inicio)) {
            if (!ultimo.isBefore(hoje)) {
                return 0; // o período atual já existe
            }
            inicio = ultimo.plusDays(1);
        }
        int criadas = 0;
        LocalDate periodoInicio = inicio;
        Iterator<LocalDate> prazos = RegraDeRecorrencia.de(rotina.configuracao()).prazosAPartirDe(inicio).iterator();
        for (int i = 0; i < MAXIMO_POR_EXECUCAO && prazos.hasNext(); i++) {
            if (periodoInicio.isAfter(hoje)) {
                break; // a rotina ainda não começou: nada a cobrar antes da data de início
            }
            LocalDate prazo = prazos.next();
            if (ocorrencias.inserirSeNaoExistir(rotina.getId(), periodoInicio, prazo)) {
                criadas++;
            }
            if (!prazo.isBefore(hoje)) {
                break; // criou o período atual (prazo hoje ou adiante); os seguintes ficam para depois
            }
            periodoInicio = prazo.plusDays(1);
        }
        return criadas;
    }

    /**
     * Depois de editar a periodicidade: remove as pendentes que ainda não venceram e gera de novo
     * pela regra nova. Concluídas, puladas e vencidas ficam como estão (o passado não muda).
     */
    @Transactional
    public void recalcularPendentesFuturas(Rotina rotina, LocalDate hoje) {
        ocorrencias.removerPendentesAPartirDe(rotina.getId(), hoje);
        sincronizar(rotina, hoje);
    }
}
