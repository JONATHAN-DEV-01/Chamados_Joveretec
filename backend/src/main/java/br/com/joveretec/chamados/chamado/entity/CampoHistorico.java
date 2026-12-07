package br.com.joveretec.chamados.chamado.entity;

public enum CampoHistorico {
    CRIACAO,
    TITULO,
    DESCRICAO,
    URGENCIA,
    STATUS,
    /** Responsável único (antes da V4); continua no histórico antigo. */
    RESPONSAVEL,
    RESPONSAVEL_ADICIONADO,
    RESPONSAVEL_REMOVIDO,
    POSICAO,
    ANEXO_ADICIONADO,
    ANEXO_REMOVIDO,
    /* Rotinas: configuração (valores em texto legível) e ocorrências (valor = data do prazo). */
    ROTINA_CRIADA,
    ROTINA_CONVERTIDA,
    ROTINA_PERIODICIDADE,
    ROTINA_ANTECEDENCIA,
    ROTINA_PAUSADA,
    ROTINA_RETOMADA,
    ROTINA_ENCERRADA,
    /** Pelo sistema, quando a data de fim chegou e o último período foi resolvido (sem usuário). */
    ROTINA_ENCERRADA_AUTO,
    ROTINA_REATIVADA,
    OCORRENCIA_CONCLUIDA,
    OCORRENCIA_REABERTA,
    OCORRENCIA_PULADA
}
