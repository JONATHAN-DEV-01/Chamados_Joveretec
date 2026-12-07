package br.com.joveretec.chamados.rotina;

import br.com.joveretec.chamados.ApiTeste.UsuarioTeste;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static br.com.joveretec.chamados.ApiTeste.como;
import static br.com.joveretec.chamados.ApiTeste.comoAdmin;
import static br.com.joveretec.chamados.ApiTeste.criarChamado;
import static br.com.joveretec.chamados.ApiTeste.criarDesenvolvedor;
import static br.com.joveretec.chamados.ApiTeste.criarProjeto;
import static br.com.joveretec.chamados.rotina.RotinaTeste.corpoDeRotina;
import static br.com.joveretec.chamados.rotina.RotinaTeste.diaria;
import static br.com.joveretec.chamados.rotina.RotinaTeste.hoje;
import static br.com.joveretec.chamados.rotina.RotinaTeste.semanal;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

/** Dashboard: rotinas fora dos gráficos de chamados e o card "Minhas rotinas". */
@QuarkusTest
class RotinaDashboardTest {

    private UsuarioTeste dev;
    private UsuarioTeste outroDev;
    private long projetoId;

    @BeforeEach
    void preparar() {
        hoje("2026-12-07");
        dev = criarDesenvolvedor();
        outroDev = criarDesenvolvedor();
        projetoId = criarProjeto();
        criarChamado(dev.token(), projetoId, "Pontual", "ALTA", dev.id());
    }

    private long rotina(String titulo, java.util.Map<String, Object> configuracao, Long responsavelId) {
        Integer id = como(dev.token()).body(corpoDeRotina(projetoId, titulo, configuracao, responsavelId))
                .post("/api/chamados").then().statusCode(201).extract().path("id");
        return id.longValue();
    }

    @Test
    void rotinasNaoEntramNosGraficosDeChamados() {
        rotina("Backup", diaria("2026-12-07"), dev.id());
        rotina("Relatório", semanal("2026-12-07", "FRIDAY"), null);

        como(dev.token()).queryParam("projetoId", projetoId).get("/api/dashboard/por-status")
                .then().statusCode(200).body("find { it.status == 'ABERTO' }.total", equalTo(1));
        como(dev.token()).queryParam("projetoId", projetoId).get("/api/dashboard/por-urgencia")
                .then().statusCode(200).body("find { it.urgencia == 'MEDIA' }.total", equalTo(0));
        como(dev.token()).queryParam("projetoId", projetoId).get("/api/dashboard/por-desenvolvedor")
                .then().statusCode(200)
                .body("find { it.usuario.id == " + dev.id() + " }.abertos",
                        equalTo(1));
        como(dev.token()).queryParam("projetoId", projetoId).get("/api/dashboard/meus-chamados")
                .then().statusCode(200).body("total", equalTo(1));
        como(dev.token()).queryParam("projetoId", projetoId).get("/api/dashboard/tempos")
                .then().statusCode(200).body("abertosHaMaisTempo.chamado.titulo", contains("Pontual"));
    }

    @Test
    void minhasRotinasTrazSoAsDoUsuarioDasMaisUrgentesParaAsMenos() {
        rotina("Relatório", semanal("2026-12-07", "FRIDAY"), dev.id());
        rotina("Backup", diaria("2026-12-07"), dev.id());
        rotina("Sem responsável", diaria("2026-12-07"), null);
        rotina("Do outro", diaria("2026-12-07"), outroDev.id());

        como(dev.token()).queryParam("projetoId", projetoId).get("/api/rotinas/minhas")
                .then().statusCode(200)
                .body("total", equalTo(2))
                .body("comPendencia", equalTo(0))
                .body("itens.titulo", contains("Backup", "Relatório"))
                .body("itens[0].situacao", equalTo("VENCE_HOJE"));

        // Sem projeto: todos os projetos não arquivados.
        long outroProjeto = criarProjeto();
        como(dev.token()).body(corpoDeRotina(outroProjeto, "Em outro projeto", diaria("2026-12-07"), dev.id()))
                .post("/api/chamados").then().statusCode(201);
        como(dev.token()).get("/api/rotinas/minhas").then().statusCode(200).body("total", equalTo(3));

        comoAdmin().post("/api/projetos/{id}/arquivar", outroProjeto).then().statusCode(200);
        como(dev.token()).get("/api/rotinas/minhas").then().statusCode(200).body("itens", hasSize(2));
        given().get("/api/rotinas/minhas").then().statusCode(401);
    }
}
