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

    /** Rotinas ativas e não encerradas (o job percorre todas). */
    public List<Rotina> listarAtivasVigentes() {
        return find("from Rotina r join fetch r.chamado where r.ativa = true and " + VIGENTE).list();
    }
}
