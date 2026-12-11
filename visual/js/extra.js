// Funções extras da demonstração (tudo no navegador)
const $ = s => app.querySelector(s);
const hoje = () => new Date().toLocaleDateString('pt-BR');
const iso = d => d.split('/').reverse().join('-');
const novoId = () => Date.now() + Math.floor(Math.random() * 999);
function mover(i, tipo, qtd, origem) {
  const antes = i.qtd;
  i.qtd = tipo === 'Entrada' ? antes + qtd : tipo === 'Saída' ? antes - qtd : qtd;
  db.movs.unshift({ id: i.id, tipo, qtd: tipo === 'Ajuste' ? i.qtd - antes : qtd, antes, depois: i.qtd, origem, data: hoje() });
}
function D() {
  if (!db.cad) db.cad = {
    categorias: [...new Set(db.itens.map(i => i.categoria))].map((nome, n) => ({ id: n + 1, nome })),
    setores: [{ id: 1, nome: 'Setor A' }], estantes: [{ id: 1, nome: 'Estante 01', setor: 1 }],
    prateleiras: [{ id: 1, nome: 'Prateleira 1', estante: 1 }], gavetas: ['A1-G1', 'A1-G2', 'A2-G1', 'A2-G2', 'B1-G1', 'B1-G2'].map((nome, n) => ({ id: n + 1, nome, prateleira: 1 })),
    fornecedores: [{ id: 1, nome: 'Eletrônica Exemplo', contato: 'vendas@exemplo.com' }],
    vinculos: [{ id: 1, componente: 5, fornecedor: 1, preco: 1.1, prazo: 7, link: 'https://exemplo.com', preferencial: 'Sim' }],
    produtos: [{ id: 1, nome: 'Pisca-LED' }], bom: [{ id: 1, produto: 1, componente: 5, qtd: 1 }, { id: 2, produto: 1, componente: 3, qtd: 2 }],
    inventarios: []
  };
  return db.cad;
}
// Cadastros: campo "x>lista" aponta para outro cadastro
const defs = {
  categorias: ['nome'], setores: ['nome'], estantes: ['nome', 'setor>setores'], prateleiras: ['nome', 'estante>estantes'], gavetas: ['nome', 'prateleira>prateleiras'],
  fornecedores: ['nome', 'contato'], vinculos: ['componente>itens', 'fornecedor>fornecedores', 'preco#', 'prazo#', 'link', 'preferencial?'],
  produtos: ['nome'], bom: ['produto>produtos', 'componente>itens', 'qtd#']
};
const listaDe = t => t === 'itens' ? db.itens : D()[t];
const nomeDe = (t, id) => esc(listaDe(t).find(x => x.id === Number(id))?.nome || '-');
const usado = (t, x) => (t === 'categorias' && db.itens.some(i => i.categoria === x.nome)) || (t === 'gavetas' && db.itens.some(i => i.local === x.nome)) ||
  Object.entries(defs).some(([o, cs]) => cs.some(c => c.split('>')[1] === t && D()[o].some(y => Number(y[c.split('>')[0]]) === x.id)));
