package br.com.joveretec.chamados.notificacao.entity;

import br.com.joveretec.chamados.rotina.entity.StatusOcorrencia;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class NotificacaoRepository implements PanacheRepositoryBase<Notificacao, Long> {

    private static final List<StatusOcorrencia> EM_ABERTO = List.of(StatusOcorrencia.PENDENTE, StatusOcorrencia.NAO_REALIZADA);

    /** Mais recentes primeiro, só de chamados que ainda existem. */
    public List<Notificacao> recentes(Long usuarioId, int limite) {
        return find("""
                from Notificacao n join fetch n.ocorrencia o
                where n.usuarioId = ?1
                  and exists (select 1 from Chamado c where c.id = n.chamadoId and c.excluidoEm is null)
                order by n.criadaEm desc, n.id desc""", usuarioId)
                .page(0, limite).list();
    }

    /** Não lidas cujo período ainda está em aberto (as resolvidas não pedem mais atenção). */
    public long contarNaoLidas(Long usuarioId) {
        return count("""
                from Notificacao n
                where n.usuarioId = ?1 and n.lidaEm is null and n.ocorrencia.status in ?2
                  and exists (select 1 from Chamado c where c.id = n.chamadoId and c.excluidoEm is null)""",
                usuarioId, EM_ABERTO);
    }

    public Optional<Notificacao> doUsuario(Long id, Long usuarioId) {
        return find("id = ?1 and usuarioId = ?2", id, usuarioId).firstResultOptional();
    }

    public int marcarTodasComoLidas(Long usuarioId, Instant agora) {
        return update("lidaEm = ?1 where usuarioId = ?2 and lidaEm is null", agora, usuarioId);
    }

    /** Grava o aviso se ainda não existir (mesmo usuário, período, tipo e dia). Retorna se gravou. */
    public boolean inserirSeNaoExistir(Long usuarioId, TipoNotificacao tipo, Long ocorrenciaId, Long chamadoId,
                                       LocalDate dia, String titulo, String mensagem) {
        return getEntityManager().createNativeQuery("""
                        insert into notificacao (usuario_id, tipo, ocorrencia_id, chamado_id, dia, titulo, mensagem)
                        values (?1, ?2, ?3, ?4, ?5, ?6, ?7)
                        on conflict on constraint uk_notificacao do nothing""")
                .setParameter(1, usuarioId)
                .setParameter(2, tipo.name())
                .setParameter(3, ocorrenciaId)
                .setParameter(4, chamadoId)
                .setParameter(5, dia)
                .setParameter(6, titulo)
                .setParameter(7, mensagem)
                .executeUpdate() > 0;
    }

    /** Períodos pendentes que podem gerar aviso hoje (prazo dentro da antecedência ou já vencido). */
    @SuppressWarnings("unchecked")
    public List<Object[]> candidatos(LocalDate hoje) {
        return getEntityManager().createNativeQuery("""
                        select o.id, o.prazo, c.id as chamado_id, c.titulo, r.dias_aviso_antecedencia
                          from rotina_ocorrencia o
                          join rotina r on r.chamado_id = o.rotina_id
                          join chamado c on c.id = r.chamado_id
                          join projeto p on p.id = c.projeto_id
                         where o.status = 'PENDENTE'
                           and r.ativa and r.pausada_em is null
                           and c.excluido_em is null and c.status <> 'CONCLUIDO'
                           and not p.arquivado
                           and o.prazo <= cast(?1 as date) + r.dias_aviso_antecedencia""")
                .setParameter(1, hoje)
                .getResultList();
    }

    /** Responsáveis ativos de cada chamado: pares (chamado_id, usuario_id). */
    @SuppressWarnings("unchecked")
    public List<Object[]> responsaveisAtivos(Collection<Long> chamadoIds) {
        if (chamadoIds.isEmpty()) {
            return List.of();
        }
        return getEntityManager().createNativeQuery("""
                        select cr.chamado_id, cr.usuario_id
                          from chamado_responsavel cr join usuario u on u.id = cr.usuario_id
                         where u.ativo and cr.chamado_id in (:ids)""")
                .setParameter("ids", chamadoIds)
                .getResultList();
    }

    @SuppressWarnings("unchecked")
    public List<Long> adminsAtivos() {
        List<Number> ids = getEntityManager()
                .createNativeQuery("select id from usuario where perfil = 'ADMIN' and ativo order by id")
                .getResultList();
        return ids.stream().map(Number::longValue).toList();
    }

    /**
     * Trava de transação para só uma verificação gerar avisos por vez (várias instâncias, job e
     * catch-up juntos). Retorna falso se outra já está gerando.
     */
    public boolean tentarTravar() {
        Object ok = getEntityManager().createNativeQuery("select pg_try_advisory_xact_lock(hashtext('rotinas.notificacoes'))")
                .getSingleResult();
        return Boolean.TRUE.equals(ok);
    }
}
