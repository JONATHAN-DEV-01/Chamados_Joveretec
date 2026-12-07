package br.com.joveretec.chamados.rotina;

import br.com.joveretec.chamados.ApiTeste.UsuarioTeste;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static br.com.joveretec.chamados.ApiTeste.como;
import static br.com.joveretec.chamados.ApiTeste.comoAdmin;
import static br.com.joveretec.chamados.ApiTeste.criarChamado;
import static br.com.joveretec.chamados.ApiTeste.criarDesenvolvedor;
import static br.com.joveretec.chamados.ApiTeste.criarProjeto;
import static br.com.joveretec.chamados.rotina.RotinaTeste.concluir;
import static br.com.joveretec.chamados.rotina.RotinaTeste.corpoDeRotina;
import static br.com.joveretec.chamados.rotina.RotinaTeste.criarRotina;
import static br.com.joveretec.chamados.rotina.RotinaTeste.diaria;
import static br.com.joveretec.chamados.rotina.RotinaTeste.hoje;
import static br.com.joveretec.chamados.rotina.RotinaTeste.ocorrencia;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;

/**
 * Permissões das rotinas, validadas no backend: todos os perfis veem e alteram; desfazer é só de
 * quem concluiu ou de admin; projeto arquivado bloqueia tudo; o cron usa token próprio.
 */
@QuarkusTest
class RotinaPermissoesTest {

    private static final String ARQUIVADO = "O projeto está arquivado e não aceita alterações em rotinas.";

    private UsuarioTeste dev;
    private UsuarioTeste outroDev;
    private long projetoId;

    @BeforeEach
    void preparar() {
        hoje("2026-12-07");
        dev = criarDesenvolvedor();
        outroDev = criarDesenvolvedor();
        projetoId = criarProjeto();
    }

    @Test
    void semLoginNadaResponde() {
        given().queryParam("projetoId", projetoId).get("/api/rotinas").then().statusCode(401);
        given().get("/api/rotinas/1").then().statusCode(401);
        given().contentType("application/json").body(diaria("2026-12-07")).post("/api/rotinas/previsao")
                .then().statusCode(401);
        given().contentType("application/json").body(Map.of()).post("/api/rotinas/ocorrencias/1/concluir")
                .then().statusCode(401);
    }

    @Test
    void desenvolvedorFazTudoExcetoDesfazerOQueOutroConcluiu() {
        long id = criarRotina(dev.token(), projetoId, "Compartilhada", diaria("2026-12-07"));
        long hojeId = ocorrencia(id, "2026-12-07");
        concluir(dev.token(), hojeId, Map.of()).statusCode(200);

        como(outroDev.token()).post("/api/rotinas/ocorrencias/{id}/reabrir", hojeId).then().statusCode(403)
                .body("mensagem", equalTo("Só quem concluiu ou pulou este período, ou um administrador, pode desfazer."));
        comoAdmin().post("/api/rotinas/ocorrencias/{id}/reabrir", hojeId).then().statusCode(200);

        // O pulo segue a mesma regra.
        como(dev.token()).body(Map.of("justificativa", "Feriado"))
                .post("/api/rotinas/ocorrencias/{id}/pular", hojeId).then().statusCode(200);
        como(outroDev.token()).post("/api/rotinas/ocorrencias/{id}/reabrir", hojeId).then().statusCode(403);
        como(dev.token()).post("/api/rotinas/ocorrencias/{id}/reabrir", hojeId).then().statusCode(200);

        // Os demais perfis concluem, pausam e retomam rotinas de outras pessoas.
        concluir(outroDev.token(), hojeId, Map.of()).statusCode(200);
        como(outroDev.token()).post("/api/rotinas/{id}/pausar", id).then().statusCode(200);
        como(outroDev.token()).post("/api/rotinas/{id}/retomar", id).then().statusCode(200);
    }

