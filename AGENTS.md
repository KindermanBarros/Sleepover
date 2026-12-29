# Sleepover

## Where to look

| Task | Start here |
| --- | --- |
| App startup or Koin initialization | `app/src/main/AndroidManifest.xml`, `MainActivity.kt`, `SleepoverApplication.kt` |
| Start destination, back stack, or app-wide navigation | `app/src/main/java/com/kinderman/sleepover/navigation/SleepoverApp.kt` |
| Home screen or preview | `feature/home/src/main/java/com/kinderman/sleepover/feature/home/ui/HomeScreen.kt` |
| Home route or Koin bindings | `feature/home` packages `navigation` and `di` |
| Telas do diário e estado | `feature/home/src/main/java/com/kinderman/sleepover/feature/home/ui` |
| Repositórios e progresso | `feature/home/src/main/java/com/kinderman/sleepover/feature/home/data` |
| Shared colors, type, or window theme | `core/designsystem`, especially `SleepoverTheme.kt` and `res/values/themes.xml` |
| Module list, SDK levels, or dependency versions | `settings.gradle.kts`, `gradle/libs.versions.toml` |
| Launch and navigation smoke test | `app/src/androidTest/java/com/kinderman/sleepover/HomeLaunchTest.kt` |

## Module boundaries

- `:app` owns the Android entry points, the Koin composition root, and the Navigation 3 back stack.
- `:feature:home` owns Home UI, strings, the serializable `HomeRoute`, and its Koin destination registration.
- `:core:designsystem` owns the Compose Material 3 theme and the Android window theme. Both the app and Home depend on it.

Keep feature UI and its resources together. For a new destination, define a serializable `NavKey` with its feature, register the destination in that feature's Koin module, and load the module in `SleepoverApplication`. Keep navigation callbacks at the screen boundary and back-stack ownership in the app shell. Use Material theme tokens inside screens and apply `SleepoverTheme` to previews.

