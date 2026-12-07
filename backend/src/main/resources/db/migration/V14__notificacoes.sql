-- Notificações dentro da plataforma (sino). Por enquanto só as das rotinas: prazo chegando,
-- vence hoje e atrasada. A chave única impede avisos repetidos quando a verificação roda mais
-- de uma vez no dia (job, cron externo e catch-up ao abrir o sino).
CREATE TABLE notificacao (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id    BIGINT       NOT NULL REFERENCES usuario (id),
    tipo          VARCHAR(20)  NOT NULL CHECK (tipo IN ('PROXIMA', 'VENCE_HOJE', 'ATRASADA')),
    ocorrencia_id BIGINT       NOT NULL REFERENCES rotina_ocorrencia (id) ON DELETE CASCADE,
    chamado_id    BIGINT       NOT NULL REFERENCES chamado (id) ON DELETE CASCADE,
    -- PROXIMA usa o prazo (um aviso por período); VENCE_HOJE e ATRASADA usam o dia do aviso.
    dia           DATE         NOT NULL,
    titulo        VARCHAR(200) NOT NULL,
    mensagem      VARCHAR(300) NOT NULL,
    criada_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lida_em       TIMESTAMPTZ,
    CONSTRAINT uk_notificacao UNIQUE (usuario_id, ocorrencia_id, tipo, dia)
);

CREATE INDEX ix_notificacao_usuario ON notificacao (usuario_id, criada_em DESC);
CREATE INDEX ix_notificacao_nao_lidas ON notificacao (usuario_id) WHERE lida_em IS NULL;

-- Mesmo padrão das outras tabelas: o acesso é só pelo backend (RLS ligado, sem políticas para
-- os papéis públicos do Supabase).
ALTER TABLE notificacao ENABLE ROW LEVEL SECURITY;
