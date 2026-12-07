package br.com.joveretec.chamados.notificacao;

import br.com.joveretec.chamados.ApiTeste.UsuarioTeste;
import br.com.joveretec.chamados.comum.tempo.Relogio;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static br.com.joveretec.chamados.ApiTeste.como;
import static br.com.joveretec.chamados.ApiTeste.comoAdmin;
import static br.com.joveretec.chamados.ApiTeste.criarDesenvolvedor;
import static br.com.joveretec.chamados.ApiTeste.criarProjeto;
import static io.restassured.RestAssured.given;
import static br.com.joveretec.chamados.ApiTeste.tokenAdmin;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;

/** Avisos do sino gerados pela verificação de prazos das rotinas. 07/12/2026 é segunda. */
@QuarkusTest
class NotificacaoResourceTest {

    private UsuarioTeste dev;
    private long projetoId;

    static final class RelogioFixo extends Relogio {
        private final LocalDate hoje;

        RelogioFixo(LocalDate hoje) {
            this.hoje = hoje;
        }

        @Override
        public LocalDate hoje() {
            return hoje;
        }
    }

    private static void hoje(String iso) {
        QuarkusMock.installMockForType(new RelogioFixo(LocalDate.parse(iso)), Relogio.class);
    }

    private static void verificar() {
        given().header("X-Cron-Token", "token-de-teste").post("/api/rotinas/verificar-prazos").then().statusCode(200);
    }

    @BeforeEach
    void preparar() {
        hoje("2026-12-07");
        dev = criarDesenvolvedor();
        projetoId = criarProjeto();
    }

