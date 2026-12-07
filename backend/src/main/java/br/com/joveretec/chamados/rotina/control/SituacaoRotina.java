package br.com.joveretec.chamados.rotina.control;

/** Situação da rotina na aba, na ordem dos grupos (mais urgente primeiro). */
public enum SituacaoRotina {
    /** Há um período vencido ainda pendente. */
    ATRASADA,
    /** Há períodos anteriores não realizados, à espera de conclusão com atraso ou justificativa. */
    NAO_REALIZADA,
    VENCE_HOJE,
    /** O prazo está dentro da antecedência de aviso. */
    PROXIMA,
    /** No prazo, ou período atual já concluído. */
    EM_DIA,
    PAUSADA
}
