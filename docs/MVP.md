# Sleepover 🍿 · Plano do MVP

O Sleepover é um diário privado de filmes e séries. Ao abrir o app, cada uma deve reconhecer com quem está assistindo, saber onde parou e registrar o próximo episódio com um toque. Ao procurar algo novo, deve conseguir salvar a escolha sem perder a busca.

Este documento descreve a experiência pretendida. A implementação usa Compose, Koin, Navigation 3 e Material 3. Consulte a tabela de relações para os campos persistidos.

## A experiência de uma noite

### Entrar e criar a primeira persona

1. Restaurar a sessão antes de mostrar conteúdo. Na primeira visita, exibir a marca sobre fundo ameixa, a frase “Onde a gente parou?” e **Entrar com Google**. Se a conta não tiver acesso, oferecer **Trocar conta** sem revelar os e-mails autorizados.
2. Abrir **Juntas**. Para a proprietária sem personas, oferecer **Criar minha primeira persona** e **Explorar títulos**. Para Member sem títulos, mostrar “Quando vocês salvarem um título juntas, ele aparece aqui” e **Descobrir**.
3. Em **Configurações → Personas**, abrir o editor com nome, foto pelo seletor do Android, prévia circular e **Salvar**. Usar iniciais enquanto não houver foto. Se a imagem falhar, manter o nome digitado e permitir escolher outra.
4. Quando a criação vier de uma ficha, voltar ao seletor com a nova persona destacada. Confirmar a dupla antes de gravar. Ao editar nome ou foto, manter o ID e refletir a mudança nas listas.

### Encontrar e salvar The Body

Na aba **Descobrir**, deixar a busca no topo e “Pra ver juntas” logo abaixo. Ao digitar, dar prioridade aos resultados. Cada card mostra capa, título, tipo e ano para distinguir homônimos. Exibir a sinopse curta e as tags quando houver espaço. Na ficha, reunir esses dados, a sinopse completa e os destinos disponíveis.

| Ação na ficha | Resposta da interface |
| --- | --- |
| Adicionar a Juntas | Abrir painel com avatares e nomes. Ao selecionar Cobi, mostrar **Adicionar a Cobi + Member**. Cancelar volta à ficha sem gravar. |
| Adicionar ao Meu canto | Salvar diretamente na lista privada e oferecer **Ver em Meu canto**. |
| Obra já salva | Mostrar **Ver em Cobi + Member** para o vínculo existente. Manter outras duplas e a lista privada disponíveis para cada conta. |
| Member abre a ficha | Permitir salvar no Meu canto da Member e em duplas já compartilhadas. Ocultar a gestão de personas. |

Depois de salvar, confirmar “The Body entrou em Cobi + Member” com **Ver lista**. Manter a ficha aberta até a pessoa decidir sair. Voltar restaura a consulta e a posição exata do resultado. Um toque repetido durante o envio deve reutilizar a mesma operação.

### Retomar e registrar

Em **Juntas**, usar filtros horizontais com “Todas” e avatares das personas. Em “Todas”, cada entrada identifica sua dupla. A mesma obra pode ter duas entradas com progressos distintos. Na busca, aparece uma vez.

- **Continuar assistindo** destaca a série com atividade mais recente e episódio disponível. Mostrar a capa, “Eris + Member”, título, “Próximo · T1 E4” e **Marcar T1 E4 como visto**. Se não houver nada a retomar, trazer “Quero ver” para o topo.
- **Registro rápido.** Filmes oferecem **Marcar como visto**. Séries oferecem o primeiro episódio regular lançado ainda pendente, em ordem de temporada e episódio. Na ficha, permitir corrigir episódios individualmente, inclusive fora de ordem.
- **Depois do toque**, preservar a posição visual e confirmar “T1 E4 registrado em Eris + Member” com **Desfazer**. Só avançar uma vez. Se o item mudar de seção, manter a confirmação visível. Desfazer restaura o estado anterior se a revisão ainda for a mesma.
- **Meu canto** reutiliza os controles de progresso com o rótulo “Meu canto” e ícone de cadeado no lugar da dupla. Ao abrir a mesma obra por outra lista, carregar a entrada do destino selecionado.

Em **Conta → Configurações → Idioma dos títulos e capas**, cada conta escolhe Português (Brasil) ou Inglês neste aparelho. Português é o padrão. A escolha vale para filmes e séries nas buscas, sugestões, listas e fichas. A sinopse prioriza PT-BR. A ficha armazena os caminhos das capas nos dois idiomas. Se faltar a versão desejada, priorizar arte sem texto e depois a capa disponível.

## Direção visual e interação Android