    private long criarRotina(String titulo, Map<String, Object> configuracao, Long responsavelId) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("projetoId", projetoId);
        corpo.put("titulo", titulo);
        corpo.put("descricao", "x");
        corpo.put("urgencia", "MEDIA");
        corpo.put("responsavelIds", responsavelId == null ? List.of() : List.of(responsavelId));
        corpo.put("tipo", "ROTINA");
        corpo.put("rotina", configuracao);
        Integer id = como(dev.token()).body(corpo).post("/api/chamados").then().statusCode(201).extract().path("id");
        return id.longValue();
    }

    /** Toda quarta (prazo 09/12), avisando com 2 dias de antecedência. */
    private static Map<String, Object> quartas(int antecedencia) {
        Map<String, Object> c = new HashMap<>();
        c.put("periodicidade", "SEMANAL");
        c.put("diasDaSemana", List.of("WEDNESDAY"));
        c.put("dataInicio", "2026-12-07");
        c.put("diasAvisoAntecedencia", antecedencia);
        return c;
    }

    private static JsonPath caixa(String token) {
        return como(token).get("/api/notificacoes").then().statusCode(200).extract().jsonPath();
    }

    private static List<String> tiposDoChamado(JsonPath caixa, long chamadoId) {
        return caixa.getList("itens.findAll { it.chamadoId == " + chamadoId + " }.tipo");
    }

    @Test
    void avisaProximaUmaVezVenceHojeEAtrasadaEmDiasAlternados() {
        long id = criarRotina("Relatório", quartas(2), dev.id());

        verificar();
        verificar(); // idempotente
        hoje("2026-12-08");
        verificar(); // mesmo período: não repete o "vence em breve"
        assertThat(tiposDoChamado(caixa(dev.token()), id), contains("PROXIMA"));

        hoje("2026-12-09");
        verificar();
        hoje("2026-12-10");
        verificar();
        hoje("2026-12-11");
        verificar(); // 2º dia de atraso: sem aviso
        hoje("2026-12-12");
        verificar();

        JsonPath caixa = caixa(dev.token());
        assertThat(tiposDoChamado(caixa, id), contains("ATRASADA", "ATRASADA", "VENCE_HOJE", "PROXIMA"));
        assertThat(caixa.getList("itens.findAll { it.chamadoId == " + id + " }.mensagem", String.class),
                contains("Atrasada há 3 dias (prazo 09/12/2026).", "Atrasada há 1 dia (prazo 09/12/2026).",
                        "Vence hoje (09/12/2026).", "Vence em 2 dias (09/12/2026)."));
        assertThat(caixa.getLong("naoLidas"), equalTo(4L));
    }

    @Test
    void semResponsavelAvisaOsAdministradores() {
        long id = criarRotina("Sem dono", quartas(2), null);
        verificar();
        assertThat(tiposDoChamado(caixa(dev.token()), id), empty());
        assertThat(tiposDoChamado(caixa(tokenAdmin()), id), contains("PROXIMA"));
    }

    @Test
    void periodoConcluidoParaDeAvisarESaiDasNaoLidas() {
        long id = criarRotina("Backup", quartas(2), dev.id());
        verificar();
        assertThat(caixa(dev.token()).getLong("naoLidas"), equalTo(1L));

        Integer ocorrencia = comoAdmin().get("/api/rotinas/{id}/ocorrencias", id).then().statusCode(200)
                .extract().path("itens.find { it.prazo == '2026-12-09' }.id");
        como(dev.token()).body(Map.of()).post("/api/rotinas/ocorrencias/{id}/concluir", ocorrencia).then().statusCode(200);

        hoje("2026-12-09");
        verificar();
        JsonPath caixa = caixa(dev.token());
        assertThat(tiposDoChamado(caixa, id), contains("PROXIMA"));
        assertThat(caixa.getBoolean("itens.find { it.chamadoId == " + id + " }.resolvida"), equalTo(true));
        assertThat(caixa.getLong("naoLidas"), equalTo(0L));
    }

    @Test
    void rotinaPausadaNaoAvisa() {
        long id = criarRotina("Pausada", quartas(2), dev.id());
        como(dev.token()).post("/api/rotinas/{id}/pausar", id).then().statusCode(200);
        verificar();
        assertThat(tiposDoChamado(caixa(dev.token()), id), empty());
    }

    @Test
    void marcaComoLidaUmaOuTodasESoAsProprias() {
        long a = criarRotina("A", quartas(2), dev.id());
        long b = criarRotina("B", quartas(2), dev.id());
        verificar();
        JsonPath caixa = caixa(dev.token());
        assertThat(caixa.getLong("naoLidas"), equalTo(2L));
        long idA = caixa.getLong("itens.find { it.chamadoId == " + a + " }.id");

        UsuarioTeste outro = criarDesenvolvedor();
        como(outro.token()).post("/api/notificacoes/{id}/lida", idA).then().statusCode(404);

        como(dev.token()).post("/api/notificacoes/{id}/lida", idA).then().statusCode(204);
        caixa = caixa(dev.token());
        assertThat(caixa.getLong("naoLidas"), equalTo(1L));
        assertThat(caixa.getBoolean("itens.find { it.chamadoId == " + a + " }.lida"), equalTo(true));
        assertThat(caixa.getBoolean("itens.find { it.chamadoId == " + b + " }.lida"), equalTo(false));

        como(dev.token()).post("/api/notificacoes/lidas").then().statusCode(204);
        assertThat(caixa(dev.token()).getLong("naoLidas"), equalTo(0L));
    }

    @Test
    void abrirOSinoNoDiaSeguinteFazOCatchUpSemPrecisarDoJob() {
        hoje("2026-12-28");
        long id = criarRotina("Catch-up", quartas(1), dev.id()); // prazo 30/12, avisa a partir de 29/12
        assertThat(tiposDoChamado(caixa(dev.token()), id), empty());

        hoje("2026-12-29");
        assertThat(tiposDoChamado(caixa(dev.token()), id), contains("PROXIMA"));
    }

    @Test
    void semLoginNaoAcessa() {
        given().get("/api/notificacoes").then().statusCode(401);
    }
}
