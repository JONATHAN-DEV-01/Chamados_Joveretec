package br.com.joveretec.chamados.rotina;

import br.com.joveretec.chamados.ApiTeste.UsuarioTeste;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static br.com.joveretec.chamados.ApiTeste.como;
import static br.com.joveretec.chamados.ApiTeste.comoAdmin;
import static br.com.joveretec.chamados.ApiTeste.criarChamado;
import static br.com.joveretec.chamados.ApiTeste.criarDesenvolvedor;
import static br.com.joveretec.chamados.ApiTeste.criarProjeto;
import static br.com.joveretec.chamados.rotina.RotinaTeste.cartaoDe;
import static br.com.joveretec.chamados.rotina.RotinaTeste.concluir;
import static br.com.joveretec.chamados.rotina.RotinaTeste.corpoDeRotina;
import static br.com.joveretec.chamados.rotina.RotinaTeste.criarRotina;
import static br.com.joveretec.chamados.rotina.RotinaTeste.diaria;
import static br.com.joveretec.chamados.rotina.RotinaTeste.hoje;
import static br.com.joveretec.chamados.rotina.RotinaTeste.ocorrencia;
import static br.com.joveretec.chamados.rotina.RotinaTeste.semanal;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

/** API das rotinas: criação, aba, ações nos períodos, configuração e conversão. */
@QuarkusTest
class RotinaResourceTest {

    private UsuarioTeste dev;
    private long projetoId;

    @BeforeEach
    void preparar() {
        hoje("2026-12-07");
        dev = criarDesenvolvedor();
        projetoId = criarProjeto();
    }

    @Test
    void criaRotinaForaDaFilaComRotuloEHistorico() {
        long pontual = criarChamado(dev.token(), projetoId, "Pontual", "MEDIA", null);
        long id = criarRotina(dev.token(), projetoId, "Backup", semanal("2026-12-07", "MONDAY", "WEDNESDAY"));

        como(dev.token()).get("/api/chamados/{id}", id).then().statusCode(200)
                .body("tipo", equalTo("ROTINA"))
                .body("posicao", nullValue())
                .body("status", equalTo("ABERTO"))
                .body("periodicidade", equalTo("Semanal · seg/qua"));
        // A fila (ordem POSICAO) nunca tem rotinas; a lista geral tem, com filtro por tipo.
        como(dev.token()).queryParam("projetoId", projetoId).queryParam("ordem", "POSICAO").get("/api/chamados")
                .then().body("itens.id", contains((int) pontual));
        como(dev.token()).queryParam("projetoId", projetoId).queryParam("tipo", "ROTINA").get("/api/chamados")
                .then().body("itens.id", contains((int) id))
                .body("itens[0].periodicidade", equalTo("Semanal · seg/qua"));
        como(dev.token()).get("/api/chamados/{id}/historico", id).then()
                .body("itens.campo", hasItem("ROTINA_CRIADA"))
                .body("itens.find { it.campo == 'ROTINA_CRIADA' }.valorNovo",
                        equalTo("Toda segunda e quarta, a partir de 07/12/2026"));
    }

    @Test
    void validacoesDaCriacao() {
        Map<String, Object> semPeriodicidade = corpoDeRotina(projetoId, "Sem", diaria("2026-12-07"), null);
        semPeriodicidade.remove("rotina");
        como(dev.token()).body(semPeriodicidade).post("/api/chamados").then().statusCode(400)
                .body("mensagem", containsString("periodicidade"));

        como(dev.token()).body(corpoDeRotina(projetoId, "Sem dia", semanal("2026-12-07"), null))
                .post("/api/chamados").then().statusCode(400)
                .body("mensagem", containsString("marque pelo menos um dia da semana"));

        Map<String, Object> fimAntes = diaria("2026-12-10");
        fimAntes.put("dataFim", "2026-12-09");
        como(dev.token()).body(corpoDeRotina(projetoId, "Fim antes", fimAntes, null))
                .post("/api/chamados").then().statusCode(400)
                .body("mensagem", containsString("data de fim não pode ser anterior à data de início"));

        Map<String, Object> antecedencia = diaria("2026-12-07");
        antecedencia.put("diasAvisoAntecedencia", 61);
        como(dev.token()).body(corpoDeRotina(projetoId, "Antecedência", antecedencia, null))
                .post("/api/chamados").then().statusCode(400);
        // Nada foi criado pela metade.
        como(dev.token()).queryParam("projetoId", projetoId).get("/api/rotinas").then().body("total", equalTo(0));
    }

