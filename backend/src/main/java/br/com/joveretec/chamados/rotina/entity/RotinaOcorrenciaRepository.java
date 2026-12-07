package br.com.joveretec.chamados.rotina.entity;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@ApplicationScoped
public class RotinaOcorrenciaRepository implements PanacheRepository<RotinaOcorrencia> {

    /**
     * Cria a ocorrência do período, se ainda não existir (idempotente: chamadas repetidas ou
     * simultâneas, pelo job e sob demanda, nunca duplicam o período).
     *
     * @return {@code true} se a linha foi criada agora
     */
    public boolean inserirSeNaoExistir(Long rotinaId, LocalDate periodoInicio, LocalDate prazo) {
        int linhas = getEntityManager().createNativeQuery("""
                        INSERT INTO rotina_ocorrencia (rotina_id, periodo_inicio, periodo_fim, prazo)
                        VALUES (:rotina, :inicio, :prazo, :prazo)
                        ON CONFLICT (rotina_id, prazo) DO NOTHING""")
                .setParameter("rotina", rotinaId)
                .setParameter("inicio", periodoInicio)
                .setParameter("prazo", prazo)
                .executeUpdate();
        return linhas > 0;
    }

    public Optional<LocalDate> ultimoPrazo(Long rotinaId) {
        return Optional.ofNullable(getEntityManager()
                .createQuery("select max(o.prazo) from RotinaOcorrencia o where o.rotina.id = :rotina", LocalDate.class)
                .setParameter("rotina", rotinaId)
                .getSingleResult());
    }

    /**
     * Pendentes cujo prazo seguinte (de outra ocorrência da mesma rotina) já passou viram
     * NAO_REALIZADA. O último período não tem prazo seguinte: vale a data de fim da rotina.
     */
    public int marcarNaoRealizadas(Long rotinaId, LocalDate hoje) {
        return getEntityManager().createNativeQuery("""
                        UPDATE rotina_ocorrencia o SET status = 'NAO_REALIZADA'
                         WHERE o.rotina_id = :rotina AND o.status = 'PENDENTE'
                           AND (EXISTS (SELECT 1 FROM rotina_ocorrencia s
                                         WHERE s.rotina_id = o.rotina_id AND s.prazo > o.prazo AND s.prazo < :hoje)
                                OR EXISTS (SELECT 1 FROM rotina r
                                            WHERE r.chamado_id = o.rotina_id AND r.data_fim < :hoje))""")
                .setParameter("rotina", rotinaId)
                .setParameter("hoje", hoje)
                .executeUpdate();
    }

    public long contarPendentes(Long rotinaId) {
        return count("rotina.id = ?1 and status = ?2", rotinaId, StatusOcorrencia.PENDENTE);
    }

    /** O prazo da ocorrência seguinte já passou? (usado ao reabrir) */
    public boolean prazoSeguintePassou(RotinaOcorrencia ocorrencia, LocalDate hoje) {
        Rotina rotina = ocorrencia.getRotina();
        if (rotina.getDataFim() != null && rotina.getDataFim().isBefore(hoje)) {
            return true; // último período: vale a data de fim
        }
        return count("rotina.id = ?1 and prazo > ?2 and prazo < ?3", rotina.getId(), ocorrencia.getPrazo(), hoje) > 0;
    }

    /** Remove as pendentes cujo prazo ainda não passou (edição da periodicidade e pausa). */
    public long removerPendentesAPartirDe(Long rotinaId, LocalDate data) {
        return delete("rotina.id = ?1 and status = 'PENDENTE' and prazo >= ?2", rotinaId, data);
    }

    /**
     * As {@code quantidade} ocorrências mais recentes de cada rotina (com quem concluiu), da mais
     * recente para a mais antiga, agrupadas pelo id da rotina.
     */
    public Map<Long, List<RotinaOcorrencia>> recentesPorRotina(Collection<Long> rotinaIds, int quantidade) {
        if (rotinaIds.isEmpty()) {
            return Map.of();
        }
        @SuppressWarnings("unchecked")
        List<Number> ids = getEntityManager().createNativeQuery("""
                        SELECT id FROM (SELECT id, row_number() OVER (PARTITION BY rotina_id ORDER BY prazo DESC) AS n
                                          FROM rotina_ocorrencia WHERE rotina_id IN (:rotinas)) recentes
                         WHERE n <= :quantidade""")
                .setParameter("rotinas", rotinaIds)
                .setParameter("quantidade", quantidade)
                .getResultList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return find("from RotinaOcorrencia o left join fetch o.concluidaPor where o.id in ?1 order by o.prazo desc",
                ids.stream().map(Number::longValue).toList())
                .stream()
                .collect(Collectors.groupingBy(o -> o.getRotina().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    /** Quantas ocorrências não realizadas (à espera de conclusão ou justificativa) cada rotina tem. */
    public Map<Long, Long> contarNaoRealizadas(Collection<Long> rotinaIds) {
        if (rotinaIds.isEmpty()) {
            return Map.of();
        }
        return getEntityManager().createQuery("""
                        select o.rotina.id, count(o) from RotinaOcorrencia o
                         where o.rotina.id in :rotinas and o.status = :status group by o.rotina.id""", Object[].class)
                .setParameter("rotinas", rotinaIds)
                .setParameter("status", StatusOcorrencia.NAO_REALIZADA)
                .getResultStream()
                .collect(Collectors.toMap(linha -> (Long) linha[0], linha -> (Long) linha[1]));
    }

    /** Ocorrência com rotina, chamado e projeto (para as ações); chamado excluído conta como inexistente. */
    public Optional<RotinaOcorrencia> buscarParaAcao(Long id) {
        return find("""
                from RotinaOcorrencia o join fetch o.rotina r join fetch r.chamado c join fetch c.projeto
                left join fetch o.concluidaPor where o.id = ?1 and c.excluidoEm is null""", id).firstResultOptional();
    }

    /** Página do histórico de ocorrências da rotina, da mais recente para a mais antiga. */
    public List<RotinaOcorrencia> pagina(Long rotinaId, int pagina, int tamanho) {
        return find("from RotinaOcorrencia o left join fetch o.concluidaPor where o.rotina.id = ?1 order by o.prazo desc",
                rotinaId).page(pagina, tamanho).list();
    }

    /** Todas as ocorrências da rotina, da mais recente para a mais antiga. */
    public List<RotinaOcorrencia> listarDaRotina(Long rotinaId) {
        return find("rotina.id = ?1 order by prazo desc", rotinaId).list();
    }
}