The Koin Navigation 3 adapter is experimental. Its opt-in is local to the destination registration and the app's entry provider. See [Koin's Navigation 3 integration](https://insert-koin.io/docs/reference/koin-compose/navigation3/).

When a screen needs state, keep the state holder in the feature, expose immutable UI state, and collect flows with lifecycle awareness. Introduce a repository when there is app data to manage. See [Google's app architecture guide](https://developer.android.com/topic/architecture) and [Android modularization patterns](https://developer.android.com/topic/modularization/patterns).

## MVP do Sleepover 🍿

Leia o [plano de produto e implementação](docs/MVP.md) antes de alterar uma tela ou integrar dados. Ele detalha os fluxos, o desenho das telas, os limites do Spark e os critérios de aceite. As decisões abaixo descrevem a implementação planejada.

Diário privado de sessões para acompanhar filmes e séries, retomar de onde pararam e escolher o que ver a seguir. Use o tema escuro com roxo ameixa, luz âmbar, pôsteres grandes e avatares pequenos.

### Contas e dados

Consulte a [tabela de relações](docs/RELACOES.md) ao definir IDs, consultas, permissões e transações do diário.

- Autorize apenas `member-a@example.invalid` e `member-b@example.invalid` (Member). Aplique as permissões no banco com base na identidade autenticada. A interface reflete essas permissões.
- Só `member-a@example.invalid` gerencia personas. Cada persona tem ID fixo, nome e foto. Redimensione e comprima a foto antes de codificá-la em Base64. Nome e foto podem mudar sem alterar os vínculos existentes. Carregue as fotos apenas onde forem exibidas.
- Member pode adicionar títulos às duplas existentes, ler as entradas de Juntas e marcar ou desmarcar o que foi visto. Dê a ela acesso somente aos dados públicos das personas necessários para exibir essas entradas. Cada conta tem seu próprio Meu canto privado, isolado por UID.
- Separe catálogo, personas, entradas de lista e progresso. Uma obra tem um ID canônico. Cada entrada em Juntas vincula a obra a uma persona e à Member. A persona é escolhida ao adicionar o título. Cada entrada em Meu canto tem seu próprio vínculo privado.
- Salve apenas o progresso atual por entrada. Derive o status das marcações e dos lançamentos. Desfazer exige a mesma revisão da entrada. Dispense o histórico de ações e a identificação de quem marcou ou desmarcou.
- Planeje Firebase Auth com Google e um Cloud Firestore no Spark, sem vincular faturamento. Use o Emulator Suite para permissões. Mantenha capas e cache de catálogo no dispositivo.

### Telas

- Abra em Juntas. Preserve a posição de cada aba, o filtro e a busca ao voltar da ficha. Mostre a dupla ou “Meu canto” ao lado de cada ação de progresso. Ofereça Desfazer e sinalize falhas de sincronização.
- Use Material 3 com navegação adaptativa, pôsteres 2:3, áreas de toque de pelo menos 48 dp e rótulos acessíveis. Preserve o edge-to-edge de MainActivity. Na troca de conta, descarte as pilhas de navegação e o estado da sessão anterior.
- **Juntas** reúne as listas compartilhadas, com filtro por persona, “Continuar assistindo”, próximo episódio lançado, ação de marcar ou desmarcar como visto.
- **Descobrir** tem busca única de filmes e séries com pôster, sinopse (preferência por PT-BR), ano e tags. Na ficha, ambas podem adicionar a Juntas escolhendo uma dupla disponível ou ao próprio Meu canto. “Pra ver juntas” sugere filmes por dupla.
- **Meu canto** mostra a lista privada com progresso próprio. A mesma obra pode existir nesta lista e em Juntas.
- **Configurações** mostra os dados da conta. A seção Personas aparece só para a conta proprietária.

### Progresso e estreias

| Estado | Condição |
| --- | --- |
| Quero ver | Título salvo e ainda sem progresso. |
| Assistindo | Série iniciada com pelo menos um episódio lançado pendente. |
| Aguardando | Todos os episódios lançados foram vistos e a série ainda pode continuar. |
| Visto | Filme concluído ou série encerrada com todos os episódios lançados vistos. |

Confira estreias ao abrir ou atualizar a lista. Quando um novo episódio lançado ficar pendente numa série em Aguardando, passe a entrada para Assistindo e mostre o selo “Tem episódio novo!”. Preserve as marcações. Uma temporada apenas anunciada mantém o estado atual. O MVP usa atualização em primeiro plano e dispensa push.

### Catálogo e orçamento de API

- Compartilhe um ImageLoader do Coil para capas. Limite o cache em disco a 500 MB e dimensione o cache em memória separadamente. Use tamanhos padronizados por contexto e chaves estáveis. Reserve Room para metadados e validade do catálogo. Reabrir uma lista com capas válidas em disco deve gerar zero downloads dessas imagens.
- Use TMDB como fonte principal, TVmaze para complementar séries, episódios e datas, e OMDb para lacunas de filmes e séries. Cruze IDs externos, preferindo IMDb quando disponível, e persista o mapeamento para reutilizá-lo. Exiba um card por obra. Preencha apenas os campos ausentes e use sinopse PT-BR quando disponível.
- Centralize chamadas no repositório de catálogo. Reutilize o cache de consultas normalizadas, fichas, IDs cruzados e episódios entre telas e listas. Os caches de progresso seguem os limites de acesso de cada conta.
- Na busca, aplique debounce, cancele consultas obsoletas e pagine sob demanda. Use o resumo já retornado nos cards e carregue a ficha completa ao abri-la. Consulte fontes complementares apenas quando faltar um campo relevante. Reaproveite resultados e agrupe chamadas simultâneas pela mesma chave de consulta.
- Ao abrir Juntas ou Meu canto, exiba os dados em cache e confira lançamentos das séries acompanhadas com cache vencido. Uma atualização manual pode revalidar a lista ativa. Se uma série estiver nas duas listas ou em mais de uma dupla, reaproveite os mesmos dados de episódios. Use a última resposta válida se a atualização falhar.
- Em “Pra ver juntas”, use os gêneros e tags dos títulos vistos por cada dupla para priorizar filmes. Exclua os filmes já vistos naquela dupla e mostre um motivo curto quando houver. Reaproveite candidatos do catálogo em cache e mantenha Meu canto fora desse cálculo. O MVP usa regras simples, sem IA.
- Os tokens TMDB estão em `app/src/main/res/raw`. Preserve os valores fora de logs, exemplos e commits. Em distribuição, mantenha credenciais privadas no backend, pois recursos Android são incluídos no APK.

### Ordem de implementação

1. Validar os fluxos principais em janelas compactas e largas. Preparar o Spark, login, controle de acesso no banco, personas e separação entre catálogo, entradas e progresso.
2. Fluxo compartilhado completo. Cadastrar Cobi com foto, buscar The Body no TMDB, adicionar a Cobi + Member, marcar como visto e conferir nas duas contas.
3. Meu canto e atualização de estreias. Confirmar que um mesmo título tem progresso privado e compartilhado independentes.
4. Complementar metadados com TVmaze e OMDb, preservar um card por obra e adicionar sugestões por dupla. Usar Eris + Member com Cyberpunk: Edgerunners e Pallas + Member com Enrolados: A Série para conferir o isolamento entre personas.

### Validação enxuta

Automatize apenas estes cenários funcionais do MVP:

- **Permissões no banco.** Uma terceira conta é bloqueada. Member pode salvar títulos no próprio Meu canto e em duplas existentes. Bloqueie a gestão de personas para Member e o acesso de cada conta à lista privada da outra. Verifique com as identidades de cada conta na camada de dados.
- **Retorno de temporada.** Uma temporada anunciada mantém a série em Aguardando. Quando o episódio é lançado, a série passa a Assistindo e exibe “Tem episódio novo!”, preservando as marcações. Use dados controlados para evitar depender de estreias e chamadas reais nos testes.

Valide manualmente nas duas contas: conclua o fluxo Cobi + Member com The Body, confira o progresso nas duas contas, renomeie Cobi e confira o vínculo, e marque e desmarque um episódio de uma série presente em Juntas e Meu canto para confirmar que o progresso permanece independente. Valide na conta proprietária que a busca exibe um card por obra e que cada dupla recebe sugestões baseadas nos títulos que viu.

Mantenha a suíte pequena, sem meta de cobertura e sem novos testes unitários para telas ou código simples. Execute os checks existentes quando a implementação os afetar.

## Quick searches

```powershell
rg --files app core feature -g '*.kt' -g '*.xml' -g '!**/build/**'
rg -n -g '*.kt' 'NavKey|rememberNavBackStack|NavDisplay|navigation<' app feature
rg -n -g '*.kt' 'startKoin|koinEntryProvider|module \{' app feature
rg -n -g '*.kt' -g 'themes.xml' 'SleepoverTheme|Theme\.Sleepover' app core feature
rg -n 'DiaryModel|WorkDetails|CatalogDatabase|fun Entry.progress' feature/home/src
```

## Build and check

Use the Gradle wrapper with the configured JDK 25 daemon and Android SDK Platform 37.1. Device tests require an API 36 or newer device or emulator.

Firebase usa o projeto `sleepover-kinderman`. Para restaurar a configuração local, use `firebase apps:sdkconfig android 1:906326760574:android:5cc8c95ca846ee8b70cc2f --out app/google-services.json`. O token de leitura está em `app/src/main/res/raw/tmdb_api_read_token.txt`. Para habilitar o complemento OMDb, defina `OMDB_API_KEY` nas propriedades locais do usuário Gradle.

```powershell
.\gradlew.bat projects
.\gradlew.bat :app:assembleDebug :feature:home:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug
npm ci --prefix rules-tests
firebase emulators:exec --only firestore --project demo-sleepover "node rules-tests/permissions.mjs"
.\gradlew.bat :app:connectedDebugAndroidTest
```

On macOS or Linux, use `./gradlew`.

### Gerar APK no GitHub

Em **Actions → Gerar APK → Run workflow**, selecione `main`. Alterações no código Android, no Gradle e no próprio workflow em `main` também disparam a compilação. Baixe o APK de debug em **Releases**, no rascunho da compilação. Mantenha o rascunho sem publicar. Compartilhe somente com as duas contas do projeto, pois o APK contém recursos de configuração e o token de leitura do catálogo.

O ambiente `private-apk` da branch `main` guarda `PRIVATE_BUILD_INPUT`. O CI usa esse segredo para abrir o pacote do rascunho “CI · Dados privados criptografados”. Não publique nem exclua esse rascunho. Se a restauração falhar, a compilação pessoal é interrompida. As regras do Firestore no Git são de demonstração e não devem ser implantadas no projeto pessoal.

O workflow usa os Secrets `GOOGLE_SERVICES_JSON_B64`, `TMDB_READ_TOKEN_B64` e `SLEEPOVER_KEYSTORE_B64`, cada um com o conteúdo do arquivo correspondente codificado em Base64. O Secret opcional `OMDB_API_KEY` recebe o valor original. Mantenha a chave de assinatura da CI fora do Git, com cópia segura e certificado cadastrado no Firebase. Preserve essa chave entre builds para permitir atualizações. A troca da assinatura local para a da CI exige desinstalar o APK local uma vez. Confira a sincronização das listas antes de desinstalar.

### Verificar as permissões pelo SDK Android

Use um emulador Android API 36 ou superior. Inicie `firebase emulators:start --only auth,firestore --project demo-sleepover` em outro terminal. O teste usa uma instância Firebase separada e exige o argumento `firebaseEmulators`. As portas abaixo encaminham o tráfego para os serviços locais.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb -e reverse tcp:9099 tcp:9099
adb -e reverse tcp:8184 tcp:8184
adb -e install -r app/build/outputs/apk/debug/app-debug.apk
adb -e install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -e shell am instrument -w -e firebaseEmulators true -e class com.kinderman.sleepover.MemberPermissionsTest com.kinderman.sleepover.test/androidx.test.runner.AndroidJUnitRunner
```

Confira se a Member consegue salvar uma obra em uma dupla existente e no próprio Meu canto. Marcar em Juntas deve aparecer para a proprietária e preservar o progresso privado da Member.
