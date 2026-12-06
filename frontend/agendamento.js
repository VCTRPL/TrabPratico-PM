const API = 'http://localhost:8080';

const CATEGORIA_POR_TIPO = { ROTINA: 'CLINICO_GERAL', ESPECIALIZADA: 'ESPECIALISTA', CIRURGIA: 'CIRURGIAO' };
const SITUACOES_FINAIS = ['CONCLUIDA', 'CANCELADA', 'NAO_COMPARECEU', 'CONCLUIDO', 'CANCELADO'];

const campo = id => document.getElementById(id);
let profissionais = [];

async function chamar(caminho, opcoes = {}) {
  let resposta;
  try {
    resposta = await fetch(API + caminho, {
      headers: { 'Content-Type': 'application/json' },
      ...opcoes,
    });
  } catch (e) {
    throw new Error('Não foi possível conectar à API em ' + API + '. Verifique se o back-end está rodando.');
  }
  const corpo = resposta.status === 204 ? null : await resposta.json().catch(() => null);
  if (!resposta.ok) {
    const erro = new Error(corpo?.mensagem || 'Erro ' + resposta.status + ' ao processar a requisição.');
    erro.campos = corpo?.campos;
    throw erro;
  }
  return corpo;
}

function mostrarMensagem(texto, tipo, campos) {
  const caixa = campo('mensagem');
  caixa.className = 'alerta ' + tipo;
  caixa.textContent = texto;
  if (campos) {
    const lista = document.createElement('ul');
    Object.values(campos).forEach(descricao => {
      const item = document.createElement('li');
      item.textContent = descricao;
      lista.appendChild(item);
    });
    caixa.appendChild(lista);
  }
  caixa.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

function preencherSelect(select, itens, rotulo) {
  select.length = 1;
  itens.forEach(item => select.add(new Option(rotulo(item), item.id)));
}

function atualizarCampos() {
  const tipo = campo('tipo').value;
  document.querySelectorAll('[data-tipos]').forEach(rotulo => {
    rotulo.classList.toggle('oculto', !rotulo.dataset.tipos.split(' ').includes(tipo));
  });
  campo('rotulo-especialidade').textContent = tipo === 'CIRURGIA' ? 'Tipo de cirurgia' : 'Especialidade';
  const categoria = CATEGORIA_POR_TIPO[tipo];
  preencherSelect(campo('profissional'), profissionais.filter(p => p.tipo === categoria),
    p => p.nome + (p.areaAtuacao ? ' — ' + p.areaAtuacao : ''));
  campo('especialidade').value = '';
}

function sugerirEspecialidade() {
  const escolhido = profissionais.find(p => String(p.id) === campo('profissional').value);
  if (escolhido && campo('tipo').value !== 'ROTINA') {
    campo('especialidade').value = escolhido.areaAtuacao || '';
  }
}

async function carregarCadastros() {
  const [pacientes, listaProfissionais, salas] = await Promise.all([
    chamar('/pacientes'), chamar('/profissionais'), chamar('/salas-cirurgicas'),
  ]);
  profissionais = listaProfissionais;
  preencherSelect(campo('paciente'), pacientes, p => p.nome + ' (' + p.cpf + ')');
  preencherSelect(campo('sala'), salas, s => s.nome);
  atualizarCampos();
}

async function carregarAtendimentos() {
  const consultas = await chamar('/consultas');
  const cirurgioes = profissionais.filter(p => p.tipo === 'CIRURGIAO');
  const procedimentos = (await Promise.all(
    cirurgioes.map(c => chamar('/profissionais/' + c.id + '/procedimentos')))).flat();

  const linhas = [
    ...consultas.map(c => ({
      tipo: { ROTINA: 'Rotina', ESPECIALIZADA: 'Especializada', EMERGENCIA: 'Emergência' }[c.tipo],
      paciente: c.pacienteNome, profissional: c.profissionalNome, data: c.data, horario: c.horario,
      detalhe: c.motivo || c.especialidade || c.queixa || '', situacao: c.situacao,
      cancelar: c.tipo === 'EMERGENCIA' ? null : () => cancelarConsulta(c.id),
    })),
    ...procedimentos.map(p => ({
      tipo: 'Cirurgia', paciente: p.pacienteNome, profissional: p.cirurgiaoNome, data: p.data, horario: p.horario,
      detalhe: p.tipoCirurgia + (p.salaNome ? ' — ' + p.salaNome : ''), situacao: p.status,
      cancelar: () => cancelarCirurgia(p.id),
    })),
  ].sort((a, b) => (a.data + a.horario).localeCompare(b.data + b.horario));

  const corpo = campo('lista');
  corpo.innerHTML = '';
  if (linhas.length === 0) {
    corpo.innerHTML = '<tr><td colspan="8">Nenhum atendimento agendado.</td></tr>';
    return;
  }
  linhas.forEach(linha => {
    const tr = corpo.insertRow();
    const data = linha.data.split('-').reverse().join('/');
    [linha.tipo, linha.paciente, linha.profissional, data, linha.horario.slice(0, 5), linha.detalhe, linha.situacao]
      .forEach(valor => { tr.insertCell().textContent = valor; });
    const acoes = tr.insertCell();
    if (linha.cancelar && !SITUACOES_FINAIS.includes(linha.situacao)) {
      const botao = document.createElement('button');
      botao.type = 'button';
      botao.className = 'perigo';
      botao.textContent = 'Cancelar';
      botao.addEventListener('click', () => executar(linha.cancelar, 'Atendimento cancelado.'));
      acoes.appendChild(botao);
    }
  });
}

function cancelarConsulta(id) {
  return chamar('/consultas/' + id + '/situacao', {
    method: 'PATCH', body: JSON.stringify({ situacao: 'CANCELADA' }),
  });
}

function cancelarCirurgia(id) {
  return chamar('/procedimentos/' + id + '/cancelar', { method: 'POST' });
}

function montarPedido() {
  const tipo = campo('tipo').value;
  const base = {
    pacienteId: Number(campo('paciente').value),
    data: campo('data').value,
    horario: campo('horario').value,
  };
  if (tipo === 'CIRURGIA') {
    const termino = campo('termino').value;
    return {
      rota: '/profissionais/' + campo('profissional').value + '/procedimentos',
      corpo: {
        ...base,
        terminoPrevisto: termino ? base.data + 'T' + termino : null,
        tipoCirurgia: campo('especialidade').value,
        descricao: campo('descricao').value,
        observacoesPreOperatorias: campo('observacoes').value,
        salaId: campo('sala').value ? Number(campo('sala').value) : null,
      },
    };
  }
  return {
    rota: '/consultas',
    corpo: {
      ...base,
      tipo,
      profissionalId: Number(campo('profissional').value),
      motivo: tipo === 'ROTINA' ? campo('motivo').value : null,
      especialidade: tipo === 'ESPECIALIZADA' ? campo('especialidade').value : null,
    },
  };
}

async function executar(acao, sucesso) {
  try {
    await acao();
    mostrarMensagem(sucesso, 'sucesso');
    await carregarAtendimentos();
  } catch (erro) {
    mostrarMensagem(erro.message, 'erro', erro.campos);
  }
}

campo('tipo').addEventListener('change', atualizarCampos);
campo('profissional').addEventListener('change', sugerirEspecialidade);

campo('form-agendamento').addEventListener('submit', evento => {
  evento.preventDefault();
  const { rota, corpo } = montarPedido();
  executar(() => chamar(rota, { method: 'POST', body: JSON.stringify(corpo) }), 'Atendimento agendado com sucesso.');
});

campo('form-agendamento').addEventListener('reset', () => setTimeout(atualizarCampos));

campo('form-sala').addEventListener('submit', async evento => {
  evento.preventDefault();
  try {
    const sala = await chamar('/salas-cirurgicas', {
      method: 'POST', body: JSON.stringify({ nome: campo('nome-sala').value }),
    });
    campo('sala').add(new Option(sala.nome, sala.id));
    campo('nome-sala').value = '';
    mostrarMensagem('Sala ' + sala.nome + ' cadastrada.', 'sucesso');
  } catch (erro) {
    mostrarMensagem(erro.message, 'erro', erro.campos);
  }
});

carregarCadastros()
  .then(carregarAtendimentos)
  .catch(erro => {
    mostrarMensagem(erro.message, 'erro');
    campo('lista').innerHTML = '<tr><td colspan="8">Não foi possível carregar os atendimentos.</td></tr>';
  });
