// Demonstração do StockNex: tudo roda no navegador, sem servidor. Os dados ficam no localStorage.
const CHAVE = 'stocknex-demo';
const ex = (id, codigo, nome, categoria, local, qtd, min, max, preco) => ({ id, codigo, nome, categoria, local, qtd, min, max, preco });
const exemplos = () => ({
  itens: [
    ex(1, 'RES-10K', 'Resistor 10 kΩ 1/4 W', 'Resistores', 'A1-G1', 850, 200, 1000, 0.05),
    ex(2, 'CAP-100UF', 'Capacitor 100 µF 25 V', 'Capacitores', 'A1-G2', 40, 100, 500, 0.35),
    ex(3, 'LED-VM5', 'LED vermelho 5 mm', 'Optoeletrônicos', 'A2-G1', 620, 100, 500, 0.18),
    ex(4, 'ATM328P', 'Microcontrolador ATmega328P', 'Circuitos integrados', 'B1-G1', 24, 10, 60, 18.9),
    ex(5, 'NE555', 'Temporizador NE555', 'Circuitos integrados', 'B1-G2', 8, 20, 100, 1.2),
    ex(6, 'BC547', 'Transistor NPN BC547', 'Transistores', 'A2-G2', 310, 100, 600, 0.22)
  ],
  movs: [{ id: 4, tipo: 'Saída', qtd: 6, data: '10/12/2026' }, { id: 2, tipo: 'Saída', qtd: 60, data: '09/12/2026' }, { id: 1, tipo: 'Entrada', qtd: 500, data: '08/12/2026' }]
});

let db;
try { db = JSON.parse(localStorage.getItem(CHAVE)); } catch (e) { /* sem armazenamento */ }
db = db || exemplos();
const salvar = () => { try { localStorage.setItem(CHAVE, JSON.stringify(db)); } catch (e) { /* ignora */ } };

const app = document.getElementById('app');
const esc = t => String(t).replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
const brl = v => v.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
const status = i => i.qtd < i.min ? ['status-baixo', 'Abaixo do mínimo'] : i.qtd > i.max ? ['status-alto', 'Acima do máximo'] : ['status-ok', 'Adequado'];
const selo = i => `<span class="status ${status(i)[0]}">${status(i)[1]}</span>`;
const botao = (href, texto, tipo = 'secundario') => `<a class="botao ${tipo}" href="${href}">${texto}</a>`;

const cabecalho = (titulo, texto) => `<section class="cabecalho"><div><span class="sobretitulo">STOCKNEX</span><h1>${titulo}</h1><p>${texto}</p></div>
  <div class="cabecalho-acoes">${botao('#/', 'Componentes')}${botao('#/mapa', 'Almoxarifado')}${botao('#/graficos', 'Gráficos')}${botao('#/valor', 'Valor em estoque')}${['cad/categorias|Cadastros','cad/fornecedores|Fornecedores','cad/produtos|Produtos / BOM','inventarios|Inventários','relatorios|Relatórios','lote|Lote e etiquetas','leitor|Leitor'].map(x => botao('#/' + x.split('|')[0], x.split('|')[1])).join('')}${botao('#/novo', '＋ Novo componente', 'primario')}</div></section>`;
const painel = (titulo, corpo) => `<section class="painel"><div class="painel-topo"><h2>${titulo}</h2></div>${corpo}</section>`;
const tabela = (colunas, linhas) => `<div class="tabela-wrap"><table><thead><tr>${colunas.map(c => `<th>${c}</th>`).join('')}</tr></thead>
  <tbody>${linhas || `<tr><td colspan="${colunas.length}" class="vazio">Nada por aqui ainda.</td></tr>`}</tbody></table></div>`;

