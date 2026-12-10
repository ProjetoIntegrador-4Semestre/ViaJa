# Viajá — estado da implementação

Revisão: 25/11/2026. Requisito: [produto](product-baseline.md). Planejamento: [plano de execução](recovery-plan.md). **Implementado** descreve código; **verificado** exige indicar o ambiente e o comportamento executado. A API hospedada não recebeu as alterações locais desta rodada.

## Matriz atual

| Área | Código Android e API preparada | Validação ainda necessária |
| --- | --- | --- |
| Acesso e sessão | Login/cadastro existentes; JWT protegido pelo Keystore; sessão por conta; servidor exige segredo configurado e revoga sessões após reset | Instalação, reinício do Android, expiração e troca de conta em dispositivo |
| Google | Navegador do sistema, PKCE/nonce/state, assinatura RSA e claims verificados no servidor; resultado de uso único por segredo separado | Credenciais/redirect HTTPS, consentimento real e retorno ao app |
| Recuperação | Serviço Resend, token temporário com hash, resposta genérica e reset de uso único; telas enviam dados reais | Remetente verificado, entrega real e fluxo Android completo |
| Home/cidades | Consultas existentes, navegação para viagens/Vi e paleta compartilhada | Revisão visual, erros e retorno entre telas no APK |
| Descoberta | Filtros por cidade/tipo/preço/nota, acentos, ordenação e paginação; fallback textual para API antiga | Catálogo suficiente e revisado, desempenho em volume |
| Lugar e avaliações | Fotos HTTPS quando disponíveis, fonte visível, dados desconhecidos sem amenidades fictícias; lugares Google são importados sem duplicação antes de salvar ou adicionar ao roteiro; avaliação 1–5 por conta/lugar | Credenciais Google reais, imagens e avaliações no dispositivo |
| Salvos | Fluxo já existente, separado da inclusão no roteiro | Regressão de paginação, falhas, retentativa e visitantes |
| Viagens e painel | Pacote 1: criar/editar/excluir, status, datas/orçamento, resumos e navegação | HTTP e regressão no Android; proteção cidade/duração reforçada no patch |
| Roteiro | Pacote 2: editor por dia, mover/reordenar, horário/conclusão, notas, exclusão e PUT atômico com snapshot | Aplicar/publicar API e executar conflito/retorno no app |
| Notas e checklist | Pacote 3: notas gerais, memos e itens individuais; propriedade/idempotência/limpeza | HTTP e preservação dos editores em dispositivo |
| Despesas e comprovantes | Pacote 4: centavos, categorias, datas, reembolso manual, versão e anexos privados | Multipart, seletor de documentos e FileProvider no APK |
| Perfil/interesses | Pacote 5: gravação real, seleção persistida, senha atual para alterar e-mail e JWT renovado | Reabrir/rotacionar, falha de rede e mudança de e-mail no app |
| Vi/IA | Pacote 7: OpenAI Responses, sessões/histórico remotos, quota, contexto autorizado, proposta revisável e aplicação explícita/idempotente | Configurar chave/modelo, publicar API e validar resposta real; sem streaming, voz ou imagens |
| Mapa e clima | Maps SDK nativo na ficha, Street View, rota desenhada desde a localização atual e geocodificação de endereços sem coordenadas; Places/Routes/Geocoding ficam protegidos pelo backend; pacote 8 mantém Leaflet/OSM e Open-Meteo nos recursos de viagem | Credenciais Google reais, chamadas faturadas, tiles, panorama e rota em dispositivo |
| PDF e offline | Pacote 9: PDF básico/completo, download privado por conta e leitura local; servidor exige Premium para novos pacotes completos/offline | Arquivos extensos, seletor de destino, expiração/logout e leitura sem rede |
| Premium/Stripe | Integração já existente; benefícios novos usam período pago no servidor, nunca flag do app | Checkout/webhook/Portal em testes, renovação e eventos fora de ordem |
| Persistência | Perfil optativo `persistent`, H2 em arquivo, seed desativado; reinício testado com conta/viagem/direito de acesso | Configurar volume durável e verificar schema existente sem perda de dados |
| Visual e publicação | Tokens floresta/marfim/sálvia e tema claro consistente; novas páginas usam componentes Material | Acessibilidade, teclado/fonte ampliada, APK Gradle, deploy e demonstração |

## Evidências de 18/11

