package br.com.joveretec.chamados.rotina.boundary;

import br.com.joveretec.chamados.chamado.boundary.ChamadoDTOs.ReferenciaDTO;
import br.com.joveretec.chamados.chamado.entity.Urgencia;
import br.com.joveretec.chamados.rotina.control.CartaoDeRotina;
import br.com.joveretec.chamados.rotina.control.DescricaoDeRotinas;
import br.com.joveretec.chamados.rotina.control.RotinaService.DetalheRotina;
import br.com.joveretec.chamados.rotina.control.RotinaService.Previsao;
import br.com.joveretec.chamados.rotina.control.RotinaService.RotinasDoProjeto;
import br.com.joveretec.chamados.rotina.control.RotinaService.VisaoRotina;
import br.com.joveretec.chamados.rotina.control.SituacaoRotina;
import br.com.joveretec.chamados.rotina.control.VerificacaoDePrazos.Resultado;
import br.com.joveretec.chamados.rotina.entity.ConfiguracaoRotina;
import br.com.joveretec.chamados.rotina.entity.Periodicidade;
import br.com.joveretec.chamados.rotina.entity.RotinaOcorrencia;
import br.com.joveretec.chamados.rotina.entity.StatusOcorrencia;
import br.com.joveretec.chamados.rotina.entity.UnidadeIntervalo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

public final class RotinaDTOs {

    private RotinaDTOs() {
    }

    /**
     * Periodicidade da rotina (criação, conversão, edição e prévia). Datas no formato AAAA-MM-DD;
     * dias da semana em inglês, como no Java (MONDAY ... SUNDAY).
     */
    public record ConfiguracaoRotinaDTO(
            @NotNull(message = "Escolha a periodicidade.")
            Periodicidade periodicidade,
            Integer intervalo,
            UnidadeIntervalo unidade,
            List<DayOfWeek> diasDaSemana,
            Integer diaDoMes,
            Boolean ultimoDiaDoMes,
            Boolean diaUtil,
            @NotNull(message = "Informe a data de início.")
            LocalDate dataInicio,
            LocalDate dataFim,
            @Min(value = 0, message = "A antecedência do aviso deve ficar entre 0 e 60 dias.")
            @Max(value = 60, message = "A antecedência do aviso deve ficar entre 0 e 60 dias.")
            Integer diasAvisoAntecedencia) {

        public static final int ANTECEDENCIA_PADRAO = 2;

        public ConfiguracaoRotina paraConfiguracao() {
            EnumSet<DayOfWeek> dias = EnumSet.noneOf(DayOfWeek.class);
            if (diasDaSemana != null) {
                diasDaSemana.stream().filter(Objects::nonNull).forEach(dias::add);
            }
            return new ConfiguracaoRotina(periodicidade, intervalo == null ? 1 : intervalo, unidade, dias, diaDoMes,
                    Boolean.TRUE.equals(ultimoDiaDoMes), Boolean.TRUE.equals(diaUtil), dataInicio, dataFim,
                    diasAvisoAntecedencia == null ? ANTECEDENCIA_PADRAO : diasAvisoAntecedencia);
        }

        public static ConfiguracaoRotinaDTO de(ConfiguracaoRotina c) {
            return new ConfiguracaoRotinaDTO(c.periodicidade(), c.intervalo(), c.unidade(),
                    List.copyOf(c.diasDaSemana()), c.diaDoMes(), c.ultimoDiaDoMes(), c.diaUtil(), c.dataInicio(),
                    c.dataFim(), c.diasAvisoAntecedencia());
        }
    }

    public record EditarRotinaRequest(
            @NotNull(message = "Informe a configuração da rotina.")
            @Valid
            ConfiguracaoRotinaDTO configuracao,
            @NotNull(message = "A versão é obrigatória (use o valor de 'versao' recebido ao carregar a rotina).")
            Long versao) {
    }

    /** Todos os campos são opcionais; sem data de execução, vale hoje. */
    public record ConcluirOcorrenciaRequest(
            LocalDate dataExecucao,
            @Size(max = 2000, message = "A observação deve ter no máximo 2000 caracteres.")
            String observacao,
            @Size(max = 1000, message = "O link de evidência deve ter no máximo 1000 caracteres.")
            String linkEvidencia) {
    }

    public record PularOcorrenciaRequest(
            @NotBlank(message = "Informe a justificativa para pular o período.")
            @Size(max = 1000, message = "A justificativa deve ter no máximo 1000 caracteres.")
            String justificativa) {
    }

