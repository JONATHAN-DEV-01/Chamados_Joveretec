package br.com.joveretec.chamados.rotina;

import br.com.joveretec.chamados.chamado.entity.Chamado;
import br.com.joveretec.chamados.rotina.control.GeradorDeOcorrencias;
import br.com.joveretec.chamados.rotina.entity.ConfiguracaoRotina;
import br.com.joveretec.chamados.rotina.entity.Periodicidade;
import br.com.joveretec.chamados.rotina.entity.Rotina;
import br.com.joveretec.chamados.rotina.entity.RotinaOcorrencia;
import br.com.joveretec.chamados.rotina.entity.RotinaOcorrenciaRepository;
import br.com.joveretec.chamados.rotina.entity.RotinaRepository;
import br.com.joveretec.chamados.usuario.entity.Usuario;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static br.com.joveretec.chamados.ApiTeste.ADMIN_EMAIL;
import static br.com.joveretec.chamados.ApiTeste.criarChamado;
import static br.com.joveretec.chamados.ApiTeste.criarProjeto;
import static br.com.joveretec.chamados.ApiTeste.tokenAdmin;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Geração das ocorrências no banco: até o período atual, idempotente, sem reescrever o passado.
 * Cada ocorrência aparece como "início..prazo STATUS". 07/12/2026 é uma segunda-feira.
 */
@QuarkusTest
class GeradorDeOcorrenciasTest {

    @Inject
    GeradorDeOcorrencias gerador;

    @Inject
    RotinaRepository rotinas;

    @Inject
    RotinaOcorrenciaRepository ocorrencias;

    @Inject
    EntityManager entityManager;

    private static LocalDate d(String iso) {
        return LocalDate.parse(iso);
    }

    private static ConfiguracaoRotina config(Periodicidade p, Set<DayOfWeek> dias, String inicio, String fim) {
        return new ConfiguracaoRotina(p, 1, null, dias, null, false, false, d(inicio), fim == null ? null : d(fim), 2);
    }

    /** Cria um chamado pela API e o transforma em rotina "criada" em {@code hoje}. */
    private long criarRotina(ConfiguracaoRotina configuracao, String hoje) {
        long chamadoId = criarChamado(tokenAdmin(), criarProjeto(), "Rotina de teste", "MEDIA", null);
        QuarkusTransaction.requiringNew().run(() -> {
            Chamado chamado = entityManager.find(Chamado.class, chamadoId);
            chamado.tornarRotina();
            rotinas.persist(new Rotina(chamado, configuracao, d(hoje)));
        });
        return chamadoId;
    }

    private int sincronizar(long id, String hoje) {
        return QuarkusTransaction.requiringNew().call(() -> gerador.sincronizar(rotinas.findById(id), d(hoje)));
    }

    private List<String> estado(long id) {
        return QuarkusTransaction.requiringNew().call(() -> ocorrencias.listarDaRotina(id).reversed().stream()
                .map(o -> o.getPeriodoInicio() + ".." + o.getPrazo() + " " + o.getStatus())
                .toList());
    }

    private Usuario admin() {
        return entityManager.createQuery("from Usuario where email = ?1", Usuario.class)
                .setParameter(1, ADMIN_EMAIL).getSingleResult();
    }

    @Test
    void criaSoAtePeriodoAtualENadaAntesDaCriacao() {
        long id = criarRotina(config(Periodicidade.DIARIA, Set.of(), "2026-11-01", null), "2026-12-07");
        assertEquals(1, sincronizar(id, "2026-12-07"));
        assertEquals(List.of("2026-12-07..2026-12-07 PENDENTE"), estado(id));
    }

    @Test
    void inicioNoFuturoNaoCobraAntesDaDataDeInicio() {
        long id = criarRotina(config(Periodicidade.DIARIA, Set.of(), "2027-02-01", null), "2026-12-09");
        assertEquals(0, sincronizar(id, "2026-12-09"));
        assertEquals(0, sincronizar(id, "2027-01-31"));
        assertEquals(List.of(), estado(id));
        assertEquals(1, sincronizar(id, "2027-02-01"));
        assertEquals(List.of("2027-02-01..2027-02-01 PENDENTE"), estado(id));
    }