    @Test
    void cartaoAcompanhaOPeriodo() {
        Map<String, Object> config = semanal("2026-12-07", "FRIDAY");
        long id = criarRotina(dev.token(), projetoId, "Relatório semanal", config);

        cartaoDe(projetoId, id).body("situacao", equalTo("EM_DIA")).body("diasParaPrazo", equalTo(4))
                .body("progresso", equalTo(20)).body("ocorrenciaAtual.prazo", equalTo("2026-12-11"))
                .body("rotulo", equalTo("Semanal · sex"));
        hoje("2026-12-09");
        cartaoDe(projetoId, id).body("situacao", equalTo("PROXIMA")).body("diasParaPrazo", equalTo(2));
        hoje("2026-12-11");
        cartaoDe(projetoId, id).body("situacao", equalTo("VENCE_HOJE"));
        hoje("2026-12-12");
        cartaoDe(projetoId, id).body("situacao", equalTo("ATRASADA")).body("diasParaPrazo", equalTo(-1))
                .body("progresso", equalTo(100));
        comoAdmin().queryParam("projetoId", projetoId).get("/api/rotinas").then().body("comPendencia", equalTo(1));

        concluir(dev.token(), ocorrencia(id, "2026-12-11"), Map.of("observacao", "Enviado")).statusCode(200)
                .body("situacao", equalTo("EM_DIA"))
                .body("ultimaConclusao.status", equalTo("CONCLUIDA_COM_ATRASO"))
                .body("ultimaConclusao.concluidaPor.nome", equalTo(dev.nome()))
                .body("trilha", contains("CONCLUIDA_COM_ATRASO"))
                .body("aderencia", equalTo(100))
                .body("proximoPrazo", equalTo("2026-12-18"));
    }

    @Test
    void naoRealizadaContinuaSinalizadaAteSerResolvida() {
        long id = criarRotina(dev.token(), projetoId, "Conferir caixa", diaria("2026-12-07"));
        hoje("2026-12-10");
        cartaoDe(projetoId, id).body("situacao", equalTo("ATRASADA")).body("naoRealizadas", equalTo(2))
                .body("ocorrenciaAtual.prazo", equalTo("2026-12-09"))
                .body("trilha", contains("NAO_REALIZADA", "NAO_REALIZADA", "PENDENTE"))
                .body("aderencia", equalTo(0));

        concluir(dev.token(), ocorrencia(id, "2026-12-09"), Map.of()).statusCode(200)
                .body("situacao", equalTo("NAO_REALIZADA")) // ainda há 2 períodos não realizados
                .body("ocorrenciaAtual.prazo", equalTo("2026-12-10"));

        como(dev.token()).body(Map.of("justificativa", "Feriado"))
                .post("/api/rotinas/ocorrencias/{id}/pular", ocorrencia(id, "2026-12-08")).then().statusCode(200)
                .body("naoRealizadas", equalTo(1));
        concluir(dev.token(), ocorrencia(id, "2026-12-07"), Map.of("dataExecucao", "2026-12-10")).statusCode(200)
                .body("situacao", equalTo("VENCE_HOJE"))
                .body("naoRealizadas", equalTo(0))
                .body("trilha", contains("CONCLUIDA_COM_ATRASO", "NAO_APLICAVEL", "CONCLUIDA_COM_ATRASO"))
                .body("aderencia", equalTo(100));
    }

