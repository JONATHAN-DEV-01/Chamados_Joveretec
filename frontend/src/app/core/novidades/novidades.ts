/**
 * "Novidades da plataforma", em versões. Para anunciar uma atualização, acrescente uma versão
 * nova (número maior) no fim da lista e publique: o pop-up aparece uma vez para cada pessoa no
 * próximo acesso. Quem já viu fica registrado no banco (`usuario.novidades_vistas_versao`).
 */
export interface Novidade {
  titulo: string;
  texto: string;
  /** Atalho opcional para a tela nova. */
  link?: { rota: string; rotulo: string };
}

export interface VersaoDeNovidades {
  versao: number;
  /** AAAA-MM-DD */
  data: string;
  itens: Novidade[];
}

export const NOVIDADES: readonly VersaoDeNovidades[] = [
  {
    versao: 1,
    data: '2026-10-31',
    itens: [
      {
        titulo: 'Mais de um responsável por chamado',
        texto: 'Agora dá para atribuir o mesmo chamado a várias pessoas, e ele aparece para cada uma delas nos filtros e no Dashboard.',
      },
      {
        titulo: 'Fila do projeto mais enxuta, com filtros',
        texto: 'A fila mostra só os chamados abertos e em andamento e ganhou busca e filtros de responsável, urgência e status.',
        link: { rota: '/fila', rotulo: 'Abrir a fila' },
      },
      {
        titulo: 'Imagens e arquivos direto no texto',
        texto: 'Na descrição e nas mensagens, cole um print com Ctrl+V, arraste um arquivo ou use o clipe; imagens aparecem como miniatura.',
      },
      {
        titulo: 'Tempo gasto por chamado',
        texto: 'O Dashboard e a página de cada chamado mostram há quanto tempo ele está aberto e quanto tempo ficou em andamento.',
        link: { rota: '/dashboard', rotulo: 'Ver no Dashboard' },
      },
      {
        titulo: 'Sua paleta de cores',
        texto: 'Em "Meu perfil" você escolhe as cores da plataforma só para você, sem mudar as dos colegas.',
        link: { rota: '/perfil', rotulo: 'Ir para Meu perfil' },
      },
      {
        titulo: 'Plataforma mais rápida',
        texto: 'As telas que você já abriu aparecem na hora quando você volta a elas, e os carregamentos ficaram mais leves.',
      },
    ],
  },
  {
    versao: 2,
    data: '2026-12-07',
    itens: [
      {
        titulo: 'Rotinas: chamados que se repetem',
        texto: 'Ao abrir um chamado, escolha "Rotina" e defina a frequência: de diária a anual, ou personalizada. Cada período vira uma tarefa com prazo, que você marca como feita ou justifica.',
        link: { rota: '/chamados/novo', rotulo: 'Criar uma rotina' },
      },
      {
        titulo: 'Aba Rotinas na fila do projeto',
        texto: 'A fila ganhou a aba Rotinas, com o que está atrasado, o que vence hoje e o que vem a seguir. Rotinas sempre aparecem com o símbolo ↻.',
        link: { rota: '/fila', rotulo: 'Abrir a fila' },
      },
      {
        titulo: 'Avisos no sino',
        texto: 'O sino no topo da tela avisa quando uma rotina sua vence em breve, vence hoje ou está atrasada. Sem responsável, o aviso vai para os administradores.',
      },
      {
        titulo: 'Minhas rotinas no Dashboard',
        texto: 'O Dashboard mostra as rotinas em que você é responsável. Os gráficos de chamados passaram a contar só os chamados comuns.',
        link: { rota: '/dashboard', rotulo: 'Ver no Dashboard' },
      },
      {
        titulo: 'Transformar um chamado em rotina',
        texto: 'Um chamado que vive voltando pode virar rotina: na página dele, use "Converter em rotina". O histórico é mantido.',
      },
    ],
  },
];

export const VERSAO_ATUAL_DAS_NOVIDADES = Math.max(...NOVIDADES.map((v) => v.versao));

export function novidadesDaVersao(versao = VERSAO_ATUAL_DAS_NOVIDADES): VersaoDeNovidades {
  return NOVIDADES.find((v) => v.versao === versao) ?? NOVIDADES[NOVIDADES.length - 1];
}
