-- Recalcula períodos pendentes gerados pelas regras antigas (a aba Rotinas os gera de novo ao abrir):
-- 1) "Dia útil" passou a ser o N-ésimo dia útil do mês (sem fins de semana e feriados nacionais),
--    em vez de "o dia N, antecipado para a sexta". Saem os pendentes que ainda não venceram.
-- 2) Rotina com data de início no futuro não gera período antes dela. Saem os pendentes cujo
--    período ainda não começou.
-- Concluídos, pulados e não realizados ficam como estão (o passado não muda).
DELETE FROM rotina_ocorrencia o
USING rotina r
WHERE o.rotina_id = r.chamado_id
  AND o.status = 'PENDENTE'
  AND ((r.dia_util AND o.prazo >= (now() AT TIME ZONE 'America/Sao_Paulo')::date)
       OR o.periodo_inicio > (now() AT TIME ZONE 'America/Sao_Paulo')::date);
