// Tela de histórico: internações (GET /internacoes/historico/{id}), atendimentos e informações relevantes.
const MODALIDADES = { ROTINA: 'Consulta de rotina', ESPECIALIZADA: 'Consulta especializada', EMERGENCIA: 'Emergência', CIRURGIA: 'Cirurgia' };

async function consultar(pacienteId) {
  const [internacoes, atendimentos, historico] = await Promise.all([
    chamar('/internacoes/historico/' + pacienteId),
    chamar('/atendimentos?pacienteId=' + pacienteId),
    chamar('/pacientes/' + pacienteId + '/historico'),
  ]);

  campo('total-internacoes').textContent = internacoes.totalInternacoes;
  campo('total-dias').textContent = internacoes.totalDiasInternado;
  const atual = internacoes.internacoes.find(i => i.ativa);
  campo('situacao-atual').textContent = atual ? 'Internado (quarto ' + atual.quartoNumero + ')' : 'Sem internação ativa';

  preencherTabela(campo('internacoes'), internacoes.internacoes.map(i => [
    formatarData(i.dataEntrada),
    i.dataSaida ? formatarData(i.dataSaida) : 'prevista ' + formatarData(i.dataPrevistaAlta),
    i.quartoNumero + ' (' + i.quartoAndar + 'º andar)', TIPOS_QUARTO[i.quartoTipo], i.profissionalNome, i.dias,
    i.ativa ? etiqueta('Internado', 'ativa') : etiqueta('Alta', 'encerrada'),
  ]), 7, 'Nenhuma internação registrada para este paciente.');

  preencherTabela(campo('atendimentos'), atendimentos
    .sort((a, b) => (b.data + b.horario).localeCompare(a.data + a.horario))
    .map(a => [formatarData(a.data) + ' ' + a.horario.slice(0, 5), MODALIDADES[a.modalidade], a.profissionalNome,
      a.detalhe, a.situacao]), 5, 'Nenhum atendimento registrado para este paciente.');

  mostrarInformacoes(historico.informacoesRelevantes);
  campo('resultado').classList.remove('oculto');
}

function mostrarInformacoes(informacoes) {
  const lista = campo('informacoes');
  lista.innerHTML = '';
  if (informacoes.length === 0) {
    lista.innerHTML = '<li>Nenhuma informação registrada.</li>';
    return;
  }
  informacoes.forEach(texto => {
    const item = document.createElement('li');
    item.textContent = texto;
    lista.appendChild(item);
  });
}

campo('form-paciente').addEventListener('submit', async evento => {
  evento.preventDefault();
  mostrarMensagem('');
  try {
    await consultar(campo('paciente').value);
    history.replaceState(null, '', '?paciente=' + campo('paciente').value);
  } catch (erro) {
    campo('resultado').classList.add('oculto');
    mostrarMensagem(erro.message);
  }
});

campo('form-informacao').addEventListener('submit', async evento => {
  evento.preventDefault();
  try {
    const historico = await chamar('/pacientes/' + campo('paciente').value + '/historico', {
      method: 'POST', body: JSON.stringify({ informacao: campo('informacao').value }),
    });
    mostrarInformacoes(historico.informacoesRelevantes);
    campo('informacao').value = '';
    mostrarMensagem('Informação adicionada ao histórico.', 'sucesso');
  } catch (erro) {
    mostrarMensagem(erro.message, 'erro', erro.campos);
  }
});

chamar('/pacientes')
  .then(pacientes => {
    preencherSelect(campo('paciente'), pacientes, p => p.nome + ' (' + p.cpf + ')');
    const escolhido = new URLSearchParams(location.search).get('paciente');
    if (escolhido && pacientes.some(p => String(p.id) === escolhido)) {
      campo('paciente').value = escolhido;
      return consultar(escolhido);
    }
  })
  .catch(erro => mostrarMensagem(erro.message));