    @Test
    void projetoArquivadoBloqueiaTodasAsAcoes() {
        long ativa = criarRotina(dev.token(), projetoId, "Ativa", diaria("2026-12-07"));
        long pausada = criarRotina(dev.token(), projetoId, "Pausada", diaria("2026-12-07"));
        long pontual = criarChamado(dev.token(), projetoId, "Pontual", "MEDIA", null);
        long concluida = ocorrencia(pausada, "2026-12-07");
        concluir(dev.token(), concluida, Map.of()).statusCode(200);
        como(dev.token()).post("/api/rotinas/{id}/pausar", pausada).then().statusCode(200);
        long pendente = ocorrencia(ativa, "2026-12-07");
        int versao = comoAdmin().get("/api/rotinas/{id}", ativa).then().extract().path("versao");

        comoAdmin().post("/api/projetos/{id}/arquivar", projetoId).then().statusCode(200);

        // Leitura continua liberada.
        como(dev.token()).queryParam("projetoId", projetoId).get("/api/rotinas").then().statusCode(200)
                .body("total", equalTo(2));
        como(dev.token()).get("/api/rotinas/{id}", ativa).then().statusCode(200);

        como(dev.token()).body(corpoDeRotina(projetoId, "Nova", diaria("2026-12-07"), null))
                .post("/api/chamados").then().statusCode(422);
        como(dev.token()).body(diaria("2026-12-07")).post("/api/chamados/{id}/converter-em-rotina", pontual)
                .then().statusCode(422);
        como(dev.token()).body(Map.of("configuracao", diaria("2026-12-07"), "versao", versao))
                .put("/api/rotinas/{id}", ativa).then().statusCode(422).body("mensagem", equalTo(ARQUIVADO));
        como(dev.token()).post("/api/rotinas/{id}/pausar", ativa).then().statusCode(422).body("mensagem", equalTo(ARQUIVADO));
        como(dev.token()).post("/api/rotinas/{id}/retomar", pausada).then().statusCode(422).body("mensagem", equalTo(ARQUIVADO));
        como(dev.token()).post("/api/rotinas/{id}/encerrar", ativa).then().statusCode(422).body("mensagem", equalTo(ARQUIVADO));
        concluir(dev.token(), pendente, Map.of()).statusCode(422).body("mensagem", equalTo(ARQUIVADO));
        como(dev.token()).body(Map.of("justificativa", "x")).post("/api/rotinas/ocorrencias/{id}/pular", pendente)
                .then().statusCode(422).body("mensagem", equalTo(ARQUIVADO));
        // Nem o admin desfaz em projeto arquivado.
        comoAdmin().post("/api/rotinas/ocorrencias/{id}/reabrir", concluida).then().statusCode(422)
                .body("mensagem", equalTo(ARQUIVADO));
    }

    @Test
    void verificarPrazosExigeTokenOuAdmin() {
        criarRotina(dev.token(), projetoId, "Para o cron", diaria("2026-12-07"));
        String url = "/api/rotinas/verificar-prazos";

        given().post(url).then().statusCode(401);
        given().header("X-Cron-Token", "token-errado").post(url).then().statusCode(403)
                .body("mensagem", equalTo("Token de verificação inválido."));
        como(dev.token()).post(url).then().statusCode(403);
        como(dev.token()).header("X-Cron-Token", "token-errado").post(url).then().statusCode(403);

        given().header("X-Cron-Token", "token-de-teste").post(url).then().statusCode(200)
                .body("dia", equalTo("2026-12-07"))
                .body("rotinasVerificadas", greaterThanOrEqualTo(1))
                .body("falhas", equalTo(0));
        // Idempotente: a segunda execução no mesmo dia não cria nada.
        given().header("X-Cron-Token", "token-de-teste").post(url).then().statusCode(200)
                .body("ocorrenciasCriadas", equalTo(0));
        comoAdmin().post(url).then().statusCode(200);
    }

    @Test
    void verificarPrazosGeraOsDiasQueFaltam() {
        long id = criarRotina(dev.token(), projetoId, "Dias atrasados", diaria("2026-12-07"));
        hoje("2026-12-10");
        given().header("X-Cron-Token", "token-de-teste").post("/api/rotinas/verificar-prazos").then().statusCode(200)
                .body("ocorrenciasCriadas", greaterThanOrEqualTo(3));
        comoAdmin().get("/api/rotinas/{id}/ocorrencias", id).then()
                .body("totalItens", equalTo(4))
                .body("itens[3].status", equalTo("NAO_REALIZADA"));
    }
}
