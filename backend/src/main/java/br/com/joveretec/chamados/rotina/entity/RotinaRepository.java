package br.com.joveretec.chamados.rotina.entity;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class RotinaRepository implements PanacheRepositoryBase<Rotina, Long> {

    private static final String VIGENTE = "r.chamado.excluidoEm is null and r.chamado.status <> 'CONCLUIDO'";

    /** Rotina com o chamado e o projeto carregados; chamado excluído conta como inexistente. */
    public Optional<Rotina> buscarCompleta(Long chamadoId) {
        return find("from Rotina r join fetch r.chamado c join fetch c.projeto where r.id = ?1 and c.excluidoEm is null",
                chamadoId).firstResultOptional();
    }

    /** Rotinas não encerradas (ativas e pausadas) do projeto, com o chamado carregado. */
    public List<Rotina> listarVigentesDoProjeto(Long projetoId) {
        return find("from Rotina r join fetch r.chamado c join fetch c.projeto where c.projeto.id = ?1 and " + VIGENTE,
                projetoId).list();
    }

    /** Rotinas vigentes em que o usuário é responsável, nos projetos não arquivados (todos, se {@code projetoId} for nulo). */
    public List<Rotina> listarVigentesDoResponsavel(Long usuarioId, Long projetoId) {
        String doProjeto = projetoId == null ? "" : " and c.projeto.id = :projetoId";
        var query = getEntityManager().createQuery("select r from Rotina r join fetch r.chamado c join fetch c.projeto p"
                + " where " + VIGENTE + " and p.arquivado = false" + doProjeto
                + " and exists (select 1 from Chamado c2 join c2.responsaveis u where c2 = c and u.id = :usuarioId)",
                Rotina.class).setParameter("usuarioId", usuarioId);
        if (projetoId != null) {
            query.setParameter("projetoId", projetoId);
        }
        return query.getResultList();
    }

    /** Ids das rotinas não encerradas de todos os projetos (o job percorre todas). */
    public List<Long> listarIdsVigentes() {
        return getEntityManager().createQuery("select r.id from Rotina r where " + VIGENTE + " order by r.id", Long.class)
                .getResultList();
    }
}
