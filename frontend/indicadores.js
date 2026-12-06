// Tela de indicadores: consome GET /indicadores/... com o período escolhido.
const API = 'http://localhost:8080';
const MODALIDADES = { ROTINA: 'Rotina', ESPECIALIZADA: 'Especializada', EMERGENCIA: 'Emergência', CIRURGIA: 'Cirurgia' };
const CATEGORIAS = { CLINICO_GERAL: 'Clínico geral', ESPECIALISTA: 'Especialista', CIRURGIAO: 'Cirurgião' };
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
    throw new Error(corpo?.mensagem || 'Erro ' + resposta.status + ' ao carregar os indicadores.');
  }
  return corpo;
}

function avisar(texto) {
  const caixa = el('mensagem');
  caixa.className = texto ? 'alerta erro' : 'alerta oculto';
  caixa.textContent = texto || '';
}

function preencherTabela(corpo, linhas, colunas, vazio) {
  corpo.innerHTML = '';
  if (linhas.length === 0) {
    corpo.innerHTML = '<tr><td colspan="' + colunas + '">' + vazio + '</td></tr>';
    return;
  }
  linhas.forEach(celulas => {
    const tr = corpo.insertRow();
    celulas.forEach(valor => { tr.insertCell().textContent = valor; });
  });
}

function desenharBarras(contagem) {
  const maior = Math.max(1, ...Object.values(contagem));
  const area = el('por-modalidade');
  area.innerHTML = '';
  Object.entries(contagem).forEach(([modalidade, total]) => {
    const linha = document.createElement('div');
    linha.className = 'barra';
    const rotulo = document.createElement('span');
    rotulo.textContent = MODALIDADES[modalidade];
    const trilho = document.createElement('div');
    trilho.className = 'trilho';
    const preenchido = document.createElement('div');
    preenchido.className = 'preenchido';
    preenchido.style.width = (100 * total / maior) + '%';
    trilho.appendChild(preenchido);
    const numero = document.createElement('strong');
    numero.textContent = total;
    linha.append(rotulo, trilho, numero);
    area.appendChild(linha);
  });
}

async function atualizar() {
  try {
    avisar('');
    const periodo = 'inicio=' + el('inicio').value + '&fim=' + el('fim').value;
    const [realizadas, porModalidade, porProfissional] = await Promise.all([
      buscar('/indicadores/consultas-realizadas?' + periodo),
      buscar('/indicadores/atendimentos-por-modalidade?' + periodo),
      buscar('/indicadores/atendimentos-por-profissional?' + periodo),
    ]);

    el('total-realizadas').textContent = realizadas.total;
    el('total-rotina').textContent = realizadas.porModalidade.ROTINA ?? 0;
    el('total-especializada').textContent = realizadas.porModalidade.ESPECIALIZADA ?? 0;
    preencherTabela(el('por-dia'),
      Object.entries(realizadas.porDia).map(([dia, total]) => [dia.split('-').reverse().join('/'), total]),
      2, 'Nenhuma consulta realizada no período.');

    desenharBarras(porModalidade);

    preencherTabela(el('por-profissional'), porProfissional.map(p => [
      p.profissionalNome, CATEGORIAS[p.tipo],
      p.porModalidade.ROTINA ?? 0, p.porModalidade.ESPECIALIZADA ?? 0,
      p.porModalidade.EMERGENCIA ?? 0, p.porModalidade.CIRURGIA ?? 0, p.total,
    ]), 7, 'Nenhum atendimento no período.');
  } catch (erro) {
    avisar(erro.message);
  }
}

// Período inicial: do primeiro dia do mês atual até o último dia do mês seguinte.
const hoje = new Date();
const iso = data => new Date(data.getTime() - data.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
el('inicio').value = iso(new Date(hoje.getFullYear(), hoje.getMonth(), 1));
el('fim').value = iso(new Date(hoje.getFullYear(), hoje.getMonth() + 2, 0));

el('form-periodo').addEventListener('submit', evento => {
  evento.preventDefault();
  atualizar();
});

atualizar();