function lista() {
  const baixos = db.itens.filter(i => i.qtd < i.min).length;
  app.innerHTML = cabecalho('Componentes eletrônicos', 'Dados de exemplo, salvos apenas neste navegador.') +
    `<section class="resumo"><div class="resumo-card"><div class="resumo-corpo"><span class="resumo-rotulo">Total de componentes cadastrados</span><strong>${db.itens.length}</strong></div></div>
    <div class="resumo-card"><div class="resumo-corpo"><span class="resumo-rotulo">Abaixo do mínimo</span><strong>${baixos}</strong></div></div></section>` +
    painel('Lista de componentes', `<div class="busca"><input type="search" id="busca" placeholder="Buscar por código, nome ou categoria..."><button class="botao secundario" id="restaurar">Restaurar exemplos</button></div><div id="resultado"></div>`);
  const filtrar = () => {
    const t = document.getElementById('busca').value.toLowerCase();
    document.getElementById('resultado').innerHTML = tabela(['Código', 'Componente', 'Localização', 'Qtd.', 'Status', 'Ações'],
      db.itens.filter(i => `${i.codigo} ${i.nome} ${i.categoria}`.toLowerCase().includes(t)).map(i =>
        `<tr><td class="codigo">${esc(i.codigo)}</td><td><strong>${esc(i.nome)}</strong><small class="subtexto">${esc(i.categoria)}</small></td><td>${esc(i.local)}</td><td>${i.qtd}</td><td>${selo(i)}</td>
        <td class="acoes"><div class="acoes-grupo"><a href="#/item/${i.id}">Detalhes</a><a href="#/editar/${i.id}">Editar</a></div></td></tr>`).join(''));
  };
  document.getElementById('busca').oninput = filtrar;
  document.getElementById('restaurar').onclick = () => { if (confirm('Voltar aos dados de exemplo?')) { db = exemplos(); salvar(); lista(); } };
  filtrar();
}

function detalhe(i) {
  app.innerHTML = `<a class="voltar" href="#/">← Voltar</a>` + cabecalho(esc(i.nome), `${esc(i.codigo)} • ${esc(i.local)} ${selo(i)}`) +
    painel('Movimentar estoque', `<form class="busca" id="mov"><input type="number" name="qtd" min="1" step="1" required placeholder="Quantidade (atual: ${i.qtd})">
      <button class="botao primario" value="Entrada">Entrada</button><button class="botao secundario" value="Saída">Saída</button><button type="button" class="botao secundario" id="excluir">Excluir item</button></form>`) +
    painel('Histórico', tabela(['Data', 'Tipo', 'Qtd.', 'Antes', 'Depois', 'Origem'], db.movs.filter(m => m.id === i.id).map(m => `<tr><td>${m.data}</td><td>${m.tipo}</td><td>${m.qtd}</td><td>${m.antes ?? '-'}</td><td>${m.depois ?? '-'}</td><td>${m.origem || '-'}</td></tr>`).join('')));
  document.getElementById('mov').onsubmit = e => {
    e.preventDefault();
    const qtd = Number(e.target.qtd.value), tipo = e.submitter.value;
    if (tipo === 'Saída' && qtd > i.qtd) return alert(`Há apenas ${i.qtd} unidade(s) em estoque.`);
        mover(i, tipo, qtd, 'Manual');
    salvar(); detalhe(i);
  };
  document.getElementById('excluir').onclick = () => {
    if (!confirm('Deseja realmente excluir este componente?')) return;
    db.itens = db.itens.filter(x => x !== i); salvar(); location.hash = '#/';
  };
}

function formulario(i) {
  const campos = [['codigo', 'Código'], ['nome', 'Nome'], ['categoria', 'Categoria'], ['local', 'Localização (ex.: A1-G1)'], ['qtd', 'Quantidade'], ['min', 'Estoque mínimo'], ['max', 'Estoque máximo'], ['preco', 'Preço unitário (R$)']];
  app.innerHTML = `<a class="voltar" href="#/">← Voltar</a><section class="painel formulario-painel"><div class="painel-topo"><h2>${i ? 'Editar' : 'Novo'} componente</h2></div><form class="form-grid" id="form">
    ${campos.map(([c, r], n) => `<div class="campo"><label for="${c}">${r}</label><input id="${c}" name="${c}" required ${n > 3 ? `type="number" min="0" step="${c === 'preco' ? '0.01' : '1'}"` : ''} value="${i ? esc(i[c]) : ''}"></div>`).join('')}
    <div class="acoes-form campo-largo">${botao('#/', 'Cancelar')}<button class="botao primario">Salvar</button></div></form></section>`;
  document.getElementById('form').onsubmit = e => {
    e.preventDefault();
    const d = Object.fromEntries(new FormData(e.target));
    ['qtd', 'min', 'max', 'preco'].forEach(c => d[c] = Number(d[c]));
    if (i) Object.assign(i, d); else db.itens.push({ id: Date.now(), ...d });
    salvar(); location.hash = '#/';
  };
}