| Elemento | Decisão inicial |
| --- | --- |
| Paleta | Fundo ameixa `#160F1D`, superfície `#2A1D32`, texto creme `#FFF4E7`, ação âmbar `#FFD08A` com texto escuro e seleção lilás `#D9B8FF`. Centralizar em SleepoverTheme. |
| Composição | Margens de 20 dp em celular, espaçamento de 8 dp, capas 2:3 com cantos de 16 dp e avatares de 32 dp. Usar luz âmbar suave no destaque da sessão. Preservar a arte original e posicionar textos longos sobre superfície sólida. |
| Tipografia | Título da tela em 28 sp, título da obra em 20 sp e corpo em 16 sp. Priorizar nome da obra e próximo episódio. Deixar os botões crescerem com a fonte do sistema. |
| Movimento | Transição curta da capa para a ficha e retorno ao mesmo card. Respeitar animações reduzidas. Evitar rotação automática de destaques. |
| Acessibilidade | Alvos de 48 dp ou mais. Anunciar ação, episódio e dupla no TalkBack. Combinar texto e ícone para seleção, novidades e erros. Conferir contraste, fonte ampliada e ordem de foco. |

Em janelas compactas, usar barra inferior com **Juntas**, **Descobrir**, **Meu canto** e **Configurações**. Mostrar a seção Personas somente para a proprietária. Em janelas médias, usar barra lateral. Em janelas largas, exibir lista e ficha lado a lado quando couberem. Ajustar colunas à largura disponível, inclusive ao redimensionar e dobrar a tela.

O módulo app mantém uma pilha Navigation 3 por aba com rotas serializáveis contendo IDs. Voltar fecha o painel, depois a ficha e retorna à origem. Preservar filtros, busca, seleção e rolagem por sessão durante rotação e restauração. Aplicar os insets uma única vez por borda. Deixar a arte chegar às bordas e manter ações acima do teclado e das barras do sistema.

Usar listas e grades lazy com chave da entrada nas listas e da obra na busca. Reservar a proporção da imagem antes do carregamento. Fazer leitura de disco, compressão, deduplicação e ordenação fora da composição. Observar estado imutável com ciclo de vida e limitar as atualizações ao conteúdo afetado.

### Quando algo falha

| Situação | O que a pessoa vê |
| --- | --- |
| Primeira carga ou capa ausente | Espaço estável para a arte. Se a imagem faltar, mostrar o título sobre fundo ameixa. A ficha continua acessível. |
| Busca vazia ou indisponível | Distinguir “Nenhum título encontrado” de “A busca está indisponível”. Preservar o termo e oferecer **Tentar novamente** em caso de erro. |
| Sem rede | Mostrar o catálogo salvo no aparelho e os dados do diário disponíveis na sessão. Se a lista ainda não carregou, oferecer **Reconectar**. Preservar a seleção e informar que registrar exige conexão. |
| Cota esgotada | Manter os dados disponíveis, suspender tentativas automáticas e avisar que a sincronização está temporariamente indisponível. |
| Conta trocada | Limpar a tela antes de carregar a nova sessão. Voltar e restaurar o app devem respeitar as permissões da conta atual. |

## Dados e custo no Spark

A [tabela de relações](RELACOES.md) define as cardinalidades, as chaves de cada vínculo e a separação entre catálogo e progresso.

O projeto `sleepover-kinderman` usa Spark, login Google, certificados de debug de `com.kinderman.sleepover` e Firestore padrão em São Paulo. Validar permissões no emulador antes de publicar alterações nas regras.

