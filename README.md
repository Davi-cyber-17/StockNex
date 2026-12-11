# StockNex

**Gestão inteligente de estoque e componentes.** Sistema de gerenciamento de estoque, componentes, almoxarifado e inventários, feito com Java 17, Spring Boot, Spring MVC, Thymeleaf, Spring Data JPA e MySQL.

## Funcionalidades
- Cadastrar, listar, pesquisar, editar e excluir componentes.
- Registrar localização física em um único campo (ex.: Setor A / Estante 02 / Gaveta 15).
- Registrar quantidade atual, estoque mínimo e estoque máximo.
- Exibir situação do estoque: abaixo do mínimo, adequado ou acima do máximo.
- Validar campos obrigatórios, código duplicado e mínimo maior que máximo.

## Requisitos
- JDK 17 ou superior
- Maven 3.9+
- MySQL 8+

## Como executar
1. Inicie o MySQL.
2. Execute o arquivo `banco.sql` para criar o banco `stocknex_componentes`.
3. Abra `src/main/resources/application.properties` e configure `spring.datasource.username` e `spring.datasource.password`.
4. Na pasta do projeto, execute `mvn spring-boot:run`.
5. Acesse `http://localhost:8080`.

O Hibernate cria a tabela `componentes` automaticamente na primeira execução (`spring.jpa.hibernate.ddl-auto=update`).

## Identidade visual
- Nome: **StockNex** · Slogan: *Gestão inteligente de estoque e componentes*.
- Paleta: azul profundo `#0F172A`, azul tecnológico `#2563EB`, ciano `#06B6D4` e branco gelo `#F8FAFC`. As cores de situação (verde, vermelho e âmbar do estoque) foram mantidas.
- Logo em `src/main/resources/static/img/`: `stocknex-logo.png` (letras escuras, tema claro) e `stocknex-logo-escura.png` (letras claras, tema escuro). O `estilo.css` alterna a versão conforme o tema. Favicons: `favicon.ico`, `favicon-16/32/192/512.png` e `apple-touch-icon.png`, feitos com o símbolo da caixa.
- Os relatórios em PDF trazem a marca StockNex no topo e no rodapé.

## Migração de um banco existente
O banco agora se chama `stocknex_componentes`. Quem já tem dados no banco com o nome anterior deve migrar assim (o banco antigo **não** é apagado):
1. Rode `./scripts/migrar-banco.sh NOME_DO_BANCO_ANTIGO [usuario] [host]`. O script faz o backup completo em um arquivo `.sql`, cria o `stocknex_componentes`, copia os dados e mostra a contagem de linhas de cada tabela nos dois bancos para conferência.
2. Sem o script, os mesmos passos manualmente: `mysqldump -u root -p --single-transaction NOME_DO_BANCO_ANTIGO --result-file=backup.sql`, depois `mysql -u root -p -e "CREATE DATABASE stocknex_componentes CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"` e `mysql -u root -p stocknex_componentes < backup.sql`.
3. Inicie o StockNex e confira as telas. Só depois de validar, apague o banco antigo, se quiser.
4. Banco novo e vazio: basta executar o `banco.sql`; o Hibernate cria as tabelas.
5. Preferências guardadas no navegador (tema claro/escuro e endereço do sistema nas etiquetas) usam chaves novas; é preciso escolher o tema e informar o endereço de novo uma vez.

## Estrutura para explicar aos alunos
- `model/Componente.java`: representa a entidade/tabela e seus atributos.
- `repository/ComponenteRepository.java`: acesso ao banco usando Spring Data JPA.
- `controller/ComponenteController.java`: recebe as requisições e escolhe as páginas.
- `templates/componentes`: páginas HTML com Thymeleaf.
- `static/css/estilo.css`: aparência das páginas.

## Limites da primeira versão
A localização foi modelada como texto único para simplificar a primeira entrega. Em uma próxima versão, pode ser dividida em setor, estante, prateleira e gaveta, com tabelas próprias. Também podem ser adicionados leitura de etiquetas/código de barras, histórico de movimentações, usuários e permissões, importação em lote e alertas automáticos.

## Evolução do sistema (Fase 0 e Fase 1)
As novidades abaixo foram adicionadas sem alterar o que já existia: os campos novos de `Componente` são opcionais (aceitam nulo), então o `ddl-auto=update` roda sobre a tabela já populada. O texto de `localizacao` continua obrigatório e funcionando.

