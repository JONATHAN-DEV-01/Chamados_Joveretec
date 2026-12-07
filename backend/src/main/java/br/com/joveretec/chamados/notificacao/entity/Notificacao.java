package br.com.joveretec.chamados.notificacao.entity;

import br.com.joveretec.chamados.rotina.entity.RotinaOcorrencia;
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

/**
 * Aviso do sino para um usuário. É criado só pelo {@code NotificadorDeRotinas} (insert com
 * {@code ON CONFLICT DO NOTHING}); aqui ele é lido e marcado como lido.
 */
@Entity
@Table(name = "notificacao")
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoNotificacao tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ocorrencia_id")
    private RotinaOcorrencia ocorrencia;

    @Column(name = "chamado_id", nullable = false)
    private Long chamadoId;

    @Column(nullable = false)
    private LocalDate dia;

    @Column(nullable = false, length = 200)
    private String titulo;

    @Column(nullable = false, length = 300)
    private String mensagem;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "lida_em")
    private Instant lidaEm;

    protected Notificacao() {
    }

    public void marcarComoLida(Instant agora) {
        if (lidaEm == null) {
            lidaEm = agora;
        }
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public TipoNotificacao getTipo() {
        return tipo;
    }

    public RotinaOcorrencia getOcorrencia() {
        return ocorrencia;
    }

    public Long getChamadoId() {
        return chamadoId;
    }

    public LocalDate getDia() {
        return dia;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getMensagem() {
        return mensagem;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public Instant getLidaEm() {
        return lidaEm;
    }
}
