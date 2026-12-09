package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.comum.erro.ExcecaoDeNegocio;
import br.com.joveretec.chamados.rotina.entity.ConfiguracaoRotina;
import br.com.joveretec.chamados.rotina.entity.Periodicidade;
import br.com.joveretec.chamados.rotina.entity.UnidadeIntervalo;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Regra de recorrência de uma rotina e o cálculo dos prazos (datas das ocorrências). Não depende
 * de banco nem do relógio: recebe as datas e devolve as datas, sempre como {@link LocalDate}
 * (o "hoje" vem de quem chama, no fuso de Brasília).
 *
 * <ul>
 *   <li>Por dias: a cada N dias a partir da data de início.</li>
 *   <li>Por semanas: nos dias da semana marcados, a cada N semanas (semanas de segunda a domingo,
 *       contadas a partir da semana da data de início). Sem dia marcado, usa o dia da semana
 *       da data de início (a semanal exige ao menos um dia).</li>
 *   <li>Por meses: no dia do mês informado (ou no último dia), a cada N meses a partir do mês da
 *       data de início. Dia que não existe no mês (ex.: 31 em abril, 30 em fevereiro) vira o
 *       último dia do mês. Com "dia útil", vale o N-ésimo dia útil do mês (dia 1 = 1º dia útil;
 *       sem fins de semana e feriados nacionais, ver {@link DiasUteis}).</li>
 * </ul>
 */
