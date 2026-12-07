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

    /** Ids das rotinas não encerradas de todos os projetos (o job percorre todas). */
    public List<Long> listarIdsVigentes() {
        return getEntityManager().createQuery("select r.id from Rotina r where " + VIGENTE + " order by r.id", Long.class)
                .getResultList();
    }
}
