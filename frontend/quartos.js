// Tela de quartos: cadastro, lista com filtro de disponíveis e indicadores de ocupação (GET /quartos/ocupacao).

async function carregarIndicadores() {
  const ocupacao = await chamar('/quartos/ocupacao');
  campo('ind-total').textContent = ocupacao.totalQuartos;
  campo('ind-disponiveis').textContent = ocupacao.quartosDisponiveis;
  campo('ind-ocupados').textContent = ocupacao.quartosOcupados;
  campo('ind-leitos').textContent = ocupacao.leitosLivres + ' / ' + ocupacao.capacidadeTotal;
  campo('ind-taxa').textContent = ocupacao.taxaOcupacao.toLocaleString('pt-BR') + '%';
  preencherTabela(campo('por-tipo'), Object.entries(ocupacao.porTipo).map(([tipo, resumo]) => [
    TIPOS_QUARTO[tipo], resumo.quartos, resumo.disponiveis, resumo.ocupados, resumo.leitosLivres,
  ]), 5, 'Nenhum quarto cadastrado.');
}

async function carregarQuartos() {
  const parametros = new URLSearchParams();
  if (campo('filtro-tipo').value) parametros.set('tipo', campo('filtro-tipo').value);
  const rota = campo('so-disponiveis').checked ? '/quartos/disponiveis' : '/quartos';
  const quartos = await chamar(rota + '?' + parametros);

  preencherTabela(campo('lista'), quartos.map(q => {
    const ocupacao = document.createElement('div');
    ocupacao.textContent = q.ocupacaoAtual + '/' + q.capacidadeMaxima;
    const barra = document.createElement('div');
    barra.className = 'ocupacao';
    barra.innerHTML = '<div></div>';
    barra.firstChild.style.width = (100 * q.ocupacaoAtual / q.capacidadeMaxima) + '%';
    ocupacao.appendChild(barra);
    return [
      q.numero, q.andar, TIPOS_QUARTO[q.tipo], q.capacidadeMaxima, ocupacao, q.vagasLivres,
      etiqueta(q.situacao === 'DISPONIVEL' ? 'Disponível' : 'Ocupado', q.situacao),
      [botao('Editar', 'sec', () => editar(q)), botao('Excluir', 'perigo', () => excluir(q))],
    ];
  }), 8, campo('so-disponiveis').checked ? 'Nenhum quarto com vaga.' : 'Nenhum quarto cadastrado.');
}

async function recarregar() {
  await Promise.all([carregarIndicadores(), carregarQuartos()]);
}

function editar(quarto) {
  campo('quarto-id').value = quarto.id;
  campo('numero').value = quarto.numero;
  campo('andar').value = quarto.andar;
  campo('tipo').value = quarto.tipo;
  campo('capacidade').value = quarto.capacidadeMaxima;
  campo('titulo-form').textContent = 'Editar quarto ' + quarto.numero;
  campo('salvar').textContent = 'Salvar alterações';
  campo('form-quarto').scrollIntoView({ behavior: 'smooth' });
}

async function excluir(quarto) {
  if (!confirm('Excluir o quarto ' + quarto.numero + '?')) return;
  try {
    await chamar('/quartos/' + quarto.id, { method: 'DELETE' });
    mostrarMensagem('Quarto ' + quarto.numero + ' excluído.', 'sucesso');
    await recarregar();
  } catch (erro) {
    mostrarMensagem(erro.message, 'erro', erro.campos);
  }
}

function limparFormulario() {
  campo('quarto-id').value = '';
  campo('titulo-form').textContent = 'Cadastrar quarto';
  campo('salvar').textContent = 'Salvar quarto';
}

campo('form-quarto').addEventListener('submit', async evento => {
  evento.preventDefault();
  const id = campo('quarto-id').value;
  const corpo = {
    numero: Number(campo('numero').value),
    andar: Number(campo('andar').value),
    tipo: campo('tipo').value,
    capacidadeMaxima: Number(campo('capacidade').value),
  };
  try {
    const quarto = await chamar(id ? '/quartos/' + id : '/quartos', {
      method: id ? 'PUT' : 'POST', body: JSON.stringify(corpo),
    });
    mostrarMensagem('Quarto ' + quarto.numero + (id ? ' atualizado.' : ' cadastrado.'), 'sucesso');
    campo('form-quarto').reset();
    await recarregar();
  } catch (erro) {
    mostrarMensagem(erro.message, 'erro', erro.campos);
  }
});

campo('form-quarto').addEventListener('reset', limparFormulario);
campo('so-disponiveis').addEventListener('change', () => carregarQuartos().catch(e => mostrarMensagem(e.message)));
campo('filtro-tipo').addEventListener('change', () => carregarQuartos().catch(e => mostrarMensagem(e.message)));

recarregar().catch(erro => {
  mostrarMensagem(erro.message);
  campo('lista').innerHTML = '<tr><td colspan="8">Não foi possível carregar os quartos.</td></tr>';
  campo('por-tipo').innerHTML = '<tr><td colspan="5">—</td></tr>';
});
