package br.com.joveretec.chamados.rotina.entity;

import java.time.temporal.ChronoUnit;

/** Periodicidades da rotina. A PERSONALIZADA usa o intervalo e a unidade informados. */
public enum Periodicidade {
    DIARIA(ChronoUnit.DAYS, 1),
    SEMANAL(ChronoUnit.WEEKS, 1),
    QUINZENAL(ChronoUnit.WEEKS, 2),
    MENSAL(ChronoUnit.MONTHS, 1),
    BIMESTRAL(ChronoUnit.MONTHS, 2),
    TRIMESTRAL(ChronoUnit.MONTHS, 3),
    SEMESTRAL(ChronoUnit.MONTHS, 6),
    ANUAL(ChronoUnit.MONTHS, 12),
    PERSONALIZADA(null, 0);

    private final ChronoUnit unidade;
    private final int passo;

    Periodicidade(ChronoUnit unidade, int passo) {
        this.unidade = unidade;
        this.passo = passo;
    }

    /** Unidade fixa da periodicidade ({@code null} na personalizada). */
    public ChronoUnit unidade() {
        return unidade;
    }

    /** Quantas unidades separam dois períodos (0 na personalizada). */
    public int passo() {
        return passo;
    }
}
