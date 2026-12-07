package br.com.joveretec.chamados.chamado.entity;

import java.util.Set;

/** {@code tipo} nulo = pontuais e rotinas. */
public record FiltroChamados(
        Long projetoId,
        Long responsavelId,
        boolean semResponsavel,
        Set<StatusChamado> status,
        Set<Urgencia> urgencias,
        String busca,
        TipoChamado tipo) {

    public static FiltroChamados doProjetoEResponsavel(Long projetoId, Long responsavelId) {
        return new FiltroChamados(projetoId, responsavelId, false, Set.of(), Set.of(), null, null);
    }
}
