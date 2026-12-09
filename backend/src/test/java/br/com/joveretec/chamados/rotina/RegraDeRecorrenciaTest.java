package br.com.joveretec.chamados.rotina;

import br.com.joveretec.chamados.comum.erro.ExcecaoDeNegocio;
import br.com.joveretec.chamados.rotina.control.DiasUteis;
import br.com.joveretec.chamados.rotina.control.RegraDeRecorrencia;
import br.com.joveretec.chamados.rotina.entity.Periodicidade;
import br.com.joveretec.chamados.rotina.entity.UnidadeIntervalo;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cálculo puro dos prazos das rotinas (sem banco). 07/12/2026 é uma segunda-feira. */
class RegraDeRecorrenciaTest {

    private static LocalDate d(String iso) {
        return LocalDate.parse(iso);
    }

    private static List<LocalDate> datas(String... isos) {
        return java.util.Arrays.stream(isos).map(LocalDate::parse).toList();
    }

    private static RegraDeRecorrencia regra(Periodicidade p, String inicio) {
        return new RegraDeRecorrencia(p, 1, null, Set.of(), null, false, false, d(inicio), null);
    }

    private static RegraDeRecorrencia mensal(Periodicidade p, Integer dia, boolean ultimo, boolean util, String inicio) {
        return new RegraDeRecorrencia(p, 1, null, Set.of(), dia, ultimo, util, d(inicio), null);
    }

    private static RegraDeRecorrencia semanal(Periodicidade p, Set<DayOfWeek> dias, String inicio) {
        return new RegraDeRecorrencia(p, 1, null, dias, null, false, false, d(inicio), null);
    }

    private static RegraDeRecorrencia personalizada(int n, UnidadeIntervalo unidade, Set<DayOfWeek> dias, String inicio) {
        return new RegraDeRecorrencia(Periodicidade.PERSONALIZADA, n, unidade, dias, null, false, false, d(inicio), null);
    }

    @Test
    void diaria() {
        assertEquals(datas("2026-12-30", "2026-12-31", "2027-01-01"),
                regra(Periodicidade.DIARIA, "2026-12-01").proximos(d("2026-12-30"), 3));
    }

    @Test
    void personalizadaACadaTresDiasMantemOPassoAPartirDoInicio() {
        RegraDeRecorrencia r = personalizada(3, UnidadeIntervalo.DIAS, Set.of(), "2026-12-01");
        assertEquals(datas("2026-12-01", "2026-12-04", "2026-12-07"), r.proximos(d("2026-11-01"), 3));
        // A partir de um dia no meio do passo, pula para o próximo da sequência.
        assertEquals(datas("2026-12-07", "2026-12-10"), r.proximos(d("2026-12-05"), 2));
    }

    @Test
    void semanalSegundaEQuarta() {
        RegraDeRecorrencia r = semanal(Periodicidade.SEMANAL, Set.of(MONDAY, WEDNESDAY), "2026-12-08");
        // Começa na terça: a primeira é a quarta da mesma semana.
        assertEquals(datas("2026-12-09", "2026-12-14", "2026-12-16", "2026-12-21"), r.proximos(d("2026-12-01"), 4));
    }

    @Test
    void semanalAtravessaAViradaDoAno() {
        RegraDeRecorrencia r = semanal(Periodicidade.SEMANAL, Set.of(FRIDAY), "2026-12-01");
        assertEquals(datas("2026-12-25", "2027-01-01", "2027-01-08"), r.proximos(d("2026-12-24"), 3));
    }

    @Test
    void quinzenalSemDiaMarcadoUsaODiaDaSemanaDoInicio() {
        RegraDeRecorrencia r = regra(Periodicidade.QUINZENAL, "2026-12-07"); // segunda
        assertEquals(datas("2026-12-07", "2026-12-21", "2027-01-04"), r.proximos(d("2026-12-07"), 3));
        assertEquals(datas("2026-12-21"), r.proximos(d("2026-12-08"), 1));
    }

