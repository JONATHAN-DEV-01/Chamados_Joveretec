package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.comum.tempo.Relogio;
import br.com.joveretec.chamados.notificacao.control.NotificadorDeRotinas;
import br.com.joveretec.chamados.rotina.entity.RotinaRepository;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Verificação diária dos prazos de todas as rotinas vigentes: gera os períodos até hoje, marca
 * os não realizados, encerra as que chegaram à data de fim e gera os avisos do sino. Idempotente, para rodar pelo job, pelo cron externo e no catch-up sem
 * duplicar nada. Cada rotina roda na própria transação: uma falha não impede as demais.
 */
@ApplicationScoped
public class VerificacaoDePrazos {

    private static final Logger LOG = Logger.getLogger(VerificacaoDePrazos.class);

    private final RotinaRepository rotinas;
    private final RotinaService servico;
    private final Relogio relogio;
    private final NotificadorDeRotinas notificador;

    /** Catch-up: no máximo uma verificação a cada 10 minutos, ou assim que o dia muda. */
    static final Duration INTERVALO_MINIMO = Duration.ofMinutes(10);
    private final AtomicReference<Instant> ultimaEm = new AtomicReference<>();
    private final AtomicReference<LocalDate> ultimoDia = new AtomicReference<>();
    private final AtomicBoolean rodando = new AtomicBoolean();

    public VerificacaoDePrazos(RotinaRepository rotinas, RotinaService servico, Relogio relogio,
                               NotificadorDeRotinas notificador) {
        this.rotinas = rotinas;
        this.servico = servico;
        this.relogio = relogio;
        this.notificador = notificador;
    }

    public record Resultado(LocalDate dia, int rotinasVerificadas, int ocorrenciasCriadas, int rotinasEncerradas,
                            int notificacoesCriadas, int falhas) {
    }

    /**
     * Catch-up ao abrir o sino: o servidor gratuito dorme e pode perder o job das 7h, então a
     * primeira pessoa que abre o sistema no dia dispara a verificação. Não roda de novo antes de
     * 10 minutos (no mesmo dia) nem em paralelo com outra.
     */
    public void executarSeNecessario() {
        Instant agora = relogio.agora();
        Instant ultima = ultimaEm.get();
        boolean mesmoDia = relogio.hoje().equals(ultimoDia.get());
        if (mesmoDia && ultima != null && Duration.between(ultima, agora).compareTo(INTERVALO_MINIMO) < 0) {
            return;
        }
        if (!rodando.compareAndSet(false, true)) {
            return;
        }
        try {
            executar();
        } finally {
            rodando.set(false);
        }
    }

    public Resultado executar() {
        LocalDate hoje = relogio.hoje();
        List<Long> ids = QuarkusTransaction.requiringNew().call(rotinas::listarIdsVigentes);
        int criadas = 0;
        int encerradas = 0;
        int falhas = 0;
        for (Long id : ids) {
            try {
                RotinaService.Atualizacao atualizacao = QuarkusTransaction.requiringNew()
                        .call(() -> servico.atualizar(id, hoje));
                criadas += atualizacao.ocorrenciasCriadas();
                encerradas += atualizacao.encerrada() ? 1 : 0;
            } catch (RuntimeException e) {
                falhas++;
                LOG.errorf(e, "Falha ao verificar os prazos da rotina id=%d.", id);
            }
        }
        int avisos = 0;
        try {
            avisos = notificador.notificar(hoje);
        } catch (RuntimeException e) {
            falhas++;
            LOG.error("Falha ao gerar os avisos das rotinas.", e);
        }
        ultimaEm.set(relogio.agora());
        ultimoDia.set(hoje);
        Resultado resultado = new Resultado(hoje, ids.size(), criadas, encerradas, avisos, falhas);
        LOG.infof("Verificação de prazos das rotinas: %s", resultado);
        return resultado;
    }
}
