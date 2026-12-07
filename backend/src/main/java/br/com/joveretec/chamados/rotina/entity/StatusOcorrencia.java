package br.com.joveretec.chamados.rotina.entity;

public enum StatusOcorrencia {
    PENDENTE,
    CONCLUIDA,
    CONCLUIDA_COM_ATRASO,
    /** Período pulado, com justificativa (ex.: feriado). */
    NAO_APLICAVEL,
    /** O prazo seguinte passou sem conclusão; continua sinalizada até ser concluída ou justificada. */
    NAO_REALIZADA;

    public boolean concluida() {
        return this == CONCLUIDA || this == CONCLUIDA_COM_ATRASO;
    }

    /** Ainda espera uma ação (concluir ou pular). */
    public boolean emAberto() {
        return this == PENDENTE || this == NAO_REALIZADA;
    }
}
