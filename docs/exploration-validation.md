# Exploração de lugares — validação de 01/01/2027

## Entrega

- Seletor de destino em painel com busca de cidades, sugestões automáticas e país opcional pesquisável.
- Países, cidades e divisões administrativas são excluídos dos resultados visitáveis do Google.
- A cidade escolhida delimita a busca pelo viewport fornecido pelo Google. Não se exige coincidência textual de abreviações de estado para resultados dessa área.
- Lista com espaçamento entre cards, filtros ativos removíveis e paginação. O número exibido corresponde aos lugares carregados, não ao total global do Google.
- Alternância Lista/Mapa com os mesmos filtros. Mover o mapa oferece “Buscar nesta área”; nenhum pedido é disparado continuamente durante o movimento. Marcadores abrem um resumo e os detalhes.
- Detalhes com galeria horizontal, contador, botões anterior/próxima, autoria por foto e retentativa. Lugares Google já importados consultam os detalhes atuais para obter a galeria.
- Primeiro acesso à API tolera até 180 segundos de espera de leitura, com explicação visível durante a conexão inicial.

## Chamadas reais

O Render respondeu ao health com HTTP 200 após 168,6 segundos. A busca por museus em São Paulo retornou 20 lugares e token de continuação; a segunda página também retornou 20. Autocomplete de Paris e detalhes de um museu responderam com HTTP 200.

O pacote alterado foi executado localmente com banco temporário sem seed, consultando o Google real com a chave fornecida. A descoberta de Paris retornou 20 lugares e uma segunda página com 18 IDs novos. Uma busca por área com categoria museu retornou 20 lugares. Detalhes retornaram 10 fotos; duas imagens responderam com HTTP 200 e conteúdo JPEG. Quantidades e ordem podem mudar conforme o Google.

Essas chamadas não usam provedores simulados. Testes automatizados de regressão usam dublês externos para conferir contratos e falhas de forma repetível.

## Android

APK instalado no emulador Medium_Phone. Navegação verificada como visitante: entrar em Explorar, buscar Paris mundialmente, escolher Paris/França, carregar lugares, alternar para o mapa, mover a área, buscar novamente e aplicar a categoria Museu. A UI exibiu “Filtros (1)” e o filtro removível.

A ficha da Torre Eiffel exibiu uma foto real, contador 1/10, depois 2/10, com mudança do crédito do autor. O mapa exibiu tiles Google e marcadores reais. Não houve falha de autorização do Maps nem exceção fatal nos logs consultados.

## Verificação e publicação

`./mvnw clean verify -q`: 43 testes, zero falhas/erros. `./gradlew testDebugUnitTest assembleDebug --offline`: 40 testes, zero falhas/erros, APK gerado.

Produção foi consultada, mas não recebeu deploy nesta rodada. Os novos endpoints de área e a galeria exigem publicar a API junto da atualização do app. O APK de entrega usa o Render; a variante local foi usada apenas para validar o código ainda não publicado. As datas Git foram ajustadas manualmente conforme solicitado e não representam a data desta validação.

## Referências de contrato

[Text Search do Google](https://developers.google.com/maps/documentation/places/web-service/reference/rest/v1/places/searchText): restrição geográfica e continuidade dos parâmetros na paginação. [Fotos do Places](https://developers.google.com/maps/documentation/places/web-service/place-photos): referências atuais, carregamento de fotos e atribuição dos autores.