function cad(tipo, editando) {
  if (!defs[tipo]) tipo = 'categorias';
  const campos = defs[tipo].map(c => ({ n: c.split(/[>#?]/)[0], ref: c.split('>')[1], num: c.endsWith('#'), sim: c.endsWith('?') }));
  const dados = D()[tipo], e = editando || {};
  const entrada = c => c.ref || c.sim ? `<select name="${c.n}" required>${(c.sim ? [{ id: 'Não', nome: 'Não' }, { id: 'Sim', nome: 'Sim' }] : listaDe(c.ref)).map(o => `<option value="${o.id}" ${String(e[c.n]) === String(o.id) ? 'selected' : ''}>${esc(o.nome)}</option>`).join('')}</select>`
    : `<input name="${c.n}" required ${c.num ? `type="number" min="${c.n === 'qtd' ? 1 : 0}" step="${c.n === 'preco' ? 0.01 : 1}"` : ''} value="${esc(e[c.n] ?? '')}">`;
  app.innerHTML = cabecalho('Cadastros', Object.keys(defs).map(t => `<a href="#/cad/${t}">${t}</a>`).join(' ')) +
    painel(tipo, `<form class="form-grid" id="f">${campos.map(c => `<div class="campo"><label>${c.n}</label>${entrada(c)}</div>`).join('')}<div class="acoes-form campo-largo"><button class="botao primario">${editando ? 'Salvar' : 'Adicionar'}</button></div></form>` +
      tabela([...campos.map(c => c.n), 'Ações'], dados.map(x => `<tr>${campos.map(c => `<td>${c.ref ? nomeDe(c.ref, x[c.n]) : esc(x[c.n])}</td>`).join('')}<td><button class="botao secundario" data-ed="${x.id}">Editar</button> <button class="botao secundario" data-ex="${x.id}">Excluir</button></td></tr>`).join(''))) +
    (tipo === 'produtos' || tipo === 'bom' ? painel('Montagem', tabela(['Produto', 'Dá para montar', 'Limitante', ''], D().produtos.map(p => {
      const m = D().bom.filter(b => Number(b.produto) === p.id).map(b => { const i = db.itens.find(x => x.id === Number(b.componente)); return [Math.floor(i.qtd / b.qtd), i.codigo]; }).sort((a, b) => a[0] - b[0])[0];
      return `<tr><td>${esc(p.nome)}</td><td>${m ? m[0] : '-'}</td><td>${m ? esc(m[1]) : 'sem itens na BOM'}</td><td><button class="botao primario" data-montar="${p.id}">Montar</button></td></tr>`;
    }).join(''))) : '');
  $('#f').onsubmit = ev => {
    ev.preventDefault();
    const d = Object.fromEntries(new FormData(ev.target));
    campos.forEach(c => { if (c.num || c.ref) d[c.n] = Number(d[c.n]); });
    const outros = dados.filter(x => x !== editando);
    if (d.nome && outros.some(x => x.nome === d.nome && x[campos[1]?.n] === (campos[1]?.ref ? d[campos[1].n] : x[campos[1]?.n]))) return alert('Nome já cadastrado.');
    if (tipo === 'bom' && outros.some(x => x.produto === d.produto && x.componente === d.componente)) return alert('Componente já está na BOM.');
    if (tipo === 'vinculos') {
      const irmaos = outros.filter(x => x.componente === d.componente);
      if (!irmaos.length) d.preferencial = 'Sim'; else if (d.preferencial === 'Sim') irmaos.forEach(x => x.preferencial = 'Não');
    }
    if (editando && ['categorias', 'gavetas'].includes(tipo)) db.itens.forEach(i => { const k = tipo === 'gavetas' ? 'local' : 'categoria'; if (i[k] === editando.nome) i[k] = d.nome; });
    if (editando) Object.assign(editando, d); else dados.push({ id: novoId(), ...d });
    salvar(); cad(tipo);
  };
  app.querySelectorAll('[data-ed]').forEach(b => b.onclick = () => cad(tipo, dados.find(x => x.id === Number(b.dataset.ed))));
  app.querySelectorAll('[data-ex]').forEach(b => b.onclick = () => {
    const x = dados.find(y => y.id === Number(b.dataset.ex));
    if (usado(tipo, x)) return alert('Não é possível excluir: há itens vinculados.');
    if (confirm('Excluir?')) { dados.splice(dados.indexOf(x), 1); salvar(); cad(tipo); }
  });
  app.querySelectorAll('[data-montar]').forEach(b => b.onclick = () => {
    const n = Number(prompt('Quantas unidades?', 1));
    const itens = D().bom.filter(x => x.produto === Number(b.dataset.montar)).map(x => [db.itens.find(i => i.id === x.componente), x.qtd * n]);
    if (!Number.isInteger(n) || n < 1 || !itens.length) return;
    const falta = itens.filter(([i, q]) => i.qtd < q);
    if (falta.length) return alert('Falta estoque: ' + falta.map(([i, q]) => `${i.codigo} (${q - i.qtd})`).join(', '));
    itens.forEach(([i, q]) => mover(i, 'Saída', q, 'BOM')); salvar(); cad(tipo);
  });
}
function inventarios(id) {
  const inv = D().inventarios.find(x => x.id === Number(id));
  if (!inv) {
    app.innerHTML = cabecalho('Inventários', 'Contagem física às cegas.') + painel('Novo inventário', `<form class="busca" id="f"><input name="nome" required placeholder="Nome"><select name="escopo"><option value="">Todos</option>${D().categorias.map(c => `<option>${esc(c.nome)}</option>`).join('')}</select><select name="meses"><option value="0">Pontual</option><option value="1">Mensal</option><option value="3">Trimestral</option></select><input type="date" name="data" required><button class="botao primario">Criar</button></form>`) +
      painel('Agenda', tabela(['Nome', 'Data', 'Status', ''], D().inventarios.map(x => `<tr><td>${esc(x.nome)}</td><td>${x.data}</td><td>${x.status}</td><td><a href="#/inventarios/${x.id}">Abrir</a></td></tr>`).join('')));
    $('#f').onsubmit = e => { e.preventDefault(); D().inventarios.push({ id: novoId(), ...Object.fromEntries(new FormData(e.target)), status: 'Agendado', cont: {} }); salvar(); inventarios(); };
    return;
  }
  const itens = db.itens.filter(i => !inv.escopo || i.categoria === inv.escopo), aberto = !['Fechado', 'Cancelado'].includes(inv.status);
  app.innerHTML = cabecalho(esc(inv.nome), inv.status) + painel('Contagem', tabela(['Componente', 'Contado'], itens.map(i => `<tr><td>${esc(i.nome)}</td><td><input type="number" min="0" data-c="${i.id}" value="${inv.cont[i.id] ?? ''}" ${aberto ? '' : 'disabled'}></td></tr>`).join('')) +
    (aberto ? '<button class="botao secundario" id="ver">Ver divergências</button> <button class="botao primario" id="fechar">Fechar</button> <button class="botao secundario" id="cancelar">Cancelar</button>' : '') + '<div id="div"></div>');
  app.querySelectorAll('[data-c]').forEach(c => c.onchange = () => { if (c.value === '') delete inv.cont[c.dataset.c]; else inv.cont[c.dataset.c] = Math.max(0, Math.trunc(c.value)); inv.status = 'Em contagem'; salvar(); });
  if (!aberto) return;
  $('#ver').onclick = () => $('#div').innerHTML = tabela(['Código', 'Sistema', 'Contado', 'Diferença'], itens.filter(i => i.id in inv.cont).map(i => `<tr><td>${esc(i.codigo)}</td><td>${i.qtd}</td><td>${inv.cont[i.id]}</td><td>${inv.cont[i.id] - i.qtd}</td></tr>`).join(''));
  $('#fechar').onclick = () => {
    if (!confirm('Fechar e ajustar o estoque?')) return;
    itens.filter(i => i.id in inv.cont).forEach(i => mover(i, 'Ajuste', inv.cont[i.id], 'Inventário'));
    inv.status = 'Fechado';
    if (Number(inv.meses)) { const d = new Date(); d.setMonth(d.getMonth() + Number(inv.meses)); D().inventarios.push({ ...inv, id: novoId(), status: 'Agendado', cont: {}, data: d.toISOString().slice(0, 10) }); }
    salvar(); inventarios();
  };
  $('#cancelar').onclick = () => { inv.status = 'Cancelado'; salvar(); inventarios(); };
}
function barras(texto) {
  if (!/^[ -~]+$/.test(texto)) return '<small>Código com acento: só QR</small>';
  const v = [...texto].map(c => c.charCodeAt(0) - 32);
  const soma = v.reduce((s, x, n) => s + x * (n + 1), 104) % 103;
  let x = 10, r = '';
  [C128[104], ...v.map(n => C128[n]), C128[soma], '2331112'].join('').split('').forEach((l, n) => { if (n % 2 === 0) r += `<rect x="${x}" width="${l}" height="40"/>`; x += Number(l); });
  return `<svg viewBox="0 0 ${x + 10} 40" width="100%" height="40">${r}</svg>`;
}
function qr(texto) {
  const m = new ZXing.QRCodeWriter().encode(texto, ZXing.BarcodeFormat.QR_CODE, 120, 120, null);
  let d = '';
  for (let y = 0; y < 120; y++) for (let x = 0; x < 120; x++) if (m.get(x, y)) d += `M${x} ${y}h1v1h-1z`;
  return `<svg viewBox="0 0 120 120" width="120" height="120"><path d="${d}"/></svg>`;
}
function lote() {
  app.innerHTML = cabecalho('Lote e etiquetas', 'Marque os componentes e escolha a ação.') + `<div class="nao-imprimir">` + painel('Seleção',
    tabela(['', 'Código', 'Componente'], db.itens.map(i => `<tr><td><input type="checkbox" value="${i.id}"></td><td>${esc(i.codigo)}</td><td>${esc(i.nome)}</td></tr>`).join('')) +
    ['local|Mudar local', 'categoria|Mudar categoria', 'excluir|Excluir', 'etiquetas|Gerar etiquetas', 'imprimir|Imprimir'].map(a => `<button class="botao secundario" data-a="${a.split('|')[0]}">${a.split('|')[1]}</button> `).join('')) + '</div><div class="etiquetas-demo" id="et"></div>';
  app.querySelectorAll('[data-a]').forEach(b => b.onclick = () => {
    const a = b.dataset.a;
    if (a === 'imprimir') return window.print();
    const ids = [...app.querySelectorAll('input:checked')].map(c => Number(c.value)), sel = db.itens.filter(i => ids.includes(i.id));
    if (!sel.length) return alert('Selecione ao menos um componente.');
    if (a === 'etiquetas') return $('#et').innerHTML = sel.map(i => `<div class="etiqueta-demo"><strong>${esc(i.nome)}</strong><br>${qr(location.href.split('#')[0] + '#/item/' + i.id)}${barras(i.codigo)}<br>${esc(i.codigo)}</div>`).join('');
    if (a === 'excluir') {
      if (!confirm(`Excluir ${sel.length} componente(s)?`)) return;
      const preso = i => [...D().bom, ...D().vinculos].some(x => x.componente === i.id) || D().inventarios.some(v => v.status === 'Em contagem' && i.id in v.cont);
      const bloq = sel.filter(preso);
      db.itens = db.itens.filter(i => !sel.includes(i) || preso(i));
      alert(`${sel.length - bloq.length} excluído(s). Bloqueados: ${bloq.map(i => i.codigo).join(', ') || 'nenhum'}`);
    } else { const novo = prompt(a === 'local' ? 'Novo local:' : 'Nova categoria:'); if (!novo) return; sel.forEach(i => i[a] = novo); }
    salvar(); lote();
  });
}
function relatorios() {
  const preco = i => i.preco || D().vinculos.find(v => v.componente === i.id && v.preferencial === 'Sim')?.preco;
  const compra = i => D().vinculos.find(v => v.componente === i.id && v.preferencial === 'Sim')?.preco || i.preco;
  const linha = i => [i.codigo, i.nome, i.qtd, i.min, i.max];
  const cab = ['Código', 'Nome', 'Qtd.', 'Mín.', 'Máx.'];
  const noPeriodo = (de, ate) => db.movs.filter(m => iso(m.data) >= de && iso(m.data) <= ate);
  const tipos = {
    'Inventário atual': () => [cab, db.itens.map(linha)],
    'Itens críticos': () => [cab, db.itens.filter(i => i.qtd < i.min).map(linha)],
    'Movimentações': (de, ate) => [['Data', 'Código', 'Tipo', 'Qtd.'], noPeriodo(de, ate).map(m => [m.data, db.itens.find(i => i.id === m.id)?.codigo || '-', m.tipo, m.qtd])],
    'Consumo por componente': (de, ate) => [['Código', 'Consumo', 'Média/mês'], db.itens.map(i => { const q = noPeriodo(de, ate).filter(m => m.id === i.id && m.tipo === 'Saída').reduce((s, m) => s + m.qtd, 0); return [i.codigo, q, (q / Math.max(1, (new Date(ate) - new Date(de)) / 2592e6)).toFixed(1)]; })],
    'Valor em estoque': () => [['Código', 'Qtd.', 'Total'], db.itens.map(i => [i.codigo, i.qtd, preco(i) ? brl(i.qtd * preco(i)) : 'sem preço'])],
    'Lista de compras': () => [['Código', 'Comprar', 'Custo'], db.itens.filter(i => i.qtd < i.min).map(i => [i.codigo, i.max - i.qtd, compra(i) ? brl((i.max - i.qtd) * compra(i)) : 'sem preço'])]
  };
  const d = n => new Date(Date.now() - n * 864e5).toISOString().slice(0, 10);
  app.innerHTML = cabecalho('Relatórios', 'Prévia, Excel (CSV) e PDF pela impressão.') + painel('Relatório', `<div class="busca nao-imprimir"><select id="t">${Object.keys(tipos).map(t => `<option>${t}</option>`).join('')}</select><input type="date" id="de" value="${d(30)}"><input type="date" id="ate" value="${d(0)}"><button class="botao secundario" id="csv">Excel (CSV)</button><button class="botao secundario" id="pdf">PDF</button></div><div id="r"></div>`);
  const dados = () => tipos[$('#t').value]($('#de').value, $('#ate').value);
  const ver = () => { const [c, l] = dados(); $('#r').innerHTML = `<h3>StockNex - ${$('#t').value}</h3>` + tabela(c, l.map(x => `<tr>${x.map(v => `<td>${esc(v)}</td>`).join('')}</tr>`).join('')); };
  ['#t', '#de', '#ate'].forEach(s => $(s).onchange = ver);
  $('#csv').onclick = () => {
    const [c, l] = dados(), a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob(['\ufeff' + [c, ...l].map(x => x.map(v => `"${String(v).replace(/^[=+@]/, "'$&").replace(/"/g, '""')}"`).join(';')).join('\n')], { type: 'text/csv' }));
    a.download = 'relatorio.csv'; a.click();
  };
  $('#pdf').onclick = () => window.print();
  ver();
}
let camera;
function leitor() {
  app.innerHTML = cabecalho('Leitor de código', 'Câmera, leitor USB ou digitação.') + painel('Leitura', `<form class="busca" id="f"><input name="codigo" required placeholder="Código do componente" autofocus><input type="number" name="qtd" min="1" value="1" required><button class="botao primario" value="Entrada">Entrada</button><button class="botao secundario" value="Saída">Saída</button><button type="button" class="botao secundario" id="cam">Abrir câmera</button></form><p id="msg"></p><video id="video" style="max-width:100%"></video>`);
  $('#cam').onclick = () => {
    camera?.reset(); camera = new ZXing.BrowserMultiFormatReader();
    camera.decodeFromVideoDevice(null, 'video', r => {
      if (!r) return;
      const t = r.getText(), item = db.itens.find(i => t.endsWith('#/item/' + i.id));
      $('[name=codigo]').value = item ? item.codigo : t; camera.reset();
    }).catch(() => $('#msg').textContent = 'Não foi possível abrir a câmera.');
  };
  $('#f').onsubmit = e => {
    e.preventDefault();
    const i = db.itens.find(x => x.codigo.toLowerCase() === e.target.codigo.value.trim().toLowerCase()), q = Number(e.target.qtd.value), tipo = e.submitter?.value || 'Entrada';
    if (!i || (tipo === 'Saída' && q > i.qtd)) return $('#msg').textContent = i ? 'Estoque insuficiente.' : 'Código não encontrado.';
    mover(i, tipo, q, 'Leitor de código'); salvar(); $('#msg').textContent = `${i.nome}: saldo ${i.qtd}`;
  };
}
mapa = () => {
  const filhos = (t, k, id) => D()[t].filter(x => Number(x[k]) === id);
  app.innerHTML = cabecalho('Mapa do almoxarifado', '<a href="#/cad/setores">Gerenciar locais</a>') + D().setores.map(s => painel(esc(s.nome), filhos('estantes', 'setor', s.id).map(e => `<h3>${esc(e.nome)}</h3>` + filhos('prateleiras', 'estante', e.id).map(p => `<p>${esc(p.nome)}</p><div class="mapa-gavetas">${filhos('gavetas', 'prateleira', p.id).map(g => `<div class="mapa-gaveta"><strong>${esc(g.nome)}</strong>${db.itens.filter(i => i.local === g.nome).map(i => `<small class="subtexto"><a href="#/item/${i.id}">${esc(i.codigo)}</a> • ${i.qtd} un.</small>`).join('')}</div>`).join('')}</div>`).join('')).join(''))).join('');
};
graficos = () => {
  app.innerHTML = cabecalho('Gráficos', 'Estoque e movimentações.') + `<section class="grade-graficos">${['Estoque por categoria', 'Itens mais movimentados', 'Consumo por mês'].map((t, n) => `<article class="cartao-grafico"><h2>${t}</h2><div class="area-grafico"><canvas id="g${n}"></canvas></div></article>`).join('')}</section>`;
  const desenhar = (n, o) => new Chart($('#g' + n), { type: 'bar', data: { labels: Object.keys(o), datasets: [{ label: 'Total', data: Object.values(o), backgroundColor: '#2563eb' }] }, options: { maintainAspectRatio: false } });
  const soma = (lista, chave, val) => lista.reduce((o, x) => (o[chave(x)] = (o[chave(x)] || 0) + val(x), o), {});
  desenhar(0, soma(db.itens, i => i.categoria, i => i.qtd));
  desenhar(1, soma(db.movs, m => db.itens.find(i => i.id === m.id)?.codigo || '-', () => 1));
  desenhar(2, soma([...db.movs].reverse().filter(m => m.tipo === 'Saída'), m => m.data.slice(3), m => m.qtd));
};
// Validações e sugestões no formulário de componente
const formBase = formulario;
formulario = i => {
  formBase(i);
  const f = $('#form'), gravar = f.onsubmit;
  [['categoria', 'categorias'], ['local', 'gavetas']].forEach(([c, t]) => { f[c].setAttribute('list', t); f.insertAdjacentHTML('beforeend', `<datalist id="${t}">${D()[t].map(x => `<option value="${esc(x.nome)}">`).join('')}</datalist>`); });
  f.onsubmit = e => {
    e.preventDefault();
    if (db.itens.some(x => x !== i && x.codigo.toLowerCase() === f.codigo.value.toLowerCase())) return alert('Código já cadastrado.');
    if (Number(f.min.value) > Number(f.max.value)) return alert('O mínimo não pode ser maior que o máximo.');
    const antes = i?.qtd; gravar(e);
    if (i && antes !== i.qtd) { db.movs.unshift({ id: i.id, tipo: 'Ajuste', qtd: i.qtd - antes, antes, depois: i.qtd, origem: 'Ajuste manual', data: hoje() }); salvar(); }
  };
};
// Aviso de inventários vencidos, filtro por categoria (use a busca) e atalhos
const listaBase = lista;
lista = () => {
  listaBase();
  const v = D().inventarios.filter(x => !['Fechado', 'Cancelado'].includes(x.status) && x.data <= new Date().toISOString().slice(0, 10));
  if (v.length) app.insertAdjacentHTML('afterbegin', `<div class="alerta aviso"><a href="#/inventarios">${v.length} inventário(s) vencido(s)</a></div>`);
  $('#busca').insertAdjacentHTML('afterend', `<select id="cat"><option value="">Todas as categorias</option>${D().categorias.map(c => `<option>${esc(c.nome)}</option>`).join('')}</select><label><input type="checkbox" id="agr"> Agrupar</label>`);
  $('#cat').onchange = e => { $('#busca').value = e.target.value; $('#busca').oninput(); };
  $('#agr').onchange = e => {
    if (!e.target.checked) return $('#busca').oninput();
    const corpo = $('#resultado tbody'), cat = r => r.querySelector('small')?.textContent || '';
    [...corpo.rows].sort((a, b) => cat(a).localeCompare(cat(b))).forEach((r, n, t) => { if (!n || cat(r) !== cat(t[n - 1])) corpo.insertAdjacentHTML('beforeend', `<tr class="linha-grupo"><td colspan="6">${esc(cat(r))}</td></tr>`); corpo.appendChild(r); });
  };
};
document.addEventListener('keydown', e => {
  if (/INPUT|SELECT|TEXTAREA/.test(e.target.tagName) || e.ctrlKey || e.metaKey) return;
  if (e.key === '/' && $('#busca')) { e.preventDefault(); $('#busca').focus(); }
  if (e.key.toLowerCase() === 'n') { e.preventDefault(); location.hash = '#/novo'; }
  if (e.key === '?') alert('/ buscar\nN novo componente\n? ajuda');
});
window.addEventListener('hashchange', () => camera?.reset());
window.extras = { cad, inventarios, lote, relatorios, leitor };
rota();
// Nomeia cada célula para as tabelas virarem cartões no celular
const rotular = () => app.querySelectorAll('.tabela-wrap table').forEach(t => {
  const nomes = [...t.querySelectorAll('thead th')].map(th => th.textContent.trim());
  t.querySelectorAll('tbody tr').forEach(tr => [...tr.cells].forEach((td, n) => { if (td.colSpan === 1 && nomes[n]) td.dataset.rotulo = nomes[n]; }));
});
new MutationObserver(rotular).observe(app, { childList: true, subtree: true });
rotular();