### Fase 0 - Histórico de movimentações
- `Movimentacao` (tabela `movimentacoes`) guarda cada mudança de estoque: tipo, origem, quantidade, saldo anterior, saldo após, data/hora e observação. Ao excluir um componente, o histórico dele é apagado junto.
- `MovimentacaoService` é o único ponto de entrada para alterar estoque (entrada, saída, baixa de BOM, ajustes), sempre em `@Transactional`.
- Ao salvar um componente, a mudança de quantidade é registrada automaticamente (saldo inicial ou ajuste manual).

### 1.1 Categorias e tipos
- CRUD em `/categorias` (ex.: resistor, capacitor, CI). O campo "Categoria" no formulário do componente é opcional.
- Em `/componentes` há filtro por categoria (`?categoriaId=`) e agrupamento (`?agrupar=true`), junto com a busca de sempre.
- Uma categoria que tem componentes não pode ser excluída.

### 1.2 Localização estruturada
- Hierarquia `Setor` > `Estante` > `Prateleira` > `Gaveta`, com CRUD em `/setores`, `/estantes`, `/prateleiras` e `/gavetas`. O nome só precisa ser único dentro do mesmo pai.
- O componente pode ser ligado a uma gaveta (opcional). Ao escolher a gaveta, o campo de texto de localização é preenchido automaticamente, sem sobrescrever o que você digitou.
- `/almoxarifado` mostra o mapa visual: setores, estantes, prateleiras e gavetas com os componentes de cada uma.
- Um nível que tem itens abaixo dele não pode ser excluído.

### 1.3 Fornecedores
- CRUD em `/fornecedores`. Os vínculos com componentes (`ComponenteFornecedor`) guardam preço, prazo de entrega em dias e link de compra, e são gerenciados na tela de edição do componente.
- Cada componente pode ter vários fornecedores, mas só um é o preferencial: o primeiro vínculo já nasce preferencial, e marcar outro desmarca o anterior. Quem garante isso é o `ComponenteFornecedorService`.
- Fornecedor com vínculos e componente com fornecedores vinculados não podem ser excluídos: remova os vínculos antes.

### 1.4 Custo e valor em estoque
- O componente tem um campo opcional de preço unitário. Se estiver vazio, vale o preço do fornecedor preferencial.
- `/valor-estoque` mostra o valor de cada item (quantidade x preço) e o total. Itens sem nenhum preço aparecem como "sem preço", nunca como zero, e não entram no total; a tela informa quantos ficaram de fora.
- O cálculo está em `ValorEstoqueService`.

### Fase 2 - Operações de estoque

#### 2.1 BOM (lista de materiais)
- `Produto` e `ItemBom` (componente + quantidade por unidade). CRUD em `/produtos`; a tela da BOM fica em `/produtos/{id}`. O mesmo componente não se repete no mesmo produto.
- A tela mostra quantas unidades dá para montar com o estoque atual (estoque ÷ quantidade por unidade, divisão inteira) e aponta o componente limitante.
- "Montar N unidades" (`MontagemService`) confere todos os itens antes de baixar qualquer coisa. Se faltar estoque, bloqueia tudo e informa o que falta; se houver, baixa tudo na mesma transação com `MovimentacaoService.baixaBom` (origem `BOM`).
- Componente que está em alguma BOM e produto que ainda tem itens não podem ser excluídos.

#### 2.2 Inventário (contagem física)
- Pontual e periódico usam a mesma estrutura: `Inventario` (status `AGENDADO`, `EM_CONTAGEM`, `FECHADO` ou `CANCELADO`) e `ItemInventario`. Escopos: todos os componentes, por setor (componentes com gaveta no setor) ou por categoria. Telas em `/inventarios`.
- A contagem é às cegas (o estoque do sistema não aparece). A tela de divergências compara a contagem com o estoque atual e avisa se ele mudou durante a contagem.
- Ao fechar, cada item contado vira um ajuste `AJUSTE_INVENTARIO` via `MovimentacaoService.ajustarPara`. Itens não contados não são ajustados. Só é possível fechar uma vez (a linha do inventário é travada na transação).
- Ao fechar um inventário periódico (mensal ou trimestral), a próxima ocorrência é agendada a partir da data do fechamento. Cancelar uma ocorrência periódica encerra a série.
- Inventários vencidos (não encerrados, com data prevista de hoje ou anterior) aparecem como lembrete no topo da lista de componentes, a tela inicial.
- Componente que está em um inventário em contagem não pode ser excluído. Os itens de inventários fechados ou cancelados são apagados junto com o componente, como o histórico de movimentações.