- **30 testes Kotlin/JUnit passaram**, incluindo moeda/datas/roteiro, notas/despesas e proteção do HTML do mapa. Todos os fontes Kotlin foram checados com dependências locais e classe R real gerada por AAPT2. Recursos Android compilaram e vincularam.
- **8 testes da API passaram**, em sete classes: roteiro, notas, despesas, integração dos pacotes 5–9, parsing meteorológico, verificação criptográfica Google e persistência após reinício. Integrações usam Spring/H2 real e provedores substituídos por dublês; não fazem chamadas pagas.
- Maven empacotou a API isolada. O patch cumulativo passa no `git apply --check` contra a fonte original.
- A checagem Kotlin/AAPT2 não monta nem instala um APK. Gradle completo, emulador, HTTP público, Stripe e provedores reais **não foram validados nesta rodada**.

## Evidências de 25/11

- A API Spring compilou e executou **10 testes** para provider mock, roteamento de IDs e fotos por origem, mapper Google, importação idempotente, preservação de metadados e validação de Routes/Geocoding. A ausência da chave de servidor agora produz indisponibilidade explícita, sem erro interno genérico.
- O Android executou os testes unitários e `assembleDebug` com Maps SDK 20.1.0, gerando o APK debug com endpoint local configurado. A validação inclui a decodificação usada para desenhar a rota devolvida pelo backend.
- Não havia chaves Google reais no workspace. Places, Routes, Geocoding, tiles e Street View não fizeram chamadas externas; faturamento, restrições de chave e comportamento em dispositivo ainda precisam de validação operacional.
- Maps 3D 16.0.1 foi avaliado depois das etapas anteriores, mas não entrou no APK: o artefato foi publicado com metadados Kotlin 2.4 e o AGP 9.4.0 do projeto usa compilador Kotlin 2.2.10, que rejeita essa dependência. A tentativa foi removida para manter o build saudável; não foi usada a opção insegura de ignorar a verificação de versão.

As alterações de providers e Google Maps desta rodada foram aplicadas e commitadas na API Spring local. Os demais pacotes 5–9 continuam preservados em [all-packages.patch](../backend-patches/all-packages.patch) até sua integração própria. Nenhum deploy foi realizado.

## Histórico e próxima verificação

As verificações antigas de login, catálogo e salvos continuam registradas no histórico; não comprovam regressão das alterações atuais. [Entrega dos pacotes 5–9](remaining-packages.md) separa o código entregue da fila de integração operacional. Atualizar esta matriz ao executar cada fluxo, registrando ambiente e limite da evidência.

## Revisão das integrações em 27/12/2026

A revisão ainda não comprova funcionamento em produção. A API `develop` recebeu a descoberta da branch `google`, preservando a correção Stripe. O modo automático de descoberta agora exige Google; ausência de chave não seleciona catálogo demonstrativo. Falhas da Vi retornam indisponibilidade, sem gerar conversa ou roteiro simulado. O Android trata exceções de leitura do streaming para liberar a conversa e permitir retentativa. A busca por cidade usa o país cadastrado, sem fixar Brasil.

Implementações concluídas nesta revisão:

- Países e busca remota de cidades precedem os lugares; o destino também pode ser importado pelo editor de viagens.
- Filtros Google preservam destino e paginação; somente relevância é oferecida, sem simular ordenação global por página. A UI mostra a quantidade carregada, pois o total não é fornecido pelo Google.
- Importação vincula lugares à cidade, preserva coordenadas com sete casas decimais e comporta referências de fotos longas.
- Banco padrão em arquivo, com seed desativado inclusive no carregador de cidades. Dados demonstrativos já existentes não são removidos automaticamente.
- A Vi busca candidatos reais do Google para o destino, permite escolher ou criar uma viagem, revisar a proposta e aplicá-la. O chat mantém seu adaptador, permite cancelar e repetir falhas, e preserva respostas completas quando a conexão fecha.

Validação local: 42 testes da API e 40 do Android passaram, sem falhas; `assembleDebug` gerou o APK. O novo teste integrado cobre banco vazio sem seed, importação repetida de cidade, precisão das coordenadas, candidatos da Vi e aplicação idempotente. Google e IA usam dublês somente nos testes: isso não comprova chamadas reais aos provedores.

A tentativa de consultar a API do Render expirou. Não havia dispositivo conectado ao adb. Chamadas reais Google/Gemini, validação visual no dispositivo e persistência no volume do Render continuam sem comprovação. Nenhum deploy foi realizado.

## Exploração validada em 01/01/2027

A API do Render respondeu após 168,6 segundos. Busca, paginação e detalhes foram consultados em produção. A implementação nova foi validada com API local, Google real e APK no emulador, incluindo seleção de cidade, lista/mapa, filtro de categoria e troca de fotos. A compilação limpa passou 43 testes da API e 40 do Android. [Evidências e limites](exploration-validation.md). Nenhum deploy foi realizado.
