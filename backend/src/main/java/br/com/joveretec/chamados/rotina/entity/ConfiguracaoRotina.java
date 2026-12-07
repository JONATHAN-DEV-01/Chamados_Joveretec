package br.com.joveretec.chamados.rotina.entity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/** Dados editáveis da rotina: a regra de recorrência e a antecedência do aviso. */
public record ConfiguracaoRotina(
        Periodicidade periodicidade,
        int intervalo,
        UnidadeIntervalo unidade,
        Set<DayOfWeek> diasDaSemana,
        Integer diaDoMes,
        boolean ultimoDiaDoMes,
        boolean diaUtil,
        LocalDate dataInicio,
        LocalDate dataFim,
        int diasAvisoAntecedencia) {
}
