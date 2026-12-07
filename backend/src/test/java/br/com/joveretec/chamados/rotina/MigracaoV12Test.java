package br.com.joveretec.chamados.rotina;

import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A V12 aplicada sobre um banco já em uso (na V11), com dados no formato dos de produção: filas
 * com posições, concluídos e excluídos sem posição, vários responsáveis, histórico e
 * acompanhamentos. Roda num schema separado, que é apagado no fim.
 */
@QuarkusTest
class MigracaoV12Test {

    private static final String SCHEMA = "migracao_v12";

    @Inject
    AgroalDataSource dataSource;

    private Flyway flyway(String alvo) {
        return Flyway.configure()
                .dataSource(dataSource)
                .schemas(SCHEMA)
                .createSchemas(true)
                .locations("classpath:db/migration")
                .target(alvo)
                .load();
    }

    @AfterEach
    void apagarSchema() throws SQLException {
        executar("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    @Test
    void preservaAsFilasEPassaTudoParaPontual() throws SQLException {
        flyway("11").migrate();
        popular();
        List<String> filaAntes = consultar("SELECT id || ':' || coalesce(posicao::text, '-') || ':' || status"
                + " FROM chamado ORDER BY id");

        flyway("12").migrate();

        assertEquals(filaAntes, consultar("SELECT id || ':' || coalesce(posicao::text, '-') || ':' || status"
                + " FROM chamado ORDER BY id"));
        assertEquals(List.of("PONTUAL:200"), consultar("SELECT tipo || ':' || count(*) FROM chamado GROUP BY tipo"));
        assertEquals(List.of("true", "true"), consultar(
                "SELECT relrowsecurity::text FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace"
                        + " WHERE n.nspname = '" + SCHEMA + "' AND relname IN ('rotina', 'rotina_ocorrencia')"));

        // Rotina não pode ter posição; pontual ativo continua precisando de uma.
        executar("UPDATE chamado SET tipo = 'ROTINA', posicao = NULL WHERE id = (SELECT min(id) FROM chamado"
                + " WHERE status = 'CONCLUIDO')");
        assertThrows(SQLException.class, () -> executar(
                "UPDATE chamado SET tipo = 'ROTINA' WHERE id = (SELECT min(id) FROM chamado WHERE posicao IS NOT NULL)"));
        assertThrows(SQLException.class, () -> executar(
                "UPDATE chamado SET posicao = NULL WHERE id = (SELECT min(id) FROM chamado WHERE posicao IS NOT NULL)"));
    }

    /** 4 projetos, 5 usuários, 50 chamados por projeto (30 na fila, 15 concluídos, 5 excluídos). */
    private void popular() throws SQLException {
        executar("""
                INSERT INTO usuario (nome, email, senha_hash, perfil)
                SELECT 'Pessoa ' || i, 'pessoa' || i || '@teste.local', 'x',
                       CASE WHEN i = 1 THEN 'ADMIN' ELSE 'DESENVOLVEDOR' END
                  FROM generate_series(1, 5) i;
                INSERT INTO projeto (nome) SELECT 'Projeto ' || i FROM generate_series(1, 4) i;
                INSERT INTO chamado (projeto_id, titulo, descricao, urgencia, status, posicao, criado_por_id,
                                     excluido_em, excluido_por_id)
                SELECT p.id, 'Chamado ' || p.id || '-' || n, 'Descrição',
                       (ARRAY['BAIXA','MEDIA','ALTA','CRITICA'])[1 + n % 4],
                       CASE WHEN n <= 30 THEN (ARRAY['ABERTO','EM_ANDAMENTO'])[1 + n % 2]
                            WHEN n <= 45 THEN 'CONCLUIDO' ELSE 'ABERTO' END,
                       CASE WHEN n <= 30 THEN n END,
                       (SELECT min(id) FROM usuario),
                       CASE WHEN n > 45 THEN now() END,
                       CASE WHEN n > 45 THEN (SELECT min(id) FROM usuario) END
                  FROM projeto p CROSS JOIN generate_series(1, 50) n;
                INSERT INTO chamado_responsavel (chamado_id, usuario_id)
                SELECT c.id, u.id FROM chamado c JOIN usuario u ON (c.id + u.id) % 3 = 0;
                INSERT INTO historico_chamado (chamado_id, usuario_id, campo, valor_novo)
                SELECT id, criado_por_id, 'CRIACAO', titulo FROM chamado;
                INSERT INTO acompanhamento (chamado_id, autor_id, situacao, texto)
                SELECT id, criado_por_id, 'PUBLICADO', 'Andamento' FROM chamado WHERE id % 2 = 0;
                """);
    }

    private void executar(String sql) throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.execute("SET search_path TO " + SCHEMA);
            try {
                s.execute(sql);
            } finally {
                s.execute("RESET search_path"); // a conexão volta ao pool usada pelos outros testes
            }
        }
    }

    private List<String> consultar(String sql) throws SQLException {
        List<String> linhas = new ArrayList<>();
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.execute("SET search_path TO " + SCHEMA);
            try (ResultSet rs = s.executeQuery(sql)) {
                while (rs.next()) {
                    linhas.add(rs.getString(1));
                }
            } finally {
                s.execute("RESET search_path");
            }
        }
        return linhas;
    }
}
