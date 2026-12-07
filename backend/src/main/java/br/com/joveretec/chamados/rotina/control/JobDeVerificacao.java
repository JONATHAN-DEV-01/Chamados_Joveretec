package br.com.joveretec.chamados.rotina.control;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Verificação diária às 7h de Brasília. No plano gratuito o servidor dorme sem acesso, então o
 * job pode não rodar: o cron externo (POST /api/rotinas/verificar-prazos) e o catch-up ao abrir o
 * sino cobrem esse caso, e tudo é idempotente.
 */
@ApplicationScoped
public class JobDeVerificacao {

    private final VerificacaoDePrazos verificacao;

    public JobDeVerificacao(VerificacaoDePrazos verificacao) {
        this.verificacao = verificacao;
    }

    @Scheduled(identity = "verificacao-rotinas", cron = "0 0 7 * * ?", timeZone = "America/Sao_Paulo",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void verificar() {
        verificacao.executar();
    }
}
