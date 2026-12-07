// Funções compartilhadas pelas telas de quartos, internações e histórico.
const API = 'http://localhost:8080';
const campo = id => document.getElementById(id);

const TIPOS_QUARTO = { ENFERMARIA: 'Enfermaria', APARTAMENTO: 'Apartamento', UTI: 'UTI', ISOLAMENTO: 'Isolamento' };

/** Chama a API e devolve o JSON; em erro, lança Error com a mensagem enviada pelo back-end. */
async function chamar(caminho, opcoes = {}) {
  let resposta;
  try {
    resposta = await fetch(API + caminho, { headers: { 'Content-Type': 'application/json' }, ...opcoes });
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

/** Mostra uma mensagem de sucesso ou erro na caixa indicada (com a lista de campos inválidos, se houver). */
function mostrarMensagem(texto, tipo = 'erro', campos, idCaixa = 'mensagem') {
  const caixa = campo(idCaixa);
  if (!texto) {
    caixa.className = 'alerta oculto';
    caixa.textContent = '';
    return;
  }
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

/** Preenche o corpo da tabela; cada linha é uma lista de textos ou de elementos (botões). */
function preencherTabela(corpo, linhas, colunas, vazio) {
  corpo.innerHTML = '';
  if (linhas.length === 0) {
    const celula = corpo.insertRow().insertCell();
    celula.colSpan = colunas;
    celula.textContent = vazio;
    return;
  }
  linhas.forEach(celulas => {
    const tr = corpo.insertRow();
    celulas.forEach(valor => {
      const td = tr.insertCell();
      if (valor instanceof Node) td.appendChild(valor);
      else if (Array.isArray(valor)) valor.forEach(item => td.append(item, ' '));
      else td.textContent = valor ?? '—';
    });
  });
}

function botao(texto, classe, acao) {
  const b = document.createElement('button');
  b.type = 'button';
  b.className = classe;
  b.textContent = texto;
  b.addEventListener('click', acao);
  return b;
}

function etiqueta(texto, classe) {
  const span = document.createElement('span');
  span.className = 'etiqueta ' + classe;
  span.textContent = texto;
  return span;
}

const formatarData = iso => (iso ? iso.split('-').reverse().join('/') : '—');

function hojeIso() {
  const agora = new Date();
  return new Date(agora.getTime() - agora.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}
