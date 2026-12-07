package br.com.joveretec.chamados.rotina;

import br.com.joveretec.chamados.comum.tempo.Relogio;
import io.quarkus.test.junit.QuarkusMock;
import io.restassured.response.ValidatableResponse;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static br.com.joveretec.chamados.ApiTeste.como;
import static br.com.joveretec.chamados.ApiTeste.comoAdmin;

/** Atalhos dos testes de rotina. 07/12/2026 é uma segunda-feira. */
final class RotinaTeste {

    private RotinaTeste() {
    }

    /** Relógio com o "hoje" fixo (o fuso de Brasília não importa aqui). */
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

    /** Fixa o "hoje" do backend até o fim do teste atual. */
    static void hoje(String iso) {
        QuarkusMock.installMockForType(new RelogioFixo(LocalDate.parse(iso)), Relogio.class);
    }

    static Map<String, Object> semanal(String inicio, String... dias) {
        Map<String, Object> c = new HashMap<>();
        c.put("periodicidade", "SEMANAL");
        c.put("diasDaSemana", List.of(dias));
        c.put("dataInicio", inicio);
        return c;
    }

    static Map<String, Object> diaria(String inicio) {
        Map<String, Object> c = new HashMap<>();
        c.put("periodicidade", "DIARIA");
        c.put("dataInicio", inicio);
        return c;
    }

    static Map<String, Object> corpoDeRotina(long projetoId, String titulo, Map<String, Object> configuracao,
                                             Long responsavelId) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("projetoId", projetoId);
        corpo.put("titulo", titulo);
        corpo.put("descricao", "Descrição de " + titulo);
        corpo.put("urgencia", "MEDIA");
        corpo.put("responsavelIds", responsavelId == null ? List.of() : List.of(responsavelId));
        corpo.put("tipo", "ROTINA");
        corpo.put("rotina", configuracao);
        return corpo;
    }

    static long criarRotina(String token, long projetoId, String titulo, Map<String, Object> configuracao) {
        Integer id = como(token).body(corpoDeRotina(projetoId, titulo, configuracao, null))
                .post("/api/chamados")
                .then().statusCode(201)
                .extract().path("id");
        return id.longValue();
    }

    static ValidatableResponse cartaoDe(long projetoId, long rotinaId) {
        return comoAdmin().queryParam("projetoId", projetoId).get("/api/rotinas")
                .then().statusCode(200).rootPath("itens.find { it.id == " + rotinaId + " }");
    }

    /** Id da ocorrência da rotina com o prazo informado. */
    static long ocorrencia(long rotinaId, String prazo) {
        Integer id = comoAdmin().queryParam("tamanho", 100).get("/api/rotinas/{id}/ocorrencias", rotinaId)
                .then().statusCode(200)
                .extract().path("itens.find { it.prazo == '" + prazo + "' }.id");
        if (id == null) {
            throw new AssertionError("Sem ocorrência com prazo " + prazo);
        }
        return id.longValue();
    }

    static ValidatableResponse concluir(String token, long ocorrenciaId, Map<String, Object> corpo) {
        return como(token).body(corpo).post("/api/rotinas/ocorrencias/{id}/concluir", ocorrenciaId).then();
    }
}
