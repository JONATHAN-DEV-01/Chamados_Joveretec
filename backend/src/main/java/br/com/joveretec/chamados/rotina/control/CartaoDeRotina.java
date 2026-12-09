package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.rotina.entity.Rotina;
import br.com.joveretec.chamados.rotina.entity.RotinaOcorrencia;
import br.com.joveretec.chamados.rotina.entity.StatusOcorrencia;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Estado da rotina para o card da aba: situação, ocorrência a resolver, progresso do período e
 * aderência.
 *
 * @param acao            ocorrência do botão "Marcar como feita": a vencida pendente ou a do período atual
 * @param diasParaPrazo   dias até o prazo da {@code acao} (negativo = atrasada há N dias)
 * @param progresso       0–100: quanto do período da {@code acao} já passou (100 se vencida ou já feita)
 * @param proximoPrazo    prazo do período atual ou, se ele já foi feito, do seguinte
 */
public record CartaoDeRotina(SituacaoRotina situacao, RotinaOcorrencia acao, Integer diasParaPrazo,
                             long naoRealizadas, RotinaOcorrencia ultimaConclusao, int progresso,
                             Aderencia aderencia, LocalDate proximoPrazo) {

    /** Quantas ocorrências recentes bastam para o cartão (8 da trilha + o período atual). */
    public static final int OCORRENCIAS_RECENTES = Aderencia.TAMANHO + 1;

    /** @param recentes as últimas ocorrências, da mais recente para a mais antiga */
    public static CartaoDeRotina calcular(Rotina rotina, List<RotinaOcorrencia> recentes, long naoRealizadas,
                                          LocalDate hoje) {
        RotinaOcorrencia atrasada = null;
        RotinaOcorrencia atual = null;
        RotinaOcorrencia ultimaConclusao = null;
        for (RotinaOcorrencia o : recentes) {
            if (o.getStatus() == StatusOcorrencia.PENDENTE) {
                if (o.getPrazo().isBefore(hoje)) {
                    atrasada = atrasada == null ? o : atrasada;
                } else {
                    atual = o;
                }
            } else if (ultimaConclusao == null && o.getStatus().concluida()) {
                ultimaConclusao = o;
            }
        }
        RotinaOcorrencia acao = atrasada != null ? atrasada : atual;
        Integer dias = acao == null ? null : (int) ChronoUnit.DAYS.between(hoje, acao.getPrazo());

        SituacaoRotina situacao;
        if (!rotina.isAtiva()) {
            situacao = SituacaoRotina.PAUSADA;
        } else if (atrasada != null) {
            situacao = SituacaoRotina.ATRASADA;
        } else if (naoRealizadas > 0) {
            situacao = SituacaoRotina.NAO_REALIZADA;
        } else if (atual != null && dias == 0) {
            situacao = SituacaoRotina.VENCE_HOJE;
        } else if (atual != null && dias <= rotina.getDiasAvisoAntecedencia()) {
            situacao = SituacaoRotina.PROXIMA;
        } else {
            situacao = SituacaoRotina.EM_DIA;
        }

        List<Aderencia.Item> itens = recentes.stream().map(o -> new Aderencia.Item(o.getPrazo(), o.getStatus())).toList();
        int progresso = recentes.isEmpty() ? 0 : progresso(acao, hoje); // sem períodos: ainda não começou
        return new CartaoDeRotina(situacao, acao, dias, naoRealizadas, ultimaConclusao, progresso,
                Aderencia.calcular(itens, hoje), proximoPrazo(rotina, atual, recentes, hoje));
    }

    private static int progresso(RotinaOcorrencia acao, LocalDate hoje) {
        if (acao == null || acao.getPrazo().isBefore(hoje)) {
            return 100;
        }
        long total = ChronoUnit.DAYS.between(acao.getPeriodoInicio(), acao.getPrazo()) + 1;
        long decorrido = Math.max(0, ChronoUnit.DAYS.between(acao.getPeriodoInicio(), hoje) + 1);
        return (int) Math.min(100, Math.round(100.0 * decorrido / total));
    }

    private static LocalDate proximoPrazo(Rotina rotina, RotinaOcorrencia atual, List<RotinaOcorrencia> recentes,
                                          LocalDate hoje) {
        if (atual != null) {
            return atual.getPrazo();
        }
        if (!rotina.isAtiva()) {
            return null;
        }
        LocalDate de = recentes.isEmpty() || recentes.getFirst().getPrazo().isBefore(hoje)
                ? hoje : recentes.getFirst().getPrazo().plusDays(1);
        if (de.isBefore(rotina.getGerarAPartirDe())) {
            de = rotina.getGerarAPartirDe();
        }
        return RegraDeRecorrencia.de(rotina.configuracao()).proximos(de, 1).stream().findFirst().orElse(null);
    }
}
