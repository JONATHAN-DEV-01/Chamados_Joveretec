package br.com.joveretec.chamados.rotina;

import br.com.joveretec.chamados.ApiTeste.UsuarioTeste;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static br.com.joveretec.chamados.ApiTeste.como;
import static br.com.joveretec.chamados.ApiTeste.comoAdmin;
import static br.com.joveretec.chamados.ApiTeste.criarDesenvolvedor;
import static br.com.joveretec.chamados.ApiTeste.criarProjeto;
import static br.com.joveretec.chamados.rotina.RotinaTeste.cartaoDe;
import static br.com.joveretec.chamados.rotina.RotinaTeste.concluir;
import static br.com.joveretec.chamados.rotina.RotinaTeste.criarRotina;
import static br.com.joveretec.chamados.rotina.RotinaTeste.diaria;
import static br.com.joveretec.chamados.rotina.RotinaTeste.hoje;
import static br.com.joveretec.chamados.rotina.RotinaTeste.ocorrencia;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

/** Encerramento automático na data de fim e reativação (só admin). */
@QuarkusTest
class RotinaEncerramentoTest {

    private UsuarioTeste dev;
    private long projetoId;

    @BeforeEach
    void preparar() {
        hoje("2026-12-07");
        dev = criarDesenvolvedor();
        projetoId = criarProjeto();
    }

    private static Map<String, Object> diariaAte(String inicio, String fim) {
        Map<String, Object> c = diaria(inicio);
        c.put("dataFim", fim);
        return c;
    }

    private static void verificar() {
        given().header("X-Cron-Token", "token-de-teste").post("/api/rotinas/verificar-prazos").then().statusCode(200);
    }

    @Test
    void encerraQuandoAFimChegaEOUltimoPeriodoFoiResolvido() {
        long id = criarRotina(dev.token(), projetoId, "Até quarta", diariaAte("2026-12-07", "2026-12-09"));
        cartaoDe(projetoId, id).body("dataFim", equalTo("2026-12-09"));

        // Na data de fim, com o último período ainda pendente, continua aberta.
        hoje("2026-12-09");
        verificar();
        como(dev.token()).get("/api/chamados/{id}", id).then().body("status", equalTo("ABERTO"));

        // No dia seguinte, o último período fica não realizado e a rotina é encerrada pelo sistema.
        hoje("2026-12-10");
        verificar();
        como(dev.token()).get("/api/chamados/{id}", id).then().body("status", equalTo("CONCLUIDO"));
        comoAdmin().get("/api/rotinas/{id}/ocorrencias", id).then()
                .body("itens.status", contains("NAO_REALIZADA", "NAO_REALIZADA", "NAO_REALIZADA"));
        como(dev.token()).get("/api/chamados/{id}/historico", id).then()
                .body("itens.find { it.campo == 'ROTINA_ENCERRADA_AUTO' }.valorNovo", equalTo("Data de fim: 09/12/2026"))
                .body("itens.find { it.campo == 'ROTINA_ENCERRADA_AUTO' }.usuario", nullValue());
        comoAdmin().queryParam("projetoId", projetoId).get("/api/rotinas").then()
                .body("itens.id", not(hasItem((int) id)));
    }

    @Test
    void encerraNoProprioDiaDeFimSeTudoFoiFeito() {
        long id = criarRotina(dev.token(), projetoId, "Até terça", diariaAte("2026-12-07", "2026-12-08"));
        concluir(dev.token(), ocorrencia(id, "2026-12-07"), Map.of()).statusCode(200);
        verificar();
        como(dev.token()).get("/api/chamados/{id}", id).then().body("status", equalTo("ABERTO")); // fim ainda não chegou

        hoje("2026-12-08");
        concluir(dev.token(), ocorrencia(id, "2026-12-08"), Map.of()).statusCode(200);
        // A própria aba já aplica o encerramento (não espera o job).
        comoAdmin().queryParam("projetoId", projetoId).get("/api/rotinas").then()
                .body("itens.id", not(hasItem((int) id)));
        como(dev.token()).get("/api/chamados/{id}", id).then().body("status", equalTo("CONCLUIDO"));
    }

    @Test
    void reativarSoAdminESemPeriodosRetroativos() {
        long id = criarRotina(dev.token(), projetoId, "Reativável", diaria("2026-12-07"));
        comoAdmin().post("/api/rotinas/{id}/reativar", id).then().statusCode(409); // não está encerrada
        concluir(dev.token(), ocorrencia(id, "2026-12-07"), Map.of()).statusCode(200);
        como(dev.token()).post("/api/rotinas/{id}/encerrar", id).then().statusCode(200);

        hoje("2026-12-14");
        como(dev.token()).post("/api/rotinas/{id}/reativar", id).then().statusCode(403);
        comoAdmin().post("/api/rotinas/{id}/reativar", id).then().statusCode(200)
                .body("encerrada", equalTo(false))
                .body("configuracao.dataFim", nullValue())
                .body("cartao.situacao", equalTo("VENCE_HOJE"));
        como(dev.token()).get("/api/chamados/{id}", id).then().body("status", equalTo("ABERTO"));
        // Só o período de antes do encerramento e o de hoje: nada de 08 a 13/12.
        comoAdmin().get("/api/rotinas/{id}/ocorrencias", id).then()
                .body("itens.prazo", contains("2026-12-14", "2026-12-07"));
        como(dev.token()).get("/api/chamados/{id}/historico", id).then()
                .body("itens.campo", hasItem("ROTINA_REATIVADA"));
    }

    @Test
    void reativarRotinaEncerradaAutomaticamente() {
        long id = criarRotina(dev.token(), projetoId, "Fim automático", diariaAte("2026-12-07", "2026-12-07"));
        hoje("2026-12-09");
        verificar();
        como(dev.token()).get("/api/chamados/{id}", id).then().body("status", equalTo("CONCLUIDO"));

        comoAdmin().post("/api/rotinas/{id}/reativar", id).then().statusCode(200);
        verificar(); // sem data de fim, não volta a ser encerrada
        como(dev.token()).get("/api/chamados/{id}", id).then().body("status", equalTo("ABERTO"));
        comoAdmin().get("/api/rotinas/{id}/ocorrencias", id).then()
                .body("itens.prazo", contains("2026-12-09", "2026-12-07"));
    }

    @Test
    void reativarEmProjetoArquivadoFalha() {
        long id = criarRotina(dev.token(), projetoId, "Arquivada", diaria("2026-12-07"));
        como(dev.token()).post("/api/rotinas/{id}/encerrar", id).then().statusCode(200);
        comoAdmin().post("/api/projetos/{id}/arquivar", projetoId).then().statusCode(200);
        comoAdmin().post("/api/rotinas/{id}/reativar", id).then().statusCode(422);
    }
}