function mapa() {
  const gavetas = {};
  db.itens.forEach(i => (gavetas[i.local] = gavetas[i.local] || []).push(i));
  app.innerHTML = cabecalho('Mapa do almoxarifado', 'Onde cada componente está guardado.') +
    painel('Gavetas', `<div class="mapa-gavetas">${Object.keys(gavetas).sort().map(g => `<div class="mapa-gaveta"><strong>${esc(g)}</strong>${gavetas[g].map(i => `<small class="subtexto"><a href="#/item/${i.id}">${esc(i.codigo)}</a> • ${i.qtd} un.</small>`).join('')}</div>`).join('')}</div>`);
}

function graficos() {
  app.innerHTML = cabecalho('Gráficos', 'Visão rápida do estoque.') + `<section class="grade-graficos">
    <article class="cartao-grafico"><h2>Quantidade x mínimo</h2><div class="area-grafico"><canvas id="g1"></canvas></div></article>
    <article class="cartao-grafico"><h2>Valor por categoria</h2><div class="area-grafico"><canvas id="g2"></canvas></div></article></section>`;
  Chart.defaults.color = document.documentElement.dataset.tema === 'escuro' ? '#cbd5e1' : '#475569';
  const opcoes = { maintainAspectRatio: false };
  new Chart(document.getElementById('g1'), { type: 'bar', options: opcoes, data: { labels: db.itens.map(i => i.codigo), datasets: [{ label: 'Atual', data: db.itens.map(i => i.qtd), backgroundColor: '#2563eb' }, { label: 'Mínimo', data: db.itens.map(i => i.min), backgroundColor: '#f59e0b' }] } });
  const cat = {};
  db.itens.forEach(i => cat[i.categoria] = (cat[i.categoria] || 0) + i.qtd * i.preco);
  new Chart(document.getElementById('g2'), { type: 'doughnut', options: opcoes, data: { labels: Object.keys(cat), datasets: [{ data: Object.values(cat), backgroundColor: ['#2563eb', '#06b6d4', '#10b981', '#f59e0b', '#8b5cf6', '#ef4444'] }] } });
}

function valor() {
  const total = db.itens.reduce((s, i) => s + i.qtd * i.preco, 0);
  app.innerHTML = cabecalho('Valor em estoque', `Total: <strong>${brl(total)}</strong>`) +
    painel('Por componente', tabela(['Código', 'Qtd.', 'Preço unitário', 'Total'], db.itens.map(i => `<tr><td class="codigo">${esc(i.codigo)}</td><td>${i.qtd}</td><td>${brl(i.preco)}</td><td>${brl(i.qtd * i.preco)}</td></tr>`).join(''))) +
    painel('Lista de compras', tabela(['Código', 'Componente', 'Comprar'], db.itens.filter(i => i.qtd < i.min).map(i => `<tr><td class="codigo">${esc(i.codigo)}</td><td>${esc(i.nome)}</td><td>${Math.max(i.max - i.qtd, 0)}</td></tr>`).join('')));
}

function rota() {
  const [, pagina, id] = location.hash.split('/');
  const item = db.itens.find(i => i.id === Number(id));
  if (pagina === 'item' && item) detalhe(item);
  else if (pagina === 'editar' && item) formulario(item);
  else if (pagina === 'novo') formulario();
  else if (window.extras?.[pagina]) window.extras[pagina](id);
  else ({ mapa, graficos, valor }[pagina] || lista)();
  window.scrollTo(0, 0);
}
window.addEventListener('hashchange', rota);
window.addEventListener('stocknex-tema', rota);
rota();
