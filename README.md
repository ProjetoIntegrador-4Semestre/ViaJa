# Viajá App Android

O Viajá é um app Android para encontrar lugares e montar roteiros de viagem. Você pode explorar destinos como visitante. Com uma conta, pode salvar lugares, criar viagens e conversar com a Vi, a assistente do app. Ele foi utilizado como Projeto Integrador do Senac e usa a API Viajá para buscar informações e guardar os dados da conta.

O que você pode fazer:

- Explorar lugares. Escolha país e cidade, pesquise lugares e filtre por categoria, faixa de preço e nota mínima. Alterne entre lista e mapa; ao mover o mapa, use “Buscar nesta área” com os mesmos filtros. Na tela Início, você também pode ver lugares próximos se permitir o acesso à localização aproximada.
- Abrir a ficha de um lugar. Confira endereço, galeria de fotos com navegação por deslize, preço e avaliações, quando disponíveis. Veja o mapa, abra o Street View onde houver cobertura ou trace uma rota de carro a partir da sua localização. Com uma conta, você pode salvar lugares, dar uma nota aos lugares do catálogo e adicionar paradas a uma viagem. A API atualmente bloqueia a remoção individual de lugares salvos.
- Montar uma viagem. Escolha o destino, as datas e o orçamento. Organize as paradas por dia, defina horários e marque as visitas concluídas.
- Organizar notas e gastos. Use o caderno para anotar informações da viagem, registrar detalhes de cada parada e manter um checklist. Lance despesas para acompanhar quanto já gastou, quanto resta do orçamento e quais valores ainda espera receber como reembolso. Você também pode anexar comprovantes privados.
- Pedir ajuda à Vi. Converse com a assistente ou peça uma proposta de roteiro. A resposta aparece à medida que chega. Você revisa a proposta antes de aprová-la. Se aprovada, ela pode substituir as paradas do roteiro atual.
- Consultar e levar os dados da viagem. Veja o mapa das paradas e a previsão do tempo. O app gera um PDF com o resumo da viagem. O Premium libera um PDF mais completo, uma cópia para consulta offline e mais uso da Vi. A cópia offline guarda os dados da viagem no aparelho.
- Gerenciar sua conta. Entre com e-mail e senha ou com o Google. No perfil, você pode editar suas preferências e excluir a conta. Se esquecer a senha, o app permite pedir um código por e-mail. A compra e o cancelamento do Premium abrem no navegador pelo Stripe em ambiente de testes.
Como o app funciona por dentro
As Activities controlam as telas, e os Layouts XML definem como os elementos aparecem. Os ViewModels mantêm dados como os filtros ativos e o estado de carregamento. As listas usam RecyclerView. Quando você toca em um lugar, um Intent leva seu identificador à Activity de detalhes, que usa esse ID para pedir a ficha à API.

Os repositórios fazem as chamadas à API com Retrofit e OkHttp. O Gson converte o JSON da resposta em objetos que o app consegue usar. Depois do login, o app guarda o JWT da sessão criptografado com uma chave do Android Keystore e envia o token nas chamadas que exigem uma conta.

De onde vêm os dados:

- Lugares. A tela Explorar consulta cidades e lugares no Google Places pela API. Sem configuração ou em caso de falha, mostra o erro e permite tentar novamente; não substitui resultados por demonstrações. Os filtros e o botão de carregar mais se adaptam à fonte da busca. Ao salvar um resultado externo ou colocá-lo no roteiro, a API cria ou reutiliza um registro interno para esse lugar.
- Mapas e clima. O Maps SDK for Android foi utilizado para mapa e Street View. A API do Viajá consulta os serviços do Google para converter endereços em coordenadas e calcular rotas. O mapa da viagem usa Leaflet e OpenStreetMap, e a previsão vem do Open-Meteo por meio da API.
- Conta, Vi e Premium. O servidor usa Google OAuth para login, Resend para enviar códigos de recuperação, Gemini nativo ou OpenAI Responses, conforme o modelo configurado, para gerar respostas da Vi e Stripe para verificar a assinatura. Por padrão, o app se conecta à API hospedada no Render. As integrações dependem da configuração do servidor, e o mapa do local também precisa da chave do app Android.

A reformulação da exploração e os testes reais estão registrados em [validação da exploração](docs/exploration-validation.md).