    @Test
    void validacoesDaConclusao() {
        long id = criarRotina(dev.token(), projetoId, "Validar", semanal("2026-12-07", "FRIDAY"));
        long sexta = ocorrencia(id, "2026-12-11");
        concluir(dev.token(), sexta, Map.of("dataExecucao", "2026-12-08")).statusCode(400)
                .body("mensagem", containsString("futuro"));
        concluir(dev.token(), sexta, Map.of("dataExecucao", "2026-12-06")).statusCode(400)
                .body("mensagem", containsString("início do período (07/12/2026)"));
        concluir(dev.token(), sexta, Map.of("linkEvidencia", "ftp://x")).statusCode(400)
                .body("mensagem", containsString("http"));
        como(dev.token()).body(Map.of("justificativa", " "))
                .post("/api/rotinas/ocorrencias/{id}/pular", sexta).then().statusCode(400);

        concluir(dev.token(), sexta, Map.of("linkEvidencia", "https://drive/x", "observacao", "ok")).statusCode(200)
                .body("ultimaConclusao.linkEvidencia", equalTo("https://drive/x"))
                .body("ultimaConclusao.status", equalTo("CONCLUIDA"));
        concluir(dev.token(), sexta, Map.of()).statusCode(409);
    }

    @Test
    void desfazerVoltaOPeriodoEFicaNoHistorico() {
        long id = criarRotina(dev.token(), projetoId, "Desfazer", diaria("2026-12-07"));
        long segunda = ocorrencia(id, "2026-12-07");
        concluir(dev.token(), segunda, Map.of()).statusCode(200);

        como(dev.token()).post("/api/rotinas/ocorrencias/{id}/reabrir", segunda).then().statusCode(200)
                .body("situacao", equalTo("VENCE_HOJE"))
                .body("ocorrenciaAtual.id", equalTo((int) segunda))
                .body("ultimaConclusao", nullValue());
        como(dev.token()).post("/api/rotinas/ocorrencias/{id}/reabrir", segunda).then().statusCode(409);
        como(dev.token()).get("/api/chamados/{id}/historico", id).then()
                .body("itens.campo", hasItem("OCORRENCIA_CONCLUIDA"))
                .body("itens.campo", hasItem("OCORRENCIA_REABERTA"));
    }

    @Test
    void reabrirDepoisDoPrazoSeguinteVoltaComoNaoRealizada() {
        long id = criarRotina(dev.token(), projetoId, "Reabrir antiga", diaria("2026-12-07"));
        long segunda = ocorrencia(id, "2026-12-07");
        concluir(dev.token(), segunda, Map.of()).statusCode(200);
        hoje("2026-12-09");
        cartaoDe(projetoId, id).body("situacao", equalTo("ATRASADA")); // a de 08/12
        como(dev.token()).post("/api/rotinas/ocorrencias/{id}/reabrir", segunda).then().statusCode(200)
                .body("naoRealizadas", equalTo(1));
    }

    @Test
    void editarPeriodicidadeRecalculaSoAsPendentesFuturas() {
        long id = criarRotina(dev.token(), projetoId, "Editar", semanal("2026-12-07", "MONDAY", "FRIDAY"));
        concluir(dev.token(), ocorrencia(id, "2026-12-07"), Map.of()).statusCode(200);
        hoje("2026-12-08");
        int versao = comoAdmin().get("/api/rotinas/{id}", id).then().statusCode(200)
                .body("proximas", contains("2026-12-11", "2026-12-14", "2026-12-18", "2026-12-21", "2026-12-25"))
                .extract().path("versao");

        Map<String, Object> corpo = new HashMap<>();
        corpo.put("configuracao", semanal("2026-12-07", "WEDNESDAY"));
        corpo.put("versao", versao + 1);
        como(dev.token()).body(corpo).put("/api/rotinas/{id}", id).then().statusCode(409);

        corpo.put("versao", versao);
        como(dev.token()).body(corpo).put("/api/rotinas/{id}", id).then().statusCode(200)
                .body("frase", equalTo("Toda quarta, a partir de 07/12/2026"))
                .body("cartao.rotulo", equalTo("Semanal · qua"))
                .body("cartao.ocorrenciaAtual.prazo", equalTo("2026-12-09"))
                .body("proximas[0]", equalTo("2026-12-09"));
        comoAdmin().get("/api/rotinas/{id}/ocorrencias", id).then()
                .body("itens.prazo", contains("2026-12-09", "2026-12-07"))
                .body("itens[1].status", equalTo("CONCLUIDA"));
        como(dev.token()).get("/api/chamados/{id}/historico", id).then()
                .body("itens.campo", hasItem("ROTINA_PERIODICIDADE"));

        // Data de fim no passado não é aceita na edição.
        Map<String, Object> passado = semanal("2026-12-07", "WEDNESDAY");
        passado.put("dataFim", "2026-12-07");
        corpo.put("configuracao", passado);
        corpo.put("versao", comoAdmin().get("/api/rotinas/{id}", id).then().extract().path("versao"));
        como(dev.token()).body(corpo).put("/api/rotinas/{id}", id).then().statusCode(400)
                .body("mensagem", containsString("Encerrar"));
    }