    @Test
    void personalizadaACadaTresSemanasNosDiasMarcados() {
        RegraDeRecorrencia r = personalizada(3, UnidadeIntervalo.SEMANAS, Set.of(MONDAY, FRIDAY), "2026-12-09");
        // Semana do início (07–13/12): só a sexta (a segunda é antes do início). Depois, 3 semanas.
        assertEquals(datas("2026-12-11", "2026-12-28", "2027-01-01", "2027-01-18"), r.proximos(d("2026-12-01"), 4));
    }

    @Test
    void mensalDia31ViraOUltimoDiaNosMesesCurtos() {
        RegraDeRecorrencia r = mensal(Periodicidade.MENSAL, 31, false, false, "2027-01-10");
        assertEquals(datas("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30"), r.proximos(d("2027-01-10"), 4));
    }

    @Test
    void fevereiroEmAnoBissexto() {
        RegraDeRecorrencia r = mensal(Periodicidade.MENSAL, 30, false, false, "2028-01-01");
        assertEquals(datas("2028-01-30", "2028-02-29", "2028-03-30"), r.proximos(d("2028-01-01"), 3));
    }

    @Test
    void ultimoDiaDoMes() {
        RegraDeRecorrencia r = mensal(Periodicidade.MENSAL, null, true, false, "2027-12-15");
        assertEquals(datas("2027-12-31", "2028-01-31", "2028-02-29", "2028-03-31"), r.proximos(d("2027-12-15"), 4));
    }

    @Test
    void mensalSemDiaInformadoUsaODiaDoInicio() {
        assertEquals(datas("2026-12-15", "2027-01-15"),
                mensal(Periodicidade.MENSAL, null, false, false, "2026-12-15").proximos(d("2026-12-01"), 2));
    }

    @Test
    void primeiroDiaUtilPulaFimDeSemanaEFeriado() {
        // 01/01/2027 é feriado (sexta) e 02-03/01 fim de semana: 1º dia útil de janeiro é 04/01.
        // 01/05/2027 é sábado (e feriado): 1º dia útil de maio é 03/05. Nunca cai no mês anterior.
        RegraDeRecorrencia r = mensal(Periodicidade.MENSAL, 1, false, true, "2026-12-09");
        assertEquals(datas("2027-01-04", "2027-02-01", "2027-03-01", "2027-04-01", "2027-05-03"),
                r.proximos(d("2026-12-09"), 5));
    }

    @Test
    void enesimoDiaUtilEUltimoDiaUtil() {
        // Abril/2026: 01 (qua), 02 (qui), 03 é Sexta-feira Santa, 06, 07, 08: o 5º dia útil é 08/04.
        assertEquals(d("2026-04-08"), mensal(Periodicidade.MENSAL, 5, false, true, "2026-04-01")
                .proximos(d("2026-04-01"), 1).get(0));
        // Mais dias úteis do que o mês tem: vale o último dia útil (fevereiro/2027 tem 20).
        assertEquals(d("2027-02-26"), mensal(Periodicidade.MENSAL, 25, false, true, "2027-02-01")
                .proximos(d("2027-02-01"), 1).get(0));
        // Último dia útil: 31/05/2026 é domingo; 31/12/2027 é sexta.
        RegraDeRecorrencia ultimo = mensal(Periodicidade.MENSAL, null, true, true, "2026-04-01");
        assertEquals(datas("2026-04-30", "2026-05-29"), ultimo.proximos(d("2026-04-01"), 2));
        for (LocalDate data : ultimo.proximos(d("2026-04-01"), 24)) {
            assertTrue(DiasUteis.ehUtil(data), "não é dia útil: " + data);
        }
    }

    @Test
    void anualEmDiaUtilVaiParaODiaUtilSeguinte() {
        // 25/12 é feriado; 26-27/12/2027 fim de semana: vai para 27/12/2027 (segunda).
        RegraDeRecorrencia r = mensal(Periodicidade.ANUAL, 25, false, true, "2026-12-01");
        assertEquals(datas("2026-12-28", "2027-12-27"), r.proximos(d("2026-12-01"), 2));
    }

