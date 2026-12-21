# Sleepover · Relações do MVP

Uma **obra** identifica o filme ou a série. Uma **entrada** identifica onde aquela obra foi salva. A pergunta “Em que episódio paramos?” começa pela entrada. A pergunta “Quais episódios já saíram?” começa pela obra.

## Tabela de relações

Leia da esquerda para a direita. `0..1` significa opcional e único, `0..N` significa zero ou mais. A última coluna explica o sentido inverso e as restrições.

| Origem | Relação | Destino | Quantidade por origem | Regra |
| --- | --- | --- | --- | --- |
| Conta | gerencia | Persona | 0..N | Cada persona pertence à proprietária. Member tem zero personas. |
| Persona | tem | Avatar | 0..1 | A foto atual pertence a uma persona. Trocar a foto preserva o ID da persona. |
| Persona | forma com Member | Dupla | 0..1 | Cada dupla usa uma persona. O primeiro título compartilhado estabelece a dupla. |
| Conta da Member | participa de | Dupla | 0..N | Member é a parceira fixa de todas as duplas. |
| Dupla | possui | Lista compartilhada | 1 | Juntas reúne essas listas. O filtro “Todas” agrega as entradas de todas as duplas. |
| Conta | possui | Lista privada | 1 | Cada conta tem seu próprio Meu canto. A lista privada independe de persona. |
| Lista | contém | Entrada | 0..N | Cada entrada pertence a exatamente uma lista. |
| Obra | aparece em | Entrada | 0..N | Cada entrada referencia uma obra. O par lista e obra é único. |
| Obra | tem | Identificador externo | 1..N | Uma referência de provedor, tipo e ID aponta para uma única obra. |
| Obra | recebe | Gênero ou tag | 0..N | Relação muitos para muitos. Várias obras podem compartilhar uma tag. |
| Série | contém | Temporada | 0..N | Cada temporada pertence a uma série. Filmes ficam fora dessa relação. |
| Temporada | contém | Episódio | 0..N | Cada episódio pertence a uma temporada. Uma temporada anunciada pode estar vazia. |
| Entrada | mantém | Marcação atual | 0..N | No máximo uma por episódio da série ou uma para o filme inteiro. |
| Dupla | recebe | Sugestão de filme | 0..N | Relação calculada por dupla e obra. Excluir filmes vistos nessa dupla. |

## Como a mesma obra aparece em listas diferentes

Exemplo ilustrativo com uma única ficha de *Cyberpunk: Edgerunners*. Cada linha representa uma entrada independente.

| Lista | Obra | Entrada | Episódios vistos | Próximo |
| --- | --- | --- | --- | --- |
| Eris + Member | Cyberpunk: Edgerunners | A | T1 E1–E3 | T1 E4 |
| Meu canto | Cyberpunk: Edgerunners | B | T1 E1–E7 | T1 E8 |
| Cobi + Member | Cyberpunk: Edgerunners | C | Nenhum | T1 E1 |

Se Member marcar T1 E4 na entrada A, o próximo passa a T1 E5. A entrada B continua em T1 E8 e a C em T1 E1. Desfazer em A volta a indicar T1 E4. Renomear Eris mantém o vínculo.

## Chaves propostas

As relações são lógicas. No MVP, a parceira é fixa, então o ID da persona já identifica a dupla. A lista também pode ser representada pelo caminho dos dados. Isso evita consultar documentos extras de dupla e lista para montar a tela.

| Entidade | Chave ou caminho proposto | Dados e restrições |
| --- | --- | --- |
| Conta | `uid` do Firebase Auth | Autorizar as duas contas verificadas conforme o [plano](MVP.md#dados-e-custo-no-spark). |
| Persona | `personas/{personaId}` | ID gerado uma vez. A regra de acesso restringe a gestão à proprietária. |
| Perfil da dupla | `duplas/{personaId}` | Projeção de nome e foto para ambas. Criar ao compartilhar pela primeira vez e sincronizar ao editar. |
| Avatar | Campo `photo` da persona e da projeção compartilhada | Foto comprimida em Base64 limitada a 64 KiB antes da codificação. Uma alteração atualiza as duas cópias na mesma transação. |
| Obra | `obraId = tipo + ID TMDB` | Usar prefixos distintos para filme e série. Guardar referências externas e metadados no Room. |
| Temporada e episódio | `(obraId, temporada, episódio)` | Unificar os episódios regulares por número dentro da temporada. A chave da marcação concatena `ep_`, a temporada e o episódio com seis dígitos. Revisar vínculos se a fonte renumerar uma temporada. |
| Entrada em Juntas | `juntas/{entradaId}` | Compor o ID com `personaId`, separador `__` e `obraId`. Validar a composição e manter as referências imutáveis. Uma coleção permite consultar todas as duplas ou filtrar por persona. |
| Entrada em Meu canto | `privado/{uid}/entradas/{obraId}` | Acesso exclusivo da conta identificada pelo UID, inclusive nas subcoleções. |
| Marcação | Mapa `seen` da entrada | A chave `film` ou `ep_{id}` indica que o alvo foi visto. Ausência equivale a pendente. O campo `caught` registra a última data em que todos os lançados estavam vistos. |

Use IDs de entrada com o caminho completo ao identificar estado local. Uma referência à obra deve continuar válida quando o Room for limpo ou o app mudar de aparelho. Guardar na entrada um resumo com título, tipo, caminho da capa e progresso para abrir a lista sem baixar cada ficha. O Coil mantém as imagens em cache local de até 500 MB.

## Operações que dependem dessas relações

| Operação | Leitura e escrita |
| --- | --- |
| Salvar uma obra | Resolver a obra canônica e criar a entrada apenas se ausente. Salvar de novo abre a entrada existente e preserva o progresso. |
| Marcar ou desmarcar | Atualizar o mapa de vistos e incrementar a revisão da entrada em uma única transação. Repetir o mesmo estado dispensa gravação. |
| Desfazer | Restaurar o progresso anterior somente se a revisão da entrada ainda for a esperada. |
| Calcular progresso | Cruzar lançamentos da obra com marcações ativas daquela entrada. Contar alvos vistos distintos. |
| Atualizar estreias | Consultar uma vez por série e recalcular cada entrada acessível. Uma estreia pode reativar A e manter C em Quero ver. Preservar as marcações. |
| Sugerir filmes | Considerar somente entradas da dupla selecionada e seus gêneros e tags. Meu canto fica fora da consulta e da exclusão de vistos. |

## Permissões por relação

| Recurso | Proprietária | Member |
| --- | --- | --- |
| Gestão de personas e fotos | Criar, ler e editar | Sem acesso à gestão |
| Nome e avatar de dupla existente | Ler e editar | Ler |
| Entrada em Juntas | Criar e ler | Criar e ler em duplas existentes |
| Progresso de Juntas | Ler e atualizar progresso | Ler e atualizar progresso |
| Meu canto e marcações | Apenas a própria lista | Apenas a própria lista |

Negar acesso ao diário para qualquer outra conta. Validar as permissões no Firestore para cada caminho, inclusive subcoleções. Uma alteração de progresso só pode atualizar os campos de resumo necessários na entrada.