    @Test
    void pausarRetomarEEncerrar() {
        long id = criarRotina(dev.token(), projetoId, "Pausável", diaria("2026-12-07"));
        como(dev.token()).post("/api/rotinas/{id}/pausar", id).then().statusCode(200)
                .body("cartao.situacao", equalTo("PAUSADA"))
                .body("cartao.ativa", equalTo(false))
                .body("proximas", equalTo(List.of()));
        como(dev.token()).post("/api/rotinas/{id}/pausar", id).then().statusCode(409);

        hoje("2026-12-10");
        como(dev.token()).post("/api/rotinas/{id}/retomar", id).then().statusCode(200)
                .body("cartao.situacao", equalTo("VENCE_HOJE"))
                .body("cartao.naoRealizadas", equalTo(0));
        comoAdmin().get("/api/rotinas/{id}/ocorrencias", id).then().body("itens.prazo", contains("2026-12-10"));

        como(dev.token()).post("/api/rotinas/{id}/encerrar", id).then().statusCode(200)
                .body("encerrada", equalTo(true));
        como(dev.token()).get("/api/chamados/{id}", id).then().body("status", equalTo("CONCLUIDO"));
        comoAdmin().queryParam("projetoId", projetoId).get("/api/rotinas").then()
                .body("itens.id", not(hasItem((int) id)));
        como(dev.token()).post("/api/rotinas/{id}/pausar", id).then().statusCode(422);
        como(dev.token()).get("/api/chamados/{id}/historico", id).then()
                .body("itens.campo", hasItem("ROTINA_PAUSADA"))
                .body("itens.campo", hasItem("ROTINA_RETOMADA"))
                .body("itens.campo", hasItem("ROTINA_ENCERRADA"));
    }

    @Test
    void statusEFilaNaoValemParaRotina() {
        long id = criarRotina(dev.token(), projetoId, "Sem status manual", diaria("2026-12-07"));
        como(dev.token()).body(Map.of("status", "EM_ANDAMENTO")).patch("/api/chamados/{id}/status", id)
                .then().statusCode(422).body("mensagem", containsString("pausar, retomar ou encerrar"));
        como(dev.token()).body(Map.of("posicao", 1)).put("/api/chamados/{id}/posicao", id)
                .then().statusCode(422).body("mensagem", containsString("fila"));
    }

    @Test
    void converterPontualEmRotinaFechaOBuracoNaFila() {
        long primeiro = criarChamado(dev.token(), projetoId, "Primeiro", "MEDIA", null);
        long segundo = criarChamado(dev.token(), projetoId, "Segundo", "MEDIA", null);
        long terceiro = criarChamado(dev.token(), projetoId, "Terceiro", "MEDIA", null);
        como(dev.token()).body(Map.of("status", "EM_ANDAMENTO")).patch("/api/chamados/{id}/status", segundo)
                .then().statusCode(200);

        como(dev.token()).body(semanal("2026-12-07", "MONDAY"))
                .post("/api/chamados/{id}/converter-em-rotina", segundo).then().statusCode(200)
                .body("tipo", equalTo("ROTINA")).body("posicao", nullValue()).body("status", equalTo("ABERTO"));
        como(dev.token()).queryParam("projetoId", projetoId).queryParam("ordem", "POSICAO").get("/api/chamados")
                .then().body("itens.id", contains((int) primeiro, (int) terceiro))
                .body("itens.posicao", contains(1, 2));
        como(dev.token()).get("/api/chamados/{id}/historico", segundo).then()
                .body("itens.campo", hasItem("ROTINA_CONVERTIDA"));
        cartaoDe(projetoId, segundo).body("situacao", equalTo("VENCE_HOJE"));

        como(dev.token()).body(semanal("2026-12-07", "MONDAY"))
                .post("/api/chamados/{id}/converter-em-rotina", segundo).then().statusCode(422);
        como(dev.token()).body(Map.of("status", "CONCLUIDO")).patch("/api/chamados/{id}/status", primeiro)
                .then().statusCode(200);
        como(dev.token()).body(semanal("2026-12-07", "MONDAY"))
                .post("/api/chamados/{id}/converter-em-rotina", primeiro).then().statusCode(422)
                .body("mensagem", containsString("Reabra"));
    }

