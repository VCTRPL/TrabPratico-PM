// Filtros de atendimentos e fila de emergências (GET /atendimentos e /atendimentos/emergencias).
// Fica separado do agendamento.js e usa IDs com o prefixo "f-" para as duas partes da tela não se misturarem.
(() => {
  const API = 'http://localhost:8080';
  const MODALIDADES = { ROTINA: 'Rotina', ESPECIALIZADA: 'Especializada', EMERGENCIA: 'Emergência', CIRURGIA: 'Cirurgia' };
  const PRIORIDADES = { CRITICA: 'Crítica', ALTA: 'Alta', MODERADA: 'Moderada', BAIXA: 'Baixa' };
  const el = id => document.getElementById(id);

  async function buscar(caminho) {
    let resposta;
    try {
      resposta = await fetch(API + caminho);
    } catch (e) {
      throw new Error('Não foi possível conectar à API em ' + API + '. Verifique se o back-end está rodando.');
    }
    const corpo = await resposta.json().catch(() => null);
    if (!resposta.ok) {
      throw new Error(corpo?.mensagem || 'Erro ' + resposta.status + ' ao buscar os atendimentos.');
    }
    return corpo;
  }

  function avisar(texto) {
    const caixa = el('f-mensagem');
    caixa.className = texto ? 'alerta erro' : 'alerta oculto';
    caixa.textContent = texto || '';
  }

  const dataBr = iso => iso.split('-').reverse().join('/');

  function preencherTabela(corpo, linhas, colunas, vazio) {
    corpo.innerHTML = '';
    if (linhas.length === 0) {
      corpo.innerHTML = '<tr><td colspan="' + colunas + '">' + vazio + '</td></tr>';
      return;
    }
    linhas.forEach(celulas => {
      const tr = corpo.insertRow();
      celulas.forEach(celula => {
        const td = tr.insertCell();
        if (celula instanceof Node) {
          td.appendChild(celula);
        } else {
          td.textContent = celula ?? '';
        }
      });
    });
  }

  function montarParametros() {
    const parametros = new URLSearchParams();
    if (el('f-paciente').value) parametros.append('pacienteId', el('f-paciente').value);
    if (el('f-profissional').value) parametros.append('profissionalId', el('f-profissional').value);
    el('f-modalidade').value.split(',').filter(Boolean).forEach(m => parametros.append('modalidade', m));
    if (el('f-situacao').value) parametros.append('situacao', el('f-situacao').value);
    if (el('f-inicio').value) parametros.append('inicio', el('f-inicio').value);
    if (el('f-fim').value) parametros.append('fim', el('f-fim').value);
    return parametros.toString();
  }

  async function filtrar() {
    try {
      avisar('');
      const consulta = montarParametros();
      const atendimentos = await buscar('/atendimentos' + (consulta ? '?' + consulta : ''));
      el('f-titulo').textContent = 'Resultado (' + atendimentos.length + ')';
      preencherTabela(el('f-lista'), atendimentos.map(a => [
        MODALIDADES[a.modalidade], a.pacienteNome, a.profissionalNome, dataBr(a.data), a.horario.slice(0, 5),
        a.detalhe, a.situacao,
      ]), 7, 'Nenhum atendimento encontrado com esses filtros.');
    } catch (erro) {
      avisar(erro.message);
    }
  }

  async function carregarFila() {
    try {
      const situacao = el('f-fila-situacao').value;
      const emergencias = await buscar('/atendimentos/emergencias' + (situacao ? '?situacao=' + situacao : ''));
      preencherTabela(el('f-fila'), emergencias.map(e => {
        const prioridade = document.createElement('span');
        prioridade.className = 'prioridade ' + e.prioridade;
        prioridade.textContent = PRIORIDADES[e.prioridade];
        return [prioridade, e.pacienteNome, e.profissionalNome, dataBr(e.data) + ' ' + e.horario.slice(0, 5),
          e.detalhe, e.situacao];
      }), 6, 'Nenhuma emergência nesta situação.');
    } catch (erro) {
      avisar(erro.message);
    }
  }

  async function carregarOpcoes() {
    const [pacientes, profissionais] = await Promise.all([buscar('/pacientes'), buscar('/profissionais')]);
    pacientes.forEach(p => el('f-paciente').add(new Option(p.nome, p.id)));
    profissionais.forEach(p => el('f-profissional').add(new Option(p.nome, p.id)));
  }

  el('form-filtros').addEventListener('submit', evento => {
    evento.preventDefault();
    filtrar();
  });
  el('form-filtros').addEventListener('reset', () => setTimeout(filtrar));
  el('f-fila-situacao').addEventListener('change', carregarFila);

  carregarOpcoes()
    .then(() => Promise.all([filtrar(), carregarFila()]))
    .catch(erro => avisar(erro.message));
})();
