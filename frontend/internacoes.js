// Tela de internações: internar (POST /internacoes), dar alta (POST /internacoes/{id}/alta) e listar.

async function carregarQuartosDisponiveis() {
  const quartos = await chamar('/quartos/disponiveis');
  preencherSelect(campo('quarto'), quartos, q =>
    q.numero + ' — ' + TIPOS_QUARTO[q.tipo] + ', ' + q.andar + 'º andar (' + q.vagasLivres + ' vaga'
    + (q.vagasLivres > 1 ? 's' : '') + ')');
}

async function carregarCadastros() {
  const [pacientes, profissionais] = await Promise.all([chamar('/pacientes'), chamar('/profissionais')]);
  preencherSelect(campo('paciente'), pacientes, p => p.nome + ' (' + p.cpf + ')');
  preencherSelect(campo('profissional'), profissionais, p => p.nome + (p.areaAtuacao ? ' — ' + p.areaAtuacao : ''));
  await carregarQuartosDisponiveis();
}

async function carregarInternacoes() {
  const internacoes = await chamar('/internacoes' + (campo('so-ativas').checked ? '?ativas=true' : ''));
  preencherTabela(campo('lista'), internacoes.map(i => [
    linkHistorico(i), i.profissionalNome, i.quartoNumero, formatarData(i.dataEntrada),
    formatarData(i.dataPrevistaAlta), formatarData(i.dataEfetivaAlta),
    i.ativa ? etiqueta('Internado', 'ativa') : etiqueta('Alta', 'encerrada'),
    i.ativa
      ? [botao('Dar alta', '', () => darAlta(i)), botao('Excluir', 'perigo', () => excluir(i))]
      : [botao('Excluir', 'perigo', () => excluir(i))],
  ]), 8, campo('so-ativas').checked ? 'Nenhum paciente internado no momento.' : 'Nenhuma internação registrada.');
}

function linkHistorico(internacao) {
  const link = document.createElement('a');
  link.href = 'historico.html?paciente=' + internacao.pacienteId;
  link.title = 'Ver histórico de internações';
  link.textContent = internacao.pacienteNome;
  return link;
}

async function executar(acao, sucesso) {
  try {
    await acao();
    mostrarMensagem(sucesso, 'sucesso');
    await Promise.all([carregarInternacoes(), carregarQuartosDisponiveis()]);
    return true;
  } catch (erro) {
    mostrarMensagem(erro.message, 'erro', erro.campos);
    return false;
  }
}

function darAlta(internacao) {
  const data = campo('data-alta').value || hojeIso();
  if (!confirm('Dar alta a ' + internacao.pacienteNome + ' em ' + formatarData(data) + '? A vaga do quarto '
    + internacao.quartoNumero + ' será liberada.')) return;
  executar(() => chamar('/internacoes/' + internacao.id + '/alta', {
    method: 'POST', body: JSON.stringify({ dataAlta: data }),
  }), 'Alta registrada para ' + internacao.pacienteNome + '. A vaga do quarto ' + internacao.quartoNumero
    + ' foi liberada.');
}

function excluir(internacao) {
  if (!confirm('Excluir o registro de internação de ' + internacao.pacienteNome + '?')) return;
  executar(() => chamar('/internacoes/' + internacao.id, { method: 'DELETE' }), 'Internação excluída.');
}

campo('form-internacao').addEventListener('submit', async evento => {
  evento.preventDefault();
  const corpo = {
    pacienteId: Number(campo('paciente').value),
    profissionalId: Number(campo('profissional').value),
    quartoId: Number(campo('quarto').value),
    dataEntrada: campo('entrada').value,
    dataPrevistaAlta: campo('prevista').value || null,
    observacoes: campo('observacoes').value,
  };
  const ok = await executar(() => chamar('/internacoes', { method: 'POST', body: JSON.stringify(corpo) }),
    'Internação registrada com sucesso.');
  if (ok) {
    campo('form-internacao').reset();
    campo('entrada').value = hojeIso();
  }
});

campo('so-ativas').addEventListener('change', () => carregarInternacoes().catch(e => mostrarMensagem(e.message)));

campo('entrada').value = hojeIso();
campo('data-alta').value = hojeIso();
carregarCadastros()
  .then(carregarInternacoes)
  .catch(erro => {
    mostrarMensagem(erro.message);
    campo('lista').innerHTML = '<tr><td colspan="8">Não foi possível carregar as internações.</td></tr>';
  });
