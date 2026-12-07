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

    /** Só os pontuais: as rotinas ficam sempre "Aberto" e distorceriam os gráficos do Dashboard. */
    public static FiltroChamados pontuaisDoProjetoEResponsavel(Long projetoId, Long responsavelId) {
        return new FiltroChamados(projetoId, responsavelId, false, Set.of(), Set.of(), null, TipoChamado.PONTUAL);
    }
}
