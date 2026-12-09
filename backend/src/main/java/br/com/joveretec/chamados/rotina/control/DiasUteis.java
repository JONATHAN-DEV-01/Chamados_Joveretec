package br.com.joveretec.chamados.rotina.control;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.YearMonth;
import java.util.Set;

/**
 * Dias úteis: segunda a sexta, menos os feriados nacionais (fixos e a Sexta-feira Santa).
 * Pontos facultativos (Carnaval, Corpus Christi) e feriados estaduais/municipais não entram.
 */
public final class DiasUteis {

    private static final Set<MonthDay> FERIADOS_FIXOS = Set.of(
            MonthDay.of(1, 1),    // Confraternização Universal
            MonthDay.of(4, 21),   // Tiradentes
            MonthDay.of(5, 1),    // Dia do Trabalho
            MonthDay.of(9, 7),    // Independência
            MonthDay.of(10, 12),  // Nossa Senhora Aparecida
            MonthDay.of(11, 2),   // Finados
            MonthDay.of(11, 15),  // Proclamação da República
            MonthDay.of(11, 20),  // Zumbi e da Consciência Negra
            MonthDay.of(12, 25)); // Natal

    private DiasUteis() {
    }

    public static boolean ehUtil(LocalDate data) {
        DayOfWeek dia = data.getDayOfWeek();
        return dia != DayOfWeek.SATURDAY && dia != DayOfWeek.SUNDAY && !ehFeriado(data);
    }

    public static boolean ehFeriado(LocalDate data) {
        return FERIADOS_FIXOS.contains(MonthDay.from(data)) || data.equals(pascoa(data.getYear()).minusDays(2));
    }

    /** O N-ésimo dia útil do mês; se o mês tiver menos de N, o último dia útil. */
    public static LocalDate enesimo(YearMonth mes, int n) {
        LocalDate data = mes.atDay(1);
        LocalDate ultimoUtil = null;
        int contados = 0;
        while (YearMonth.from(data).equals(mes)) {
            if (ehUtil(data)) {
                ultimoUtil = data;
                if (++contados == n) {
                    return data;
                }
            }
            data = data.plusDays(1);
        }
        return ultimoUtil;
    }

    /** Último dia útil do mês. */
    public static LocalDate ultimo(YearMonth mes) {
        LocalDate data = mes.atEndOfMonth();
        while (!ehUtil(data)) {
            data = data.minusDays(1);
        }
        return data;
    }

    /** A própria data, se útil; senão o próximo dia útil. */
    public static LocalDate esteOuProximo(LocalDate data) {
        while (!ehUtil(data)) {
            data = data.plusDays(1);
        }
        return data;
    }

    /** Domingo de Páscoa (algoritmo de Meeus/Jones/Butcher, calendário gregoriano). */
    public static LocalDate pascoa(int ano) {
        int a = ano % 19;
        int b = ano / 100;
        int c = ano % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int mes = (h + l - 7 * m + 114) / 31;
        int dia = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(ano, mes, dia);
    }
}
