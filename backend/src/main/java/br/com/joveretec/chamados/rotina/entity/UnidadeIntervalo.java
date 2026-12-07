package br.com.joveretec.chamados.rotina.entity;

import java.time.temporal.ChronoUnit;

/** Unidade da periodicidade personalizada ("a cada N dias/semanas/meses"). */
public enum UnidadeIntervalo {
    DIAS(ChronoUnit.DAYS),
    SEMANAS(ChronoUnit.WEEKS),
    MESES(ChronoUnit.MONTHS);

    private final ChronoUnit cronoUnidade;

    UnidadeIntervalo(ChronoUnit cronoUnidade) {
        this.cronoUnidade = cronoUnidade;
    }

    public ChronoUnit cronoUnidade() {
        return cronoUnidade;
    }
}
