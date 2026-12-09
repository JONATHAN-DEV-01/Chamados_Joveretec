package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.chamado.entity.Chamado;
import br.com.joveretec.chamados.rotina.entity.ConfiguracaoRotina;
import br.com.joveretec.chamados.rotina.entity.Periodicidade;
import br.com.joveretec.chamados.rotina.entity.Rotina;
import br.com.joveretec.chamados.rotina.entity.RotinaRepository;
import br.com.joveretec.chamados.rotina.entity.UnidadeIntervalo;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Periodicidade em texto: rótulo curto para o badge ("Semanal · seg/qua") e frase para a
 * pré-visualização ("Toda segunda e quarta, a partir de 08/12/2026").
 */
@ApplicationScoped
public class DescricaoDeRotinas {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private final RotinaRepository rotinas;

    public DescricaoDeRotinas(RotinaRepository rotinas) {
        this.rotinas = rotinas;
    }

    /** Rótulo de cada chamado do tipo rotina da lista (uma consulta só); pontuais ficam de fora. */
    public Map<Long, String> rotulos(List<Chamado> chamados) {
        List<Long> ids = chamados.stream().filter(Chamado::isRotina).map(Chamado::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return rotinas.list("id in ?1", ids).stream()
                .collect(Collectors.toMap(Rotina::getId, r -> rotulo(r.configuracao())));
    }

    public static String rotulo(ConfiguracaoRotina c) {
        RegraDeRecorrencia regra = RegraDeRecorrencia.de(c);
        String base = switch (c.periodicidade()) {
            case DIARIA -> "Diária";
            case SEMANAL -> "Semanal";
            case QUINZENAL -> "Quinzenal";
            case MENSAL -> "Mensal";
            case BIMESTRAL -> "Bimestral";
            case TRIMESTRAL -> "Trimestral";
            case SEMESTRAL -> "Semestral";
            case ANUAL -> "Anual";
            case PERSONALIZADA -> "A cada " + c.intervalo() + " " + unidadePlural(c.unidade(), c.intervalo());
        };
        String detalhe = switch (regra.unidadeDeCalculo()) {
            case WEEKS -> abreviados(regra.diasEfetivos());
            case MONTHS -> c.periodicidade() == Periodicidade.ANUAL && !c.ultimoDiaDoMes()
                    ? diaEMesAnual(regra) + (c.diaUtil() ? " (ou dia útil seguinte)" : "")
                    : diaDoMesCurto(c, regra);
            default -> null;
        };
        return detalhe == null ? base : base + " · " + detalhe;
    }

    public static String frase(ConfiguracaoRotina c) {
        RegraDeRecorrencia regra = RegraDeRecorrencia.de(c);
        int n = regra.passo();
        String frase = switch (regra.unidadeDeCalculo()) {
            case DAYS -> n == 1 ? "Todo dia" : "A cada " + n + " dias";
            case WEEKS -> {
                Set<DayOfWeek> dias = regra.diasEfetivos();
                String nomes = juntar(dias.stream().map(DescricaoDeRotinas::nome).toList());
                if (n == 1) {
                    yield (femininoOuMisto(dias) ? "Toda " : "Todo ") + nomes;
                }
                yield "A cada " + n + " semanas: " + nomes;
            }
            case MONTHS -> {
                String quando = c.periodicidade() == Periodicidade.ANUAL && !c.ultimoDiaDoMes()
                        ? "em " + diaEMesAnual(regra) : diaDoMesLongo(c, regra);
                String prefixo = switch (n) {
                    case 1 -> "Todo mês";
                    case 12 -> c.periodicidade() == Periodicidade.ANUAL ? "Todo ano" : "A cada 12 meses";
                    default -> "A cada " + n + " meses";
                };
                boolean anualComData = c.periodicidade() == Periodicidade.ANUAL && !c.ultimoDiaDoMes();
                yield prefixo + ", " + quando + (c.diaUtil() && anualComData ? " (se não for dia útil, no seguinte)" : "");
            }
            default -> throw new IllegalStateException();
        };
        frase += ", a partir de " + DATA.format(c.dataInicio());
        if (c.dataFim() != null) {
            frase += ", até " + DATA.format(c.dataFim());
        }
        return frase;
    }

    public static String data(LocalDate data) {
        return DATA.format(data);
    }

    private static String diaDoMesCurto(ConfiguracaoRotina c, RegraDeRecorrencia regra) {
        if (c.diaUtil()) {
            return c.ultimoDiaDoMes() ? "último dia útil" : regra.diaDoMesEfetivo() + "º dia útil";
        }
        return c.ultimoDiaDoMes() ? "último dia" : "dia " + regra.diaDoMesEfetivo();
    }

    private static String diaDoMesLongo(ConfiguracaoRotina c, RegraDeRecorrencia regra) {
        if (c.diaUtil()) {
            return c.ultimoDiaDoMes() ? "no último dia útil do mês" : "no " + regra.diaDoMesEfetivo() + "º dia útil";
        }
        return c.ultimoDiaDoMes() ? "no último dia do mês" : "no dia " + regra.diaDoMesEfetivo();
    }

    private static String diaEMesAnual(RegraDeRecorrencia regra) {
        int dia = regra.diaDoMesEfetivo();
        return DIA_MES.format(regra.dataInicio().withDayOfMonth(Math.min(dia, regra.dataInicio().lengthOfMonth())));
    }

    private static String unidadePlural(UnidadeIntervalo unidade, int n) {
        return switch (unidade) {
            case DIAS -> n == 1 ? "dia" : "dias";
            case SEMANAS -> n == 1 ? "semana" : "semanas";
            case MESES -> n == 1 ? "mês" : "meses";
        };
    }

    private static String abreviados(Set<DayOfWeek> dias) {
        return dias.stream().map(DescricaoDeRotinas::abreviado).collect(Collectors.joining("/"));
    }

    private static boolean femininoOuMisto(Set<DayOfWeek> dias) {
        return dias.stream().anyMatch(d -> d.getValue() <= 5);
    }

    private static String juntar(List<String> partes) {
        if (partes.size() == 1) {
            return partes.get(0);
        }
        return String.join(", ", partes.subList(0, partes.size() - 1)) + " e " + partes.getLast();
    }

    public static String nome(DayOfWeek dia) {
        return switch (dia) {
            case MONDAY -> "segunda";
            case TUESDAY -> "terça";
            case WEDNESDAY -> "quarta";
            case THURSDAY -> "quinta";
            case FRIDAY -> "sexta";
            case SATURDAY -> "sábado";
            case SUNDAY -> "domingo";
        };
    }

    public static String abreviado(DayOfWeek dia) {
        return switch (dia) {
            case MONDAY -> "seg";
            case TUESDAY -> "ter";
            case WEDNESDAY -> "qua";
            case THURSDAY -> "qui";
            case FRIDAY -> "sex";
            case SATURDAY -> "sáb";
            case SUNDAY -> "dom";
        };
    }
}