    @Test
    void feriadosNacionais() {
        assertEquals(d("2027-03-28"), DiasUteis.pascoa(2027));
        assertEquals(d("2026-04-05"), DiasUteis.pascoa(2026));
        assertTrue(DiasUteis.ehFeriado(d("2027-03-26")), "Sexta-feira Santa");
        assertTrue(DiasUteis.ehFeriado(d("2026-11-20")), "Consciência Negra");
        assertTrue(!DiasUteis.ehUtil(d("2027-01-01")));
        assertTrue(DiasUteis.ehUtil(d("2027-01-04")));
    }

    @Test
    void bimestralTrimestralSemestralEAnualContamAPartirDoMesDoInicio() {
        assertEquals(datas("2026-11-10", "2027-01-10", "2027-03-10"),
                mensal(Periodicidade.BIMESTRAL, 10, false, false, "2026-11-01").proximos(d("2026-11-01"), 3));
        assertEquals(datas("2027-02-10", "2027-05-10"),
                mensal(Periodicidade.TRIMESTRAL, 10, false, false, "2026-11-01").proximos(d("2026-12-01"), 2));
        assertEquals(datas("2027-05-10", "2027-11-10"),
                mensal(Periodicidade.SEMESTRAL, 10, false, false, "2026-11-01").proximos(d("2026-12-01"), 2));
        assertEquals(datas("2027-11-10", "2028-11-10"),
                mensal(Periodicidade.ANUAL, 10, false, false, "2026-11-01").proximos(d("2026-12-01"), 2));
    }

    @Test
    void anualEm29DeFevereiroVira28NosAnosComuns() {
        RegraDeRecorrencia r = mensal(Periodicidade.ANUAL, null, false, false, "2028-02-29");
        assertEquals(datas("2028-02-29", "2029-02-28", "2030-02-28", "2031-02-28", "2032-02-29"),
                r.proximos(d("2028-01-01"), 5));
    }

    @Test
    void personalizadaACadaQuatroMeses() {
        RegraDeRecorrencia r = new RegraDeRecorrencia(Periodicidade.PERSONALIZADA, 4, UnidadeIntervalo.MESES, Set.of(),
                5, false, false, d("2026-10-01"), null);
        assertEquals(datas("2027-02-05", "2027-06-05"), r.proximos(d("2026-10-06"), 2));
    }

    @Test
    void dataFimEncerraASequencia() {
        RegraDeRecorrencia r = new RegraDeRecorrencia(Periodicidade.SEMANAL, 1, null, Set.of(MONDAY), null, false, false,
                d("2026-12-01"), d("2026-12-21"));
        assertEquals(datas("2026-12-07", "2026-12-14", "2026-12-21"), r.proximos(d("2026-12-01"), 10));
        assertEquals(List.of(), r.proximos(d("2026-12-22"), 10));
    }

    @Test
    void prazosEntreIncluiAsPontas() {
        assertEquals(datas("2026-12-07", "2026-12-08"),
                regra(Periodicidade.DIARIA, "2026-01-01").prazosEntre(d("2026-12-07"), d("2026-12-08")));
    }

    @Test
    void validacoes() {
        assertEquals(List.of("Na periodicidade semanal, marque pelo menos um dia da semana."),
                semanal(Periodicidade.SEMANAL, Set.of(), "2026-12-01").erros());
        assertEquals(List.of("A data de fim não pode ser anterior à data de início."),
                new RegraDeRecorrencia(Periodicidade.DIARIA, 1, null, Set.of(), null, false, false,
                        d("2026-12-10"), d("2026-12-09")).erros());
        assertEquals(2, personalizada(0, null, Set.of(), "2026-12-01").erros().size());
        assertEquals(List.of("O dia do mês deve ficar entre 1 e 31."),
                mensal(Periodicidade.MENSAL, 32, false, false, "2026-12-01").erros());
        assertEquals(List.of("Informe a data de início."),
                new RegraDeRecorrencia(Periodicidade.DIARIA, 1, null, null, null, false, false, null, null).erros());
        assertThrows(ExcecaoDeNegocio.class, () -> semanal(Periodicidade.SEMANAL, Set.of(), "2026-12-01").proximos(d("2026-12-01"), 1));
    }
}
