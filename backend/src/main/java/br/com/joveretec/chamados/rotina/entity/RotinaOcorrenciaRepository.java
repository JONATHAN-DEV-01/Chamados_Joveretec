package br.com.joveretec.chamados.rotina.entity;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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
     * NAO_REALIZADA.
     */
    public int marcarNaoRealizadas(Long rotinaId, LocalDate hoje) {
        return getEntityManager().createNativeQuery("""
                        UPDATE rotina_ocorrencia o SET status = 'NAO_REALIZADA'
                         WHERE o.rotina_id = :rotina AND o.status = 'PENDENTE'
                           AND EXISTS (SELECT 1 FROM rotina_ocorrencia s
                                        WHERE s.rotina_id = o.rotina_id AND s.prazo > o.prazo AND s.prazo < :hoje)""")
                .setParameter("rotina", rotinaId)
                .setParameter("hoje", hoje)
                .executeUpdate();
    }

    /** O prazo da ocorrência seguinte já passou? (usado ao reabrir) */
    public boolean prazoSeguintePassou(RotinaOcorrencia ocorrencia, LocalDate hoje) {
        return count("rotina.id = ?1 and prazo > ?2 and prazo < ?3",
                ocorrencia.getRotina().getId(), ocorrencia.getPrazo(), hoje) > 0;
    }

    /** Remove as pendentes cujo prazo ainda não passou (edição da periodicidade e pausa). */
    public long removerPendentesAPartirDe(Long rotinaId, LocalDate data) {
        return delete("rotina.id = ?1 and status = 'PENDENTE' and prazo >= ?2", rotinaId, data);
    }

    /** Todas as ocorrências da rotina, da mais recente para a mais antiga. */
    public List<RotinaOcorrencia> listarDaRotina(Long rotinaId) {
        return find("rotina.id = ?1 order by prazo desc", rotinaId).list();
    }
}