public record RegraDeRecorrencia(
        Periodicidade periodicidade,
        int intervalo,
        UnidadeIntervalo unidade,
        Set<DayOfWeek> diasDaSemana,
        Integer diaDoMes,
        boolean ultimoDiaDoMes,
        boolean diaUtil,
        LocalDate dataInicio,
        LocalDate dataFim) {

    public static RegraDeRecorrencia de(ConfiguracaoRotina c) {
        return new RegraDeRecorrencia(c.periodicidade(), c.intervalo(), c.unidade(), c.diasDaSemana(), c.diaDoMes(),
                c.ultimoDiaDoMes(), c.diaUtil(), c.dataInicio(), c.dataFim());
    }

    public RegraDeRecorrencia {
        diasDaSemana = diasDaSemana == null || diasDaSemana.isEmpty()
                ? EnumSet.noneOf(DayOfWeek.class) : EnumSet.copyOf(diasDaSemana);
    }

    /** Erros de preenchimento, em linguagem de usuário (lista vazia = regra válida). */
    public List<String> erros() {
        List<String> erros = new ArrayList<>();
        if (periodicidade == null) {
            erros.add("Escolha a periodicidade.");
            return erros;
        }
        if (dataInicio == null) {
            erros.add("Informe a data de início.");
        } else if (dataFim != null && dataFim.isBefore(dataInicio)) {
            erros.add("A data de fim não pode ser anterior à data de início.");
        }
        if (periodicidade == Periodicidade.PERSONALIZADA) {
            if (unidade == null) {
                erros.add("Na periodicidade personalizada, escolha se o intervalo é em dias, semanas ou meses.");
            }
            if (intervalo < 1 || intervalo > 365) {
                erros.add("O intervalo da periodicidade personalizada deve ficar entre 1 e 365.");
            }
        }
        if (periodicidade == Periodicidade.SEMANAL && diasDaSemana.isEmpty()) {
            erros.add("Na periodicidade semanal, marque pelo menos um dia da semana.");
        }
        if (unidadeDeCalculo() == ChronoUnit.MONTHS && !ultimoDiaDoMes && diaDoMes != null
                && (diaDoMes < 1 || diaDoMes > 31)) {
            erros.add("O dia do mês deve ficar entre 1 e 31.");
        }
        return erros;
    }

    /** Lança erro de validação (400) com a primeira mensagem, se houver. */
    public RegraDeRecorrencia validar() {
        List<String> erros = erros();
        if (!erros.isEmpty()) {
            throw ExcecaoDeNegocio.validacao(String.join(" ", erros));
        }
        return this;
    }

    public ChronoUnit unidadeDeCalculo() {
        if (periodicidade == Periodicidade.PERSONALIZADA) {
            return unidade == null ? null : unidade.cronoUnidade();
        }
        return periodicidade.unidade();
    }

    public int passo() {
        return periodicidade == Periodicidade.PERSONALIZADA ? intervalo : periodicidade.passo();
    }

    /** Dias da semana efetivos (sem dia marcado, o da data de início). */
    public Set<DayOfWeek> diasEfetivos() {
        return diasDaSemana.isEmpty() ? EnumSet.of(dataInicio.getDayOfWeek()) : diasDaSemana;
    }

    /** Dia do mês efetivo (sem dia informado, o da data de início). */
    public int diaDoMesEfetivo() {
        return diaDoMes != null ? diaDoMes : dataInicio.getDayOfMonth();
    }

    /** Prazos em ordem crescente, a partir de {@code de} (inclusive), até a data de fim (se houver). */
    public Stream<LocalDate> prazosAPartirDe(LocalDate de) {
        validar();
        LocalDate inicio = de.isBefore(dataInicio) ? dataInicio : de;
        Iterator<LocalDate> base = switch (unidadeDeCalculo()) {
            case DAYS -> porDias(inicio);
            case WEEKS -> porSemanas(inicio);
            case MONTHS -> porMeses(inicio);
            default -> throw new IllegalStateException("Unidade sem cálculo: " + unidadeDeCalculo());
        };
        Stream<LocalDate> prazos = StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(base, Spliterator.ORDERED | Spliterator.SORTED | Spliterator.NONNULL),
                false);
        return dataFim == null ? prazos : prazos.takeWhile(d -> !d.isAfter(dataFim));
    }

    /** Prazos no intervalo [de, ate], inclusive. */
    public List<LocalDate> prazosEntre(LocalDate de, LocalDate ate) {
        return prazosAPartirDe(de).takeWhile(d -> !d.isAfter(ate)).toList();
    }

    /** As próximas {@code quantidade} datas a partir de {@code de} (inclusive). */
    public List<LocalDate> proximos(LocalDate de, int quantidade) {
        return prazosAPartirDe(de).limit(quantidade).toList();
    }

    private Iterator<LocalDate> porDias(LocalDate de) {
        int n = passo();
        long dias = ChronoUnit.DAYS.between(dataInicio, de);
        long saltos = (dias + n - 1) / n;
        LocalDate primeira = dataInicio.plusDays(saltos * n);
        return Stream.iterate(primeira, d -> d.plusDays(n)).iterator();
    }

    private Iterator<LocalDate> porSemanas(LocalDate de) {
        int n = passo();
        Set<DayOfWeek> dias = diasEfetivos();
        LocalDate segundaInicial = segunda(dataInicio);
        return new Iterator<>() {
            private LocalDate cursor = de;

            @Override
            public boolean hasNext() {
                return true;
            }

            @Override
            public LocalDate next() {
                while (true) {
                    long semanas = ChronoUnit.WEEKS.between(segundaInicial, segunda(cursor));
                    if (semanas % n != 0) {
                        // Pula direto para a segunda da próxima semana válida.
                        long faltam = n - (semanas % n);
                        cursor = segunda(cursor).plusWeeks(faltam);
                        continue;
                    }
                    LocalDate atual = cursor;
                    cursor = cursor.plusDays(1);
                    if (dias.contains(atual.getDayOfWeek())) {
                        return atual;
                    }
                }
            }
        };
    }

    private Iterator<LocalDate> porMeses(LocalDate de) {
        int n = passo();
        YearMonth ancora = YearMonth.from(dataInicio);
        // Começa um período antes, por segurança (o cálculo descarta o que fica antes de "de").
        long meses = ChronoUnit.MONTHS.between(ancora, YearMonth.from(de)) - 1;
        long primeiroIndice = Math.max(0, Math.floorDiv(meses, n));
        return new Iterator<>() {
            private long indice = primeiroIndice;
            private LocalDate proxima = calcular();

            private LocalDate calcular() {
                while (true) {
                    LocalDate data = prazoDoMes(ancora.plusMonths(indice * n));
                    indice++;
                    if (!data.isBefore(de) && !data.isBefore(dataInicio)) {
                        return data;
                    }
                }
            }

            @Override
            public boolean hasNext() {
                return true;
            }

            @Override
            public LocalDate next() {
                if (proxima == null) {
                    throw new NoSuchElementException();
                }
                LocalDate atual = proxima;
                proxima = calcular();
                return atual;
            }
        };
    }

    /**
     * Prazo dentro do mês. Sem "dia útil": o dia pedido (limitado ao último dia do mês). Com "dia
     * útil": o N-ésimo dia útil do mês (dia 1 = 1º dia útil), ou o último dia útil; na anual, a data
     * pedida ou o próximo dia útil.
     */
    LocalDate prazoDoMes(YearMonth mes) {
        if (!diaUtil) {
            return ultimoDiaDoMes ? mes.atEndOfMonth() : mes.atDay(Math.min(diaDoMesEfetivo(), mes.lengthOfMonth()));
        }
        if (ultimoDiaDoMes) {
            return DiasUteis.ultimo(mes);
        }
        if (periodicidade == Periodicidade.ANUAL) {
            return DiasUteis.esteOuProximo(mes.atDay(Math.min(diaDoMesEfetivo(), mes.lengthOfMonth())));
        }
        return DiasUteis.enesimo(mes, diaDoMesEfetivo());
    }

    private static LocalDate segunda(LocalDate data) {
        return data.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
