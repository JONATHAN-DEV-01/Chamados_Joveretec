package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.rotina.entity.StatusOcorrencia;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Trilha dos últimos períodos encerrados e o percentual de cumprimento.
 *
 * <p>Entram na trilha as ocorrências já resolvidas (concluídas ou puladas) e as que já venceram
 * sem conclusão; o período atual em aberto, ainda no prazo, fica de fora. O percentual é
 * concluídas (no prazo ou com atraso) ÷ (total − puladas): pendente vencida e não realizada
 * contam como falha; pulada não conta.
 *
 * @param trilha     do mais antigo para o mais recente (no máximo {@link #TAMANHO})
 * @param percentual 0 a 100, ou {@code null} sem período avaliável
 */
public record Aderencia(List<StatusOcorrencia> trilha, Integer percentual) {

    public static final int TAMANHO = 8;

    public record Item(LocalDate prazo, StatusOcorrencia status) {
    }

    /** @param maisRecentesPrimeiro ocorrências ordenadas por prazo decrescente */
    public static Aderencia calcular(List<Item> maisRecentesPrimeiro, LocalDate hoje) {
        List<StatusOcorrencia> trilha = new ArrayList<>();
        for (Item item : maisRecentesPrimeiro) {
            if (trilha.size() == TAMANHO) {
                break;
            }
            boolean aindaNoPrazo = item.status() == StatusOcorrencia.PENDENTE && !item.prazo().isBefore(hoje);
            if (!aindaNoPrazo) {
                trilha.add(item.status());
            }
        }
        Collections.reverse(trilha);
        long puladas = trilha.stream().filter(s -> s == StatusOcorrencia.NAO_APLICAVEL).count();
        long concluidas = trilha.stream().filter(StatusOcorrencia::concluida).count();
        long avaliaveis = trilha.size() - puladas;
        Integer percentual = avaliaveis == 0 ? null : (int) Math.round(100.0 * concluidas / avaliaveis);
        return new Aderencia(List.copyOf(trilha), percentual);
    }
}
