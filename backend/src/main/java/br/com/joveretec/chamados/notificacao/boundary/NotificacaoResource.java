package br.com.joveretec.chamados.notificacao.boundary;

import br.com.joveretec.chamados.comum.seguranca.UsuarioLogado;
import br.com.joveretec.chamados.notificacao.control.NotificacaoService;
import br.com.joveretec.chamados.notificacao.entity.Notificacao;
import br.com.joveretec.chamados.notificacao.entity.TipoNotificacao;
import br.com.joveretec.chamados.rotina.control.VerificacaoDePrazos;
import br.com.joveretec.chamados.usuario.entity.Perfil;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Sino: avisos do usuário logado. */
@Path("/api/notificacoes")
@RolesAllowed({Perfil.ROLE_ADMIN, Perfil.ROLE_DESENVOLVEDOR})
@Produces(MediaType.APPLICATION_JSON)
public class NotificacaoResource {

    private final NotificacaoService servico;
    private final VerificacaoDePrazos verificacao;
    private final UsuarioLogado usuarioLogado;

    public NotificacaoResource(NotificacaoService servico, VerificacaoDePrazos verificacao, UsuarioLogado usuarioLogado) {
        this.servico = servico;
        this.verificacao = verificacao;
        this.usuarioLogado = usuarioLogado;
    }

    public record NotificacaoDTO(Long id, TipoNotificacao tipo, Long chamadoId, String titulo, String mensagem,
                                 LocalDate dia, Instant criadaEm, boolean lida, boolean resolvida) {

        static NotificacaoDTO de(Notificacao n) {
            return new NotificacaoDTO(n.getId(), n.getTipo(), n.getChamadoId(), n.getTitulo(), n.getMensagem(), n.getDia(),
                    n.getCriadaEm(), n.getLidaEm() != null, !n.getOcorrencia().getStatus().emAberto());
        }
    }

    public record CaixaDTO(List<NotificacaoDTO> itens, long naoLidas) {
    }

    /** Antes de responder, roda o catch-up da verificação de prazos (no máximo a cada 10 min). */
    @GET
    public CaixaDTO listar() {
        verificacao.executarSeNecessario();
        NotificacaoService.Caixa caixa = servico.caixa(usuarioLogado.id());
        return new CaixaDTO(caixa.itens().stream().map(NotificacaoDTO::de).toList(), caixa.naoLidas());
    }

    @POST
    @Path("/{id: \\d+}/lida")
    public void marcarComoLida(@PathParam("id") Long id) {
        servico.marcarComoLida(id, usuarioLogado.id());
    }

    @POST
    @Path("/lidas")
    public void marcarTodasComoLidas() {
        servico.marcarTodasComoLidas(usuarioLogado.id());
    }
}