    @Test
    void idempotenteEMarcaNaoRealizadaQuandoOPrazoSeguintePassa() {
        long id = criarRotina(config(Periodicidade.DIARIA, Set.of(), "2026-12-07", null), "2026-12-07");
        sincronizar(id, "2026-12-07");
        assertEquals(0, sincronizar(id, "2026-12-07"));
        assertEquals(3, sincronizar(id, "2026-12-10"));
        assertEquals(0, sincronizar(id, "2026-12-10"));
        assertEquals(List.of(
                "2026-12-07..2026-12-07 NAO_REALIZADA",
                "2026-12-08..2026-12-08 NAO_REALIZADA",
                "2026-12-09..2026-12-09 PENDENTE", // atrasada: o prazo seguinte (hoje) ainda não passou
                "2026-12-10..2026-12-10 PENDENTE"), estado(id));
    }

    @Test
    void semanalEncadeiaOsPeriodos() {
        long id = criarRotina(config(Periodicidade.SEMANAL, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                "2026-12-01", null), "2026-12-03");
        sincronizar(id, "2026-12-03");
        sincronizar(id, "2026-12-08");
        assertEquals(List.of(
                "2026-12-03..2026-12-07 PENDENTE",
                "2026-12-08..2026-12-09 PENDENTE"), estado(id));
    }

    @Test
    void editarPeriodicidadeNaoReescreveOPassado() {
        long id = criarRotina(config(Periodicidade.SEMANAL, Set.of(DayOfWeek.FRIDAY), "2026-12-07", null), "2026-12-07");
        sincronizar(id, "2026-12-07");
        QuarkusTransaction.requiringNew().run(() -> {
            RotinaOcorrencia sexta = ocorrencias.listarDaRotina(id).get(0);
            sexta.concluir(admin(), d("2026-12-10"), "feito", null, Instant.now());
        });
        sincronizar(id, "2026-12-15");

        // Na quarta 16/12 passa a ser às quartas: a pendente de sexta 18/12 é recalculada.
        QuarkusTransaction.requiringNew().run(() -> {
            Rotina rotina = rotinas.findById(id);
            rotina.reconfigurar(config(Periodicidade.SEMANAL, Set.of(DayOfWeek.WEDNESDAY), "2026-12-07", null), d("2026-12-16"));
            gerador.recalcularPendentesFuturas(rotina, d("2026-12-16"));
        });
        assertEquals(List.of(
                "2026-12-07..2026-12-11 CONCLUIDA",
                "2026-12-16..2026-12-16 PENDENTE"), estado(id));
    }

    @Test
    void pausadaNaoGeraEAoRetomarRecomecaDoDia() {
        long id = criarRotina(config(Periodicidade.DIARIA, Set.of(), "2026-12-07", null), "2026-12-07");
        sincronizar(id, "2026-12-08");
        QuarkusTransaction.requiringNew().run(() -> {
            rotinas.findById(id).pausar(Instant.now());
            ocorrencias.removerPendentesAPartirDe(id, d("2026-12-08"));
        });
        assertEquals(0, sincronizar(id, "2026-12-11"));

        QuarkusTransaction.requiringNew().run(() -> rotinas.findById(id).retomar(d("2026-12-12")));
        sincronizar(id, "2026-12-13");
        assertEquals(List.of(
                "2026-12-07..2026-12-07 NAO_REALIZADA",
                "2026-12-12..2026-12-12 PENDENTE",
                "2026-12-13..2026-12-13 PENDENTE"), estado(id));
    }

    @Test
    void paraNaDataFim() {
        long id = criarRotina(config(Periodicidade.DIARIA, Set.of(), "2026-12-07", "2026-12-09"), "2026-12-07");
        sincronizar(id, "2026-12-20");
        assertEquals(3, estado(id).size());
        // O último período não tem prazo seguinte: depois da data de fim, fica não realizado.
        assertEquals("2026-12-09..2026-12-09 NAO_REALIZADA", estado(id).get(2));
    }

    @Test
    void execucoesSimultaneasNaoDuplicam() throws Exception {
        long id = criarRotina(config(Periodicidade.DIARIA, Set.of(), "2026-12-07", null), "2026-12-07");
        Callable<Integer> tarefa = () -> sincronizar(id, "2026-12-20");
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            int criadas = 0;
            for (Future<Integer> f : executor.invokeAll(List.of(tarefa, tarefa, tarefa, tarefa))) {
                criadas += f.get();
            }
            assertEquals(14, criadas);
        } finally {
            executor.shutdown();
        }
        assertEquals(14, estado(id).size());
    }
}
