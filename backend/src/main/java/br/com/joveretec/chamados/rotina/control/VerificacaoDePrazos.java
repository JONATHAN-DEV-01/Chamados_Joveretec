package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.comum.tempo.Relogio;
import br.com.joveretec.chamados.rotina.entity.RotinaRepository;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

import java.time.LocalDate;
import java.util.List;

/**
 * Verificação diária dos prazos de todas as rotinas vigentes: gera os períodos até hoje, marca
 * os não realizados e encerra as que chegaram à data de fim. Idempotente, para rodar pelo job, pelo cron externo e no catch-up sem
 * duplicar nada. Cada rotina roda na própria transação: uma falha não impede as demais.
 */
@ApplicationScoped
public class VerificacaoDePrazos {

    private static final Logger LOG = Logger.getLogger(VerificacaoDePrazos.class);

    private final RotinaRepository rotinas;
    private final RotinaService servico;
    private final Relogio relogio;

    public VerificacaoDePrazos(RotinaRepository rotinas, RotinaService servico, Relogio relogio) {
        this.rotinas = rotinas;
        this.servico = servico;
        this.relogio = relogio;
    }

    public record Resultado(LocalDate dia, int rotinasVerificadas, int ocorrenciasCriadas, int rotinasEncerradas,
                            int falhas) {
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
        Resultado resultado = new Resultado(hoje, ids.size(), criadas, encerradas, falhas);
        LOG.infof("Verificação de prazos das rotinas: %s", resultado);
        return resultado;
    }
}
