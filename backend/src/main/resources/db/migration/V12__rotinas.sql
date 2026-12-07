-- Rotinas: chamados recorrentes do projeto, marcados como feitos a cada período.
-- Os chamados existentes continuam como PONTUAL (comportamento de antes).
ALTER TABLE chamado ADD COLUMN tipo VARCHAR(10) NOT NULL DEFAULT 'PONTUAL'
    CONSTRAINT ck_chamado_tipo CHECK (tipo IN ('PONTUAL', 'ROTINA'));

-- Rotina nunca entra na fila ordenável (arrastar e soltar), qualquer que seja o status.
-- Para os pontuais, as regras da V5 (ativo = com posição) e da V11 (excluído = sem posição) continuam.
ALTER TABLE chamado DROP CONSTRAINT ck_chamado_posicao_so_ativos;
ALTER TABLE chamado ADD CONSTRAINT ck_chamado_posicao_so_ativos CHECK (
    CASE WHEN excluido_em IS NOT NULL OR tipo = 'ROTINA' THEN posicao IS NULL
         ELSE (status = 'CONCLUIDO') = (posicao IS NULL) END);

-- Configuração da recorrência (1:1 com o chamado do tipo ROTINA).
CREATE TABLE rotina (
    chamado_id              BIGINT      PRIMARY KEY REFERENCES chamado (id) ON DELETE CASCADE,
    periodicidade           VARCHAR(15) NOT NULL CHECK (periodicidade IN ('DIARIA', 'SEMANAL', 'QUINZENAL',
                                'MENSAL', 'BIMESTRAL', 'TRIMESTRAL', 'SEMESTRAL', 'ANUAL', 'PERSONALIZADA')),
    -- "A cada N dias/semanas/meses": só na PERSONALIZADA; nas demais fica 1 e sem unidade.
    intervalo               SMALLINT    NOT NULL DEFAULT 1 CHECK (intervalo BETWEEN 1 AND 365),
    unidade                 VARCHAR(7)  CHECK (unidade IN ('DIAS', 'SEMANAS', 'MESES')),
    -- Dias da semana em bits: 1 = segunda, 2 = terça, 4 = quarta ... 64 = domingo (0 = nenhum).
    dias_semana             SMALLINT    NOT NULL DEFAULT 0 CHECK (dias_semana BETWEEN 0 AND 127),
    dia_do_mes              SMALLINT    CHECK (dia_do_mes BETWEEN 1 AND 31),
    ultimo_dia_do_mes       BOOLEAN     NOT NULL DEFAULT FALSE,
    -- Prazo que cair no sábado ou no domingo é antecipado para a sexta (feriados não contam).
    dia_util                BOOLEAN     NOT NULL DEFAULT FALSE,
    data_inicio             DATE        NOT NULL,
    data_fim                DATE,
    dias_aviso_antecedencia SMALLINT    NOT NULL DEFAULT 2 CHECK (dias_aviso_antecedencia BETWEEN 0 AND 60),
    ativa                   BOOLEAN     NOT NULL DEFAULT TRUE,
    pausada_em              TIMESTAMPTZ,
    -- Primeiro dia que a geração de ocorrências considera: a criação, a última edição da
    -- periodicidade ou a retomada (o passado não é reescrito).
    gerar_a_partir_de       DATE        NOT NULL,
    versao                  BIGINT      NOT NULL DEFAULT 0,
    criado_em               TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_em           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_rotina_fim CHECK (data_fim IS NULL OR data_fim >= data_inicio),
    CONSTRAINT ck_rotina_unidade CHECK ((periodicidade = 'PERSONALIZADA') = (unidade IS NOT NULL)),
    CONSTRAINT ck_rotina_pausa CHECK (ativa = (pausada_em IS NULL))
);

-- Uma linha por período. UNIQUE (rotina_id, prazo) garante a geração idempotente
-- (INSERT ... ON CONFLICT DO NOTHING), pelo job ou sob demanda.
CREATE TABLE rotina_ocorrencia (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    rotina_id        BIGINT        NOT NULL REFERENCES rotina (chamado_id) ON DELETE CASCADE,
    periodo_inicio   DATE          NOT NULL,
    periodo_fim      DATE          NOT NULL,
    prazo            DATE          NOT NULL,
    -- NAO_REALIZADA: o prazo seguinte já passou sem conclusão (marcada pelo sistema).
    -- NAO_APLICAVEL: período pulado, com justificativa.
    status           VARCHAR(20)   NOT NULL DEFAULT 'PENDENTE' CHECK (status IN ('PENDENTE', 'CONCLUIDA',
                         'CONCLUIDA_COM_ATRASO', 'NAO_APLICAVEL', 'NAO_REALIZADA')),
    data_execucao    DATE,
    -- Quando e por quem a ocorrência foi concluída ou pulada.
    concluida_em     TIMESTAMPTZ,
    concluida_por_id BIGINT REFERENCES usuario (id),
    observacao       TEXT,
    link_evidencia   VARCHAR(1000),
    justificativa    TEXT,
    criada_em        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ux_rotina_ocorrencia_prazo UNIQUE (rotina_id, prazo),
    CONSTRAINT ck_ocorrencia_periodo CHECK (periodo_inicio <= periodo_fim AND prazo = periodo_fim),
    CONSTRAINT ck_ocorrencia_resolucao CHECK (CASE
        WHEN status IN ('CONCLUIDA', 'CONCLUIDA_COM_ATRASO')
            THEN data_execucao IS NOT NULL AND concluida_em IS NOT NULL AND concluida_por_id IS NOT NULL
        WHEN status = 'NAO_APLICAVEL'
            THEN justificativa IS NOT NULL AND concluida_em IS NOT NULL AND concluida_por_id IS NOT NULL
        ELSE data_execucao IS NULL AND concluida_em IS NULL AND concluida_por_id IS NULL END)
);
CREATE INDEX ix_rotina_ocorrencia_status ON rotina_ocorrencia (status, prazo);
CREATE INDEX ix_rotina_ocorrencia_concluida_por ON rotina_ocorrencia (concluida_por_id);

-- Toda tabela nova de public liga o RLS (ver V7).
ALTER TABLE rotina ENABLE ROW LEVEL SECURITY;
ALTER TABLE rotina_ocorrencia ENABLE ROW LEVEL SECURITY;