#### 2.3 Ações em lote e atalhos
- Na lista de componentes há uma coluna de seleção e uma barra com três ações: mudar local, mudar categoria e excluir. Cada ação passa por uma tela de confirmação e termina com um resumo do que foi alterado e do que foi bloqueado (com o motivo). Limite de 500 itens por vez.
- Mudar local com gaveta grava a gaveta e preenche a localização com o caminho dela; só com texto, grava o texto e remove a gaveta. Excluir segue as mesmas regras da exclusão individual: fornecedores vinculados, BOM e inventário em contagem bloqueiam; os demais são excluídos.
- Atalhos de teclado na lista de componentes: `/` foca a busca, `N` abre um novo componente e `?` mostra a ajuda. Ficam desativados enquanto o foco estiver em um campo de texto. O código está em `static/js/lista-componentes.js`.

### Fase 3 - Visualização e relatórios

#### Gráficos (`/graficos`)
- Três gráficos com Chart.js: estoque por categoria, itens mais movimentados (top 10, em 30, 90 ou 365 dias) e consumo por mês (6, 12 ou 24 meses, com os meses sem consumo em zero). Os dados vêm de consultas agrupadas no banco, por endpoints JSON em `/graficos/dados/...`.
- **Consumo** = saídas + baixas de BOM (entradas e ajustes não contam). **Mais movimentados** = quantidade de movimentações.
- **O Chart.js é servido localmente (sem CDN).** Coloque o arquivo `chart.umd.min.js` (versão 4.6.2) em `src/main/resources/static/js/`. Para obtê-lo: execute `npm pack chart.js@4.6.2`, abra o `.tgz` gerado e copie `package/dist/chart.umd.min.js`; ou baixe `https://registry.npmjs.org/chart.js/-/chart.js-4.6.2.tgz`. Sem esse arquivo, a tela de gráficos mostra um aviso dizendo onde colocá-lo.

#### Relatórios (`/relatorios`)
- Um único módulo atende a todos os relatórios: inventário atual, itens críticos (abaixo do mínimo), movimentações por período (filtro de datas e tipo), consumo por componente (com média por mês), valor em estoque e lista de compras.
- Cada relatório tem prévia na tela (até 200 linhas) e exportação em **PDF** (OpenPDF) e **Excel** (Apache POI) em `/relatorios/{tipo}/pdf` e `/relatorios/{tipo}/excel`. Sem datas, vale "os últimos 30 dias".
- Lista de compras: sugestão = estoque máximo - quantidade atual; usa o preço do fornecedor preferencial e, se ele não tiver preço, o preço unitário do componente. Itens sem nenhum preço aparecem como "sem preço" e não entram no custo total.
- Inventário e movimentações são lidos do banco em páginas de 1.000 linhas; o Excel usa escrita em fluxo (`SXSSFWorkbook`) e o PDF envia a tabela por blocos, então relatórios grandes não carregam tudo na memória.
- Dependências novas no `pom.xml`: `org.apache.poi:poi-ooxml:5.4.1` e `com.github.librepdf:openpdf:2.0.3`.

### Fase 4 - Código de barras, etiquetas e celular

#### Detalhe do item (`/componentes/{id}`)
- Tela só de consulta com dados, categoria, localização (texto e gaveta), preço, fornecedores e as últimas 10 movimentações. É a tela que o QR code das etiquetas abre. Na lista de componentes há o link "Detalhes" na coluna de ações.