    public record OcorrenciaDTO(Long id, LocalDate periodoInicio, LocalDate prazo, StatusOcorrencia status,
                                LocalDate dataExecucao, Instant concluidaEm, ReferenciaDTO concluidaPor,
                                String observacao, String linkEvidencia, String justificativa) {

        public static OcorrenciaDTO de(RotinaOcorrencia o) {
            return o == null ? null : new OcorrenciaDTO(o.getId(), o.getPeriodoInicio(), o.getPrazo(), o.getStatus(),
                    o.getDataExecucao(), o.getConcluidaEm(), ReferenciaDTO.de(o.getConcluidaPor()), o.getObservacao(),
                    o.getLinkEvidencia(), o.getJustificativa());
        }
    }

    /**
     * Card da aba Rotinas. {@code ocorrenciaAtual} é a do botão "Marcar como feita";
     * {@code diasParaPrazo} negativo = atrasada há N dias; {@code trilha} vai do período mais antigo
     * para o mais recente; {@code aderencia} é o percentual (nulo sem período avaliável).
     */
    public record RotinaCardDTO(Long id, String titulo, Urgencia urgencia, List<ReferenciaDTO> responsaveis,
                                Periodicidade periodicidade, String rotulo, boolean ativa, SituacaoRotina situacao,
                                OcorrenciaDTO ocorrenciaAtual, Integer diasParaPrazo, long naoRealizadas,
                                OcorrenciaDTO ultimaConclusao, int progresso, List<StatusOcorrencia> trilha,
                                Integer aderencia, LocalDate proximoPrazo, LocalDate dataFim) {

        public static RotinaCardDTO de(VisaoRotina v) {
            CartaoDeRotina c = v.cartao();
            ConfiguracaoRotina configuracao = v.rotina().configuracao();
            return new RotinaCardDTO(v.chamado().getId(), v.chamado().getTitulo(), v.chamado().getUrgencia(),
                    ReferenciaDTO.de(v.responsaveis()), configuracao.periodicidade(),
                    DescricaoDeRotinas.rotulo(configuracao), v.rotina().isAtiva(), c.situacao(),
                    OcorrenciaDTO.de(c.acao()), c.diasParaPrazo(), c.naoRealizadas(),
                    OcorrenciaDTO.de(c.ultimaConclusao()), c.progresso(), c.aderencia().trilha(),
                    c.aderencia().percentual(), c.proximoPrazo(), configuracao.dataFim());
        }
    }

    /** {@code total} e {@code comPendencia} (atrasadas e não realizadas) ignoram os filtros: são os contadores da aba. */
    public record RotinasDoProjetoDTO(List<RotinaCardDTO> itens, int total, int comPendencia) {

        public static RotinasDoProjetoDTO de(RotinasDoProjeto r) {
            return new RotinasDoProjetoDTO(r.itens().stream().map(RotinaCardDTO::de).toList(), r.total(), r.comPendencia());
        }
    }

    public record RotinaDetalheDTO(RotinaCardDTO cartao, ReferenciaDTO projeto, ConfiguracaoRotinaDTO configuracao,
                                   String frase, Instant pausadaEm, boolean encerrada, List<LocalDate> proximas,
                                   long versao) {

        public static RotinaDetalheDTO de(DetalheRotina d) {
            VisaoRotina v = d.visao();
            ConfiguracaoRotina configuracao = v.rotina().configuracao();
            return new RotinaDetalheDTO(RotinaCardDTO.de(v), ReferenciaDTO.de(v.chamado().getProjeto()),
                    ConfiguracaoRotinaDTO.de(configuracao), DescricaoDeRotinas.frase(configuracao),
                    v.rotina().getPausadaEm(), d.encerrada(), d.proximas(), v.rotina().getVersao());
        }
    }

    public record PrevisaoDTO(boolean valida, List<String> erros, String rotulo, String frase, List<LocalDate> proximas) {

        public static PrevisaoDTO de(Previsao p) {
            return new PrevisaoDTO(p.valida(), p.erros(), p.rotulo(), p.frase(), p.proximas());
        }
    }

    public record VerificacaoDTO(LocalDate dia, int rotinasVerificadas, int ocorrenciasCriadas, int rotinasEncerradas,
                                 int notificacoesCriadas, int falhas) {

        public static VerificacaoDTO de(Resultado r) {
            return new VerificacaoDTO(r.dia(), r.rotinasVerificadas(), r.ocorrenciasCriadas(), r.rotinasEncerradas(),
                    r.notificacoesCriadas(), r.falhas());
        }
    }
}