Planejar o MVP com Auth e Firestore. Dispensar Cloud Storage, Functions e tarefas agendadas. Usar como referência 1 GiB armazenado, 50 mil leituras e 20 mil gravações diárias. Conferir o uso no console durante o roteiro manual. [Plano Spark](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans) · [Cotas do Firestore](https://firebase.google.com/docs/firestore/quotas)

| Dados | Onde ficam e quem pode acessar |
| --- | --- |
| Conta | Firebase Auth com provedor Google e e-mail verificado. Aplicar no banco a lista de duas contas definida no [AGENTS.md](../AGENTS.md). Encerrar sessão de terceiros antes de abrir o diário. |
| Personas | Documentos com ID estável. Só a proprietária altera. Expor a Member apenas nome e avatar das personas vinculadas a Juntas. Separar dados privados e imagem do documento lido para montar filtros. |
| Avatar | Redimensionar até 256 × 256, comprimir antes de converter para Base64 e limitar a 64 KiB antes da codificação. Guardar no perfil e na projeção de dupla, sem repetir nas entradas. |
| Juntas | Uma entrada por persona e obra, com resumo para renderizar a lista. A proprietária inicia cada dupla. Ambas podem adicionar títulos e atualizar o progresso nas duplas existentes. |
| Meu canto | Caminho privado por UID com regras explícitas para entradas e subcoleções. Restringir também leituras individuais e consultas. |
| Progresso | Guardar na própria entrada os alvos vistos, a revisão e a data em que a série ficou em dia. |

Negar por padrão. Validar campos, tipos, tamanhos e IDs de vínculo. Validar a identidade da conta e o horário do servidor. Alterar apenas uma marcação por transação. Se o estado desejado já existir, encerrar sem gravar. No MVP, registros exigem conexão. [Transações](https://firebase.google.com/docs/firestore/manage-data/transactions)

Manter a assinatura em tempo real somente na lista ativa e reutilizar os resumos para filtrar localmente. Evitar uma consulta por card. Usar cache em memória do Firestore por sessão, encerrar observadores e descartar dados privados ao sair. Isolar buscas recentes, resultados e recomendações por conta. Uma capa em cache nunca deve indicar participação em uma lista.

## Capas e catálogo no dispositivo

**Coil cuida das imagens.** Compartilhar um ImageLoader no app, com memória para a rolagem e disco no diretório de cache privado para reaberturas. O cache de capas em disco cresce sob demanda até 500 MB. Ao atingir o limite, remover primeiro as imagens acessadas há mais tempo. O Android pode recuperar esse espaço. [Cache do Coil](https://coil-kt.github.io/coil/image_loaders/)

- Escolher o menor tamanho adequado em pixels entre os tamanhos publicados pelo TMDB. Começar com `w342` na grade e `w500` na ficha, quando disponíveis. Exibir a miniatura já carregada até a versão maior chegar. [Imagens do TMDB](https://developer.themoviedb.org/docs/image-basics)
- Usar a URL estável com provedor, caminho e tamanho como chave de disco. Reaproveitar a mesma variante entre telas. Trocar a chave quando mudar o caminho da arte. Respeitar a validade da resposta. Atualizar a lista preserva as capas válidas.
- Carregar as capas visíveis e limitar a antecipação à próxima fileira. Evitar downloads em massa, imagens originais na grade e cópias dos bytes em Room ou Firestore.

**Room cuida do catálogo.** Guardar metadados, IDs cruzados, caminhos de imagem, datas de episódios e validade. O repositório reúne chamadas simultâneas iguais e entrega primeiro a última resposta válida. Os prazos abaixo são parâmetros iniciais ajustáveis conforme o uso e as políticas das fontes.

| Consulta | Política inicial |
| --- | --- |
| Busca TMDB | Aguardar 350 ms após digitação, cancelar buscas superadas, paginar ao rolar e reutilizar por 30 min por termo normalizado, idioma e página. |
| Ficha | Reutilizar por 7 dias. Buscar detalhes ao abrir, aproveitando o resumo da busca. Identificar por tipo e ID TMDB. Cruzar por IMDb e evitar fusões só por nome. |
| Complementos | TVmaze para séries, episódios e datas. OMDb para lacunas. Trocar apenas o campo ausente, priorizar sinopse PT-BR e guardar o resultado da consulta, inclusive ausência confirmada por 24 h. |
| Estreias | Reavaliar datas locais a cada abertura. Para séries em andamento, revalidar após 24 h ou na estreia prevista, o que chegar primeiro. Atualização manual revalida a lista ativa uma vez por série. |

Ao mudar de dia, considerar apenas episódios com lançamento confirmado até a data ou hora conhecida. Uma temporada anunciada mantém **Aguardando**. Ao surgir um episódio lançado pendente, recalcular cada vínculo iniciado, passar para **Assistindo** e mostrar **Tem episódio novo!** até os novos episódios serem vistos. Desmarcar um episódio antigo reabre o progresso sem gerar selo de estreia. Uma falha da fonte preserva o último estado conhecido. As quatro condições de status estão no [AGENTS.md](../AGENTS.md#progresso-e-estreias).

Em **Pra ver juntas**, selecionar a dupla, usar gêneros e tags de títulos vistos e excluir filmes já vistos naquele vínculo. Reaproveitar candidatos em cache e classificar localmente. Exibir motivos verificáveis, como “Porque vocês viram ficção científica”. Com pouco histórico, oferecer **Explorar filmes**. Manter os dados de Meu canto fora da seleção e da justificativa.

## Roteiro curto de aceite

1. **Acesso e personas.** Entrar como proprietária, criar Cobi com foto e conferir a prévia. Trocar para Member no mesmo aparelho e conferir a navegação disponível, inclusive após Voltar.
2. **Primeira sessão.** Como proprietária, buscar The Body, salvar em Cobi + Member e voltar à mesma posição da busca. Member marca como visto. Conferir o progresso nas duas contas. Desfazer e renomear Cobi preservando o vínculo.
3. **Privacidade e retomada.** Salvar a mesma série em Meu canto e Juntas. Registrar episódios diferentes. Conferir o próximo episódio em cada contexto, girar a tela, ampliar a fonte e abrir a ficha em janela larga.
4. **Catálogo e consumo.** Conferir sugestões de Eris e Pallas e um card por obra na busca. Com as capas já carregadas, reiniciar o processo e reabrir a grade. Conferir no inspetor de rede zero downloads das variantes ainda válidas em disco. Repetir sem rede e conferir a leitura do catálogo em cache.

Automatizar apenas permissões e retorno de temporada conforme o [escopo de testes](../AGENTS.md#validação-enxuta). Usar o roteiro acima para os demais fluxos.