#### Etiquetas (`/etiquetas`)
- Na lista de componentes, marque os itens e clique em "Imprimir etiquetas" (ou use o link "Etiqueta" na tela de detalhe). Escolha o formato, o conteúdo (QR code, código de barras ou os dois) e as cópias de cada item.
- **A4:** 24 etiquetas por folha (3 colunas x 8 linhas, 63 x 34 mm). As medidas ficam no `estilo.css` (seção 25), caso a sua folha seja diferente.
- **Impressora térmica:** uma etiqueta por página, em 40x25, 50x30 ou 60x40 mm. Na janela de impressão do navegador, escolha a impressora térmica, margens "nenhuma" e escala 100%.
- O QR code abre `ENDEREÇO/componentes/{id}`. O campo "Endereço do sistema" vem com o endereço atual; para ler no celular, troque `localhost` pelo IP do computador na rede (ex.: `http://192.168.0.10:8080`). O valor fica salvo no navegador.
- O código de barras é Code 128 com o código do componente. Códigos com acento não são aceitos nesse formato: a etiqueta sai só com o QR e um aviso. Limite de 500 etiquetas por impressão. QR e barras são gerados no servidor, em SVG (biblioteca ZXing core).

#### Leitor pela câmera (`/leitor`)
- Lê QR code e Code 128, identifica o componente e registra **entrada** ou **saída** pelo `MovimentacaoService` (origem "Leitor de código"). Saída acima do estoque é recusada. Também aceita o código digitado ou de um leitor USB.
- **ZXing para JavaScript (servido localmente, sem CDN):** coloque o arquivo `zxing.min.js` em `src/main/resources/static/js/`. Para obtê-lo: `npm pack @zxing/library@0.23.0`, abra o `.tgz` e copie `package/umd/index.min.js` com o nome `zxing.min.js`; ou baixe `https://registry.npmjs.org/@zxing/library/-/library-0.23.0.tgz`. Sem esse arquivo, a tela mostra um aviso dizendo onde colocá-lo.
- **A câmera só funciona em HTTPS ou em `localhost`.** Como testar no celular, na rede local:
  1. Descubra o IP do computador (ex.: `192.168.0.10`) e deixe o celular na mesma rede Wi-Fi.
  2. Crie o certificado (ele fica na pasta onde você roda o sistema):
     `keytool -genkeypair -alias stocknex -keyalg RSA -keysize 2048 -storetype PKCS12 -keystore stocknex-keystore.p12 -validity 365 -storepass stocknex123 -dname "CN=stocknex" -ext "SAN=ip:192.168.0.10,dns:localhost"`
  3. Inicie com o perfil `https`: `mvn spring-boot:run -Dspring-boot.run.profiles=https` (ou `java -jar target/<arquivo>.jar --spring.profiles.active=https`). A senha do certificado pode ser trocada pela variável de ambiente `STOCKNEX_KEYSTORE_SENHA`.
  4. No celular, abra `https://192.168.0.10:8443/leitor`, aceite o aviso de certificado não confiável e permita o uso da câmera.
  - Sem o perfil `https`, o sistema continua em `http://localhost:8080`, como antes (o arquivo `application-https.properties` só é lido com esse perfil).
  - Alternativa só para desenvolvimento, no Chrome do Android: abra `chrome://flags/#unsafely-treat-insecure-origin-as-secure`, ative a opção, informe `http://192.168.0.10:8080` e reinicie o navegador.
  - O QR code abre a tela de detalhe em qualquer câmera de celular, sem precisar do leitor do sistema.

#### Modo escuro e celular
- O botão "Escuro/Claro" fica no topo de todas as páginas. A escolha é salva no navegador; sem escolha, vale o tema do sistema. O arquivo `static/js/tema.js` é carregado no `<head>` de cada página para aplicar o tema antes de a página aparecer.
- O tema escuro redefine as variáveis de cor e ajusta as regras com cor fixa (`estilo.css`, seção 23). A seção 24 acrescenta ajustes para telas de celular (botões em grade, alvos de toque maiores e barra de lote fixa na parte de baixo).
- As etiquetas são sempre brancas com letras pretas, em qualquer tema.
- Dependência nova no `pom.xml`: `com.google.zxing:core:3.5.3`.

### Testes
Os testes estão em `src/test` (JUnit + Mockito) e rodam com `mvn test`. Cobrem o histórico de movimentações, as regras de exclusão bloqueada, o mapa do almoxarifado, o fornecedor preferencial único, o cálculo do valor em estoque, a BOM e a montagem, o inventário, as ações em lote, a consolidação do consumo por mês, a lista de compras, a leitura em páginas, os arquivos PDF e Excel gerados, a geração de QR code e código de barras, as etiquetas e o leitor de código.
