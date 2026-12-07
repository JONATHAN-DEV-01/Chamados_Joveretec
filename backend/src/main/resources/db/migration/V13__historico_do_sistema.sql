-- Ações feitas pelo sistema (ex.: rotina encerrada automaticamente na data de fim) não têm
-- usuário: o histórico passa a aceitar usuario_id nulo, mostrado como "Sistema".
ALTER TABLE historico_chamado ALTER COLUMN usuario_id DROP NOT NULL;
