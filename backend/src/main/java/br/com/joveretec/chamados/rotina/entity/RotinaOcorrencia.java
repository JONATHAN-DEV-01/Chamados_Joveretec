package br.com.joveretec.chamados.rotina.entity;

import br.com.joveretec.chamados.usuario.entity.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/** Um período da rotina. Criada só pelo {@code GeradorDeOcorrencias} (insert idempotente). */
@Entity
@Table(name = "rotina_ocorrencia")
public class RotinaOcorrencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rotina_id", nullable = false, updatable = false)
    private Rotina rotina;

    @Column(name = "periodo_inicio", nullable = false, updatable = false)
    private LocalDate periodoInicio;

    @Column(name = "periodo_fim", nullable = false, updatable = false)
    private LocalDate periodoFim;

    @Column(nullable = false, updatable = false)
    private LocalDate prazo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusOcorrencia status = StatusOcorrencia.PENDENTE;

    @Column(name = "data_execucao")
    private LocalDate dataExecucao;

    @Column(name = "concluida_em")
    private Instant concluidaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "concluida_por_id")
    private Usuario concluidaPor;

    @Column(columnDefinition = "text")
    private String observacao;

    @Column(name = "link_evidencia", length = 1000)
    private String linkEvidencia;

    @Column(columnDefinition = "text")
    private String justificativa;

    @Column(name = "criada_em", nullable = false, updatable = false, insertable = false)
    private Instant criadaEm;

    protected RotinaOcorrencia() {
    }

    /** Concluída no prazo se executada até o prazo; depois dele, com atraso. */
    public void concluir(Usuario usuario, LocalDate dataExecucao, String observacao, String linkEvidencia,
                         Instant agora) {
        this.status = dataExecucao.isAfter(prazo) ? StatusOcorrencia.CONCLUIDA_COM_ATRASO : StatusOcorrencia.CONCLUIDA;
        this.dataExecucao = dataExecucao;
        this.concluidaEm = agora;
        this.concluidaPor = usuario;
        this.observacao = observacao;
        this.linkEvidencia = linkEvidencia;
        this.justificativa = null;
    }

    public void pular(Usuario usuario, String justificativa, Instant agora) {
        this.status = StatusOcorrencia.NAO_APLICAVEL;
        this.justificativa = justificativa;
        this.concluidaEm = agora;
        this.concluidaPor = usuario;
        this.dataExecucao = null;
        this.observacao = null;
        this.linkEvidencia = null;
    }

    /**
     * Volta a ficar em aberto (conclusão ou pulo por engano). Se o prazo seguinte já passou,
     * fica como não realizada, como ficaria sem a conclusão.
     */
    public void reabrir(boolean prazoSeguintePassou) {
        this.status = prazoSeguintePassou ? StatusOcorrencia.NAO_REALIZADA : StatusOcorrencia.PENDENTE;
        this.dataExecucao = null;
        this.concluidaEm = null;
        this.concluidaPor = null;
        this.observacao = null;
        this.linkEvidencia = null;
        this.justificativa = null;
    }

    public Long getId() {
        return id;
    }

    public Rotina getRotina() {
        return rotina;
    }

    public LocalDate getPeriodoInicio() {
        return periodoInicio;
    }

    public LocalDate getPeriodoFim() {
        return periodoFim;
    }

    public LocalDate getPrazo() {
        return prazo;
    }

    public StatusOcorrencia getStatus() {
        return status;
    }

    public LocalDate getDataExecucao() {
        return dataExecucao;
    }

    public Instant getConcluidaEm() {
        return concluidaEm;
    }

    public Usuario getConcluidaPor() {
        return concluidaPor;
    }

    public String getObservacao() {
        return observacao;
    }

    public String getLinkEvidencia() {
        return linkEvidencia;
    }

    public String getJustificativa() {
        return justificativa;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }
}