    @Test
    void filtrosDaAba() {
        long backup = criarRotina(dev.token(), projetoId, "Backup do servidor", semanal("2026-12-07", "FRIDAY"));
        long caixa = criarRotina(dev.token(), projetoId, "Conferir caixa", diaria("2026-12-07"));
        como(dev.token()).body(Map.of("responsavelIds", List.of(dev.id()), "titulo", "Backup do servidor",
                        "descricao", "x", "urgencia", "ALTA", "versao",
                        como(dev.token()).get("/api/chamados/{id}", backup).then().extract().path("versao")))
                .put("/api/chamados/{id}", backup).then().statusCode(200);

        comoAdmin().queryParam("projetoId", projetoId).get("/api/rotinas").then()
                .body("total", equalTo(2))
                .body("itens.id", contains((int) caixa, (int) backup)); // vence hoje antes de em dia
        comoAdmin().queryParam("projetoId", projetoId).queryParam("busca", "BACKUP").get("/api/rotinas").then()
                .body("itens.id", contains((int) backup)).body("total", equalTo(2));
        comoAdmin().queryParam("projetoId", projetoId).queryParam("responsavelId", dev.id()).get("/api/rotinas")
                .then().body("itens.id", contains((int) backup));
        comoAdmin().queryParam("projetoId", projetoId).queryParam("semResponsavel", true).get("/api/rotinas")
                .then().body("itens.id", contains((int) caixa));
        comoAdmin().queryParam("projetoId", projetoId).queryParam("periodicidade", "DIARIA").get("/api/rotinas")
                .then().body("itens.id", contains((int) caixa));
        comoAdmin().queryParam("projetoId", projetoId).queryParam("situacao", "EM_DIA,PROXIMA").get("/api/rotinas")
                .then().body("itens.id", contains((int) backup));
        comoAdmin().queryParam("projetoId", projetoId).queryParam("situacao", "QUALQUER").get("/api/rotinas")
                .then().statusCode(400);
        comoAdmin().get("/api/rotinas").then().statusCode(400);
    }

    @Test
    void previsaoNaoGravaNada() {
        Map<String, Object> config = semanal("2026-12-08", "MONDAY", "WEDNESDAY");
        como(dev.token()).body(config).post("/api/rotinas/previsao").then().statusCode(200)
                .body("valida", equalTo(true))
                .body("frase", equalTo("Toda segunda e quarta, a partir de 08/12/2026"))
                .body("rotulo", equalTo("Semanal · seg/qua"))
                .body("proximas", contains("2026-12-09", "2026-12-14", "2026-12-16"));

        Map<String, Object> mensal = new HashMap<>(Map.of("periodicidade", "MENSAL", "dataInicio", "2026-12-01",
                "ultimoDiaDoMes", true, "diaUtil", true));
        como(dev.token()).body(mensal).post("/api/rotinas/previsao").then()
                .body("rotulo", equalTo("Mensal · último dia útil"))
                .body("proximas", contains("2026-12-31", "2027-01-29", "2027-02-26"));

        como(dev.token()).body(semanal("2026-12-08")).post("/api/rotinas/previsao").then().statusCode(200)
                .body("valida", equalTo(false))
                .body("erros", contains("Na periodicidade semanal, marque pelo menos um dia da semana."));
    }
}
