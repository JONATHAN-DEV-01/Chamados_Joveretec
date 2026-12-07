package br.com.joveretec.chamados.rotina.boundary;

import br.com.joveretec.chamados.comum.erro.ExcecaoDeNegocio;
import br.com.joveretec.chamados.comum.paginacao.Pagina;
import br.com.joveretec.chamados.comum.paginacao.Paginacao;
import br.com.joveretec.chamados.comum.paginacao.ParametrosEnum;
import br.com.joveretec.chamados.comum.seguranca.UsuarioLogado;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.ConcluirOcorrenciaRequest;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.ConfiguracaoRotinaDTO;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.EditarRotinaRequest;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.OcorrenciaDTO;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.PrevisaoDTO;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.PularOcorrenciaRequest;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.RotinaCardDTO;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.RotinaDetalheDTO;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.RotinasDoProjetoDTO;
import br.com.joveretec.chamados.rotina.boundary.RotinaDTOs.VerificacaoDTO;
import br.com.joveretec.chamados.rotina.control.RotinaService;
import br.com.joveretec.chamados.rotina.control.RotinaService.FiltroRotinas;
import br.com.joveretec.chamados.rotina.control.SituacaoRotina;
import br.com.joveretec.chamados.rotina.control.VerificacaoDePrazos;
import br.com.joveretec.chamados.rotina.entity.Periodicidade;
import br.com.joveretec.chamados.rotina.entity.Rotina;
import br.com.joveretec.chamados.usuario.entity.Perfil;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;

@Path("/api/rotinas")
@RolesAllowed({Perfil.ROLE_ADMIN, Perfil.ROLE_DESENVOLVEDOR})
public class RotinaResource {

    private static final String CORPO_OBRIGATORIO = "O corpo da requisição é obrigatório.";
    static final String CABECALHO_TOKEN = "X-Cron-Token";

    private final RotinaService rotinas;
    private final VerificacaoDePrazos verificacao;
    private final UsuarioLogado usuarioLogado;
    private final SecurityIdentity identidade;
    private final Optional<String> tokenDoCron;

    public RotinaResource(RotinaService rotinas, VerificacaoDePrazos verificacao, UsuarioLogado usuarioLogado,
                          SecurityIdentity identidade,
                          @ConfigProperty(name = "rotinas.cron.token") Optional<String> tokenDoCron) {
        this.rotinas = rotinas;
        this.verificacao = verificacao;
        this.usuarioLogado = usuarioLogado;
        this.identidade = identidade;
        this.tokenDoCron = tokenDoCron.filter(t -> !t.isBlank());
    }

    /** Aba "Rotinas" da fila do projeto (gera os períodos até hoje antes de responder). */
    @GET
    public RotinasDoProjetoDTO listar(@QueryParam("projetoId") Long projetoId,
                                      @QueryParam("busca") String busca,
                                      @QueryParam("responsavelId") Long responsavelId,
                                      @QueryParam("semResponsavel") @DefaultValue("false") boolean semResponsavel,
                                      @QueryParam("periodicidade") List<String> periodicidades,
                                      @QueryParam("situacao") List<String> situacoes) {
        if (projetoId == null) {
            throw ExcecaoDeNegocio.validacao("Informe o projeto (projetoId).");
        }
        FiltroRotinas filtro = new FiltroRotinas(busca, responsavelId, semResponsavel,
                ParametrosEnum.conjunto(periodicidades, Periodicidade.class, "periodicidade"),
                ParametrosEnum.conjunto(situacoes, SituacaoRotina.class, "situacao"));
        return RotinasDoProjetoDTO.de(rotinas.listarDoProjeto(projetoId, filtro));
    }

    /** Rotinas em que o usuário logado é responsável (card do Dashboard); sem projeto = todos os não arquivados. */
    @GET
    @Path("/minhas")
    public RotinasDoProjetoDTO minhas(@QueryParam("projetoId") Long projetoId) {
        return RotinasDoProjetoDTO.de(rotinas.listarDoResponsavel(usuarioLogado.id(), projetoId));
    }

    @GET
    @Path("/{id: \\d+}")
    public RotinaDetalheDTO buscar(@PathParam("id") Long id) {
        return RotinaDetalheDTO.de(rotinas.detalhar(id));
    }

    @GET
    @Path("/{id: \\d+}/ocorrencias")
    public Pagina<OcorrenciaDTO> ocorrencias(@PathParam("id") Long id, @Valid @BeanParam Paginacao paginacao) {
        return rotinas.ocorrencias(id, paginacao).map(OcorrenciaDTO::de);
    }

