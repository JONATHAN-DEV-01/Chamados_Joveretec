package br.com.joveretec.chamados.chamado.control;

import br.com.joveretec.chamados.chamado.entity.Urgencia;
import br.com.joveretec.chamados.rotina.entity.ConfiguracaoRotina;

import java.util.Set;

/**
 * Dados para abrir um chamado. {@code responsavelIds} e {@code anexoIds} podem ser vazios;
 * {@code posicao} é opcional. {@code anexoIds} são rascunhos enviados pelo autor enquanto escrevia.
 * Com {@code rotina} preenchida, o chamado nasce como rotina (fora da fila; {@code posicao} é ignorada).
 */
public record NovoChamado(Long projetoId, String titulo, String descricao, Urgencia urgencia,
                          Set<Long> responsavelIds, Integer posicao, Set<Long> anexoIds, ConfiguracaoRotina rotina) {

    public boolean isRotina() {
        return rotina != null;
    }
}
