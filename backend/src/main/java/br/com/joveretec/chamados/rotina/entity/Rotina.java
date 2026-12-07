package br.com.joveretec.chamados.rotina.entity;

import br.com.joveretec.chamados.chamado.entity.Chamado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/** Configuração da recorrência de um chamado do tipo ROTINA (mesmo id do chamado). */
@Entity
@Table(name = "rotina")
public class Rotina {

    @Id
    @Column(name = "chamado_id")
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chamado_id")
    private Chamado chamado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Periodicidade periodicidade;

    @Column(nullable = false)
    private short intervalo = 1;

    @Enumerated(EnumType.STRING)
    @Column(length = 7)
    private UnidadeIntervalo unidade;

    /** Bits: 1 = segunda ... 64 = domingo. */
    @Column(name = "dias_semana", nullable = false)
    private short diasSemana;

    @Column(name = "dia_do_mes")
    private Short diaDoMes;

    @Column(name = "ultimo_dia_do_mes", nullable = false)
    private boolean ultimoDiaDoMes;

    @Column(name = "dia_util", nullable = false)
    private boolean diaUtil;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    @Column(name = "data_fim")
    private LocalDate dataFim;

    @Column(name = "dias_aviso_antecedencia", nullable = false)
    private short diasAvisoAntecedencia = 2;

    @Column(nullable = false)
    private boolean ativa = true;

    @Column(name = "pausada_em")
    private Instant pausadaEm;

    @Column(name = "gerar_a_partir_de", nullable = false)
    private LocalDate gerarAPartirDe;

    @Version
    @Column(nullable = false)
    private long versao;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected Rotina() {
    }

    /**
     * Rotina nova. A geração começa na data de início ou hoje, o que vier depois: nada é gerado
     * antes da criação.
     */
    public Rotina(Chamado chamado, ConfiguracaoRotina configuracao, LocalDate hoje) {
        this.chamado = chamado;
        aplicar(configuracao);
        this.gerarAPartirDe = configuracao.dataInicio().isAfter(hoje) ? configuracao.dataInicio() : hoje;
    }

    /** Troca a configuração; a geração recomeça em {@code aPartirDe} (o passado não é reescrito). */
    public void reconfigurar(ConfiguracaoRotina configuracao, LocalDate aPartirDe) {
        aplicar(configuracao);
        this.gerarAPartirDe = configuracao.dataInicio().isAfter(aPartirDe) ? configuracao.dataInicio() : aPartirDe;
    }

    private void aplicar(ConfiguracaoRotina c) {
        this.periodicidade = c.periodicidade();
        this.intervalo = (short) (c.periodicidade() == Periodicidade.PERSONALIZADA ? c.intervalo() : 1);
        this.unidade = c.periodicidade() == Periodicidade.PERSONALIZADA ? c.unidade() : null;
        this.diasSemana = paraBits(c.diasDaSemana());
        this.diaDoMes = c.diaDoMes() == null ? null : c.diaDoMes().shortValue();
        this.ultimoDiaDoMes = c.ultimoDiaDoMes();
        this.diaUtil = c.diaUtil();
        this.dataInicio = c.dataInicio();
        this.dataFim = c.dataFim();
        this.diasAvisoAntecedencia = (short) c.diasAvisoAntecedencia();
    }

    public void pausar(Instant agora) {
        this.ativa = false;
        this.pausadaEm = agora;
    }

    /** Retoma; os períodos em que ficou pausada não geram ocorrências. */
    public void retomar(LocalDate hoje) {
        this.ativa = true;
        this.pausadaEm = null;
        if (hoje.isAfter(gerarAPartirDe)) {
            this.gerarAPartirDe = hoje;
        }
    }

    /**
     * Volta a valer depois de encerrada: ativa, sem data de fim, gerando só a partir de hoje
     * (o tempo em que ficou encerrada não ganha períodos).
     */
    public void reativar(LocalDate hoje) {
        this.ativa = true;
        this.pausadaEm = null;
        this.dataFim = null;
        this.gerarAPartirDe = dataInicio.isAfter(hoje) ? dataInicio : hoje;
    }

    /** A data de fim já chegou (encerramento automático possível). */
    public boolean fimChegou(LocalDate hoje) {
        return dataFim != null && !hoje.isBefore(dataFim);
    }

    /** Define o fim da vigência (não gera mais ocorrências depois dele). */
    public void encerrarEm(LocalDate fim) {
        this.dataFim = fim.isBefore(dataInicio) ? dataInicio : fim;
    }

    public ConfiguracaoRotina configuracao() {
        return new ConfiguracaoRotina(periodicidade, intervalo, unidade, deBits(diasSemana),
                diaDoMes == null ? null : diaDoMes.intValue(), ultimoDiaDoMes, diaUtil, dataInicio, dataFim,
                diasAvisoAntecedencia);
    }

    static short paraBits(Set<DayOfWeek> dias) {
        int bits = 0;
        if (dias != null) {
            for (DayOfWeek dia : dias) {
                bits |= 1 << (dia.getValue() - 1);
            }
        }
        return (short) bits;
    }

    static Set<DayOfWeek> deBits(int bits) {
        Set<DayOfWeek> dias = EnumSet.noneOf(DayOfWeek.class);
        for (DayOfWeek dia : DayOfWeek.values()) {
            if ((bits & (1 << (dia.getValue() - 1))) != 0) {
                dias.add(dia);
            }
        }
        return dias;
    }

    public Long getId() {
        return id;
    }

    public Chamado getChamado() {
        return chamado;
    }

    public Periodicidade getPeriodicidade() {
        return periodicidade;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public LocalDate getDataFim() {
        return dataFim;
    }

    public int getDiasAvisoAntecedencia() {
        return diasAvisoAntecedencia;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public Instant getPausadaEm() {
        return pausadaEm;
    }

    public LocalDate getGerarAPartirDe() {
        return gerarAPartirDe;
    }

    public long getVersao() {
        return versao;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