    /** Pré-visualização do formulário: frase, rótulo e próximas 3 datas (nada é gravado). */
    @POST
    @Path("/previsao")
    public PrevisaoDTO prever(@NotNull(message = CORPO_OBRIGATORIO) ConfiguracaoRotinaDTO requisicao) {
        return PrevisaoDTO.de(rotinas.prever(requisicao.paraConfiguracao()));
    }

    /** Edita periodicidade, datas e antecedência; as pendentes futuras são recalculadas (o passado fica). */
    @PUT
    @Path("/{id: \\d+}")
    public RotinaDetalheDTO editar(@PathParam("id") Long id,
                                   @Valid @NotNull(message = CORPO_OBRIGATORIO) EditarRotinaRequest requisicao) {
        rotinas.editar(id, requisicao.configuracao().paraConfiguracao(), requisicao.versao(), usuarioLogado.id());
        return RotinaDetalheDTO.de(rotinas.detalhar(id));
    }

    @POST
    @Path("/{id: \\d+}/pausar")
    public RotinaDetalheDTO pausar(@PathParam("id") Long id) {
        return detalhe(rotinas.pausar(id, usuarioLogado.id()));
    }

    @POST
    @Path("/{id: \\d+}/retomar")
    public RotinaDetalheDTO retomar(@PathParam("id") Long id) {
        return detalhe(rotinas.retomar(id, usuarioLogado.id()));
    }

    @POST
    @Path("/{id: \\d+}/encerrar")
    public RotinaDetalheDTO encerrar(@PathParam("id") Long id) {
        return detalhe(rotinas.encerrar(id, usuarioLogado.id()));
    }

    /** Reativa uma rotina encerrada; períodos só a partir de hoje. Só administradores. */
    @POST
    @Path("/{id: \\d+}/reativar")
    @RolesAllowed(Perfil.ROLE_ADMIN)
    public RotinaDetalheDTO reativar(@PathParam("id") Long id) {
        return detalhe(rotinas.reativar(id, usuarioLogado.id()));
    }

    @POST
    @Path("/ocorrencias/{id: \\d+}/concluir")
    public RotinaCardDTO concluir(@PathParam("id") Long id,
                                  @Valid @NotNull(message = CORPO_OBRIGATORIO) ConcluirOcorrenciaRequest requisicao) {
        return cartao(rotinas.concluir(id, requisicao.dataExecucao(), requisicao.observacao(),
                requisicao.linkEvidencia(), usuarioLogado.id()));
    }

    @POST
    @Path("/ocorrencias/{id: \\d+}/pular")
    public RotinaCardDTO pular(@PathParam("id") Long id,
                              @Valid @NotNull(message = CORPO_OBRIGATORIO) PularOcorrenciaRequest requisicao) {
        return cartao(rotinas.pular(id, requisicao.justificativa(), usuarioLogado.id()));
    }

    /** Desfaz a conclusão ou o pulo (o "Desfazer" do aviso usa este mesmo endpoint). */
    @POST
    @Path("/ocorrencias/{id: \\d+}/reabrir")
    public RotinaCardDTO reabrir(@PathParam("id") Long id) {
        return cartao(rotinas.reabrir(id, usuarioLogado.id()));
    }

    /**
     * Verificação diária dos prazos, para um cron externo (o Render pode estar dormindo na hora do
     * job). Aceita o cabeçalho {@value #CABECALHO_TOKEN} igual a ROTINAS_CRON_TOKEN ou um
     * administrador logado. Sem a variável configurada, só o administrador consegue.
     */
    @POST
    @Path("/verificar-prazos")
    @PermitAll
    public VerificacaoDTO verificarPrazos(@HeaderParam(CABECALHO_TOKEN) String token) {
        if (!identidade.isAnonymous() && identidade.hasRole(Perfil.ROLE_ADMIN)) {
            return VerificacaoDTO.de(verificacao.executar());
        }
        if ((token == null || token.isBlank()) && identidade.isAnonymous()) {
            throw ExcecaoDeNegocio.naoAutenticado("Informe o cabeçalho " + CABECALHO_TOKEN + ".");
        }
        if (token == null || tokenDoCron.isEmpty() || !iguais(tokenDoCron.get(), token)) {
            throw ExcecaoDeNegocio.acessoNegado("Token de verificação inválido.");
        }
        return VerificacaoDTO.de(verificacao.executar());
    }

    /** Comparação em tempo constante (não revela quantos caracteres coincidem). */
    private static boolean iguais(String esperado, String recebido) {
        return MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8), recebido.getBytes(StandardCharsets.UTF_8));
    }

    private RotinaDetalheDTO detalhe(Rotina rotina) {
        return RotinaDetalheDTO.de(rotinas.detalhar(rotina.getId()));
    }

    private RotinaCardDTO cartao(Rotina rotina) {
        return RotinaCardDTO.de(rotinas.visao(rotina.getId()));
    }
}
