package br.com.joveretec.chamados.rotina.control;

import br.com.joveretec.chamados.comum.tempo.Relogio;
import br.com.joveretec.chamados.rotina.entity.RotinaRepository;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

import java.time.LocalDate;
import java.util.List;

/**
 * Verificação diária dos prazos de todas as rotinas vigentes: gera os períodos até hoje e marca
 * os não realizados. Idempotente, para rodar pelo job, pelo cron externo e no catch-up sem
 * duplicar nada. Cada rotina roda na própria transação: uma falha não impede as demais.
 */
@ApplicationScoped
public class VerificacaoDePrazos {

    private static final Logger LOG = Logger.getLogger(VerificacaoDePrazos.class);

    private final RotinaRepository rotinas;
    private final GeradorDeOcorrencias gerador;
    private final Relogio relogio;

    public VerificacaoDePrazos(RotinaRepository rotinas, GeradorDeOcorrencias gerador, Relogio relogio) {
        this.rotinas = rotinas;
        this.gerador = gerador;
        this.relogio = relogio;
    }

    public record Resultado(LocalDate dia, int rotinasVerificadas, int ocorrenciasCriadas, int falhas) {
    }

    public Resultado executar() {
        LocalDate hoje = relogio.hoje();
        List<Long> ids = QuarkusTransaction.requiringNew().call(rotinas::listarIdsVigentes);
        int criadas = 0;
        int falhas = 0;
        for (Long id : ids) {
            try {
                criadas += QuarkusTransaction.requiringNew().call(() -> gerador.sincronizar(rotinas.findById(id), hoje));
            } catch (RuntimeException e) {
                falhas++;
                LOG.errorf(e, "Falha ao verificar os prazos da rotina id=%d.", id);
            }
        }
        Resultado resultado = new Resultado(hoje, ids.size(), criadas, falhas);
        LOG.infof("Verificação de prazos das rotinas: %s", resultado);
        return resultado;
    }
}
