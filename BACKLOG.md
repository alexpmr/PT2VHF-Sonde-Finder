# Backlog — PT2VHF Sonde Finder

Itens relatados em testes. Registrar aqui; implementar quando o mantenedor pedir.

## Aberto

- **Alarme de pouso com o app fechado** (02/12/2026): feito na versão de teste 1.13.0 (serviço em primeiro plano com
  notificação fixa "alarme ativo") e retirado na 1.13.1, porque o Google Play só aceita esse tipo de serviço com uma
  declaração na Play Console que inclui um vídeo mostrando o uso. Depende do mantenedor gravar o vídeo e preencher a
  declaração; o código retirado está no commit `077834a`. Até lá o alarme funciona com o app aberto.

## Resolvido

- **v1.13.7** — "Sem conexão" (relatado em 23/12/2026): o SondeHub limitou as consultas da rede (HTTP 429) porque o
  app pedia a lista a cada 5 s e a trilha a cada 30 s, e o SondeHub pede aos aplicativos que não consultem por tempo.
  Agora a sonda na tela vem pelo canal ao vivo (tópico `sondes/<serial>`); a lista é pedida a cada 1 min com sonda em
  voo e a cada 2 min sem; a trilha, uma vez e depois a cada 5 min só durante o voo; recuperações a cada 10 min; as
  sondas em voo do alarme a cada 5 min. Quando o SondeHub recusa (429 ou 403), nada é pedido por 10 min e o selo
  mostra "Pausa até HH:MM" (`SondeHub.Pause`). A lista continua sendo pedida por tempo porque o canal ao vivo não
  tem "sondas perto de um lugar"; o tópico `sondes-new/#` permitiria trocar isso por avisos de sonda nova.

- **v1.13.6** (a 1.13.5 foi gerada para teste e não publicada) — Altitude e velocidade com o valor atual e o máximo do voo (pedido em 22/12/2026), e ajustes de
  unidade relatados em 23/12/2026: abaixo da altitude e da velocidade horizontal aparece o máximo do voo, e abaixo
  da temperatura a mínima, na unidade escolhida em Configurações (`FlightLogic.peaks`, a partir da trilha; sem
  trilha a linha não aparece). O cartão de temperatura não repete mais o valor na outra unidade (era lido como
  "mínima em °F"). Velocidade vertical em m/s ou nós, escolhida em Configurações (`Format.vSpeedText`). Sigla de nós corrigida de kn para kt (23/12/2026).
- **v1.13.4** (não publicada: saiu junto com a 1.13.6) — Pouso previsto não aparecia mais (relatado em 22/12/2026): o SondeHub passou a responder 403 a
  `GET /predictions` para aplicativos de terceiros. A previsão passa a vir pelo canal ao vivo do SondeHub (MQTT
  sobre WebSocket, um tópico por sonda: a da tela e as que o alarme de pouso acompanha; `PredictionFeed` e `Mqtt`,
  com testes). Voo encerrado: último pouso previsto do resumo do voo, pedido uma vez por sonda. O alarme de pouso
  usava a mesma previsão e também estava parado; voltou, com aviso cerca de um minuto depois de a sonda aparecer.
- **v1.13.3** (não publicada: saiu junto com a 1.13.4) — Raio de busca do Filtro de 1 a 200 km, com padrão de 100 km (pedido em 22/12/2026; antes o
  limite e o padrão eram 25 km). O controle deslizante para de 1 em 1 km até 25 km, de 5 em 5 até 100 km e de
  10 em 10 até 200 km (`RadiusScale`, com testes). Quem já tinha um raio gravado continua com ele; o padrão novo
  vale para quem nunca aplicou o Filtro.
- **v1.13.2** — Pedidos do backlog: rumo pelo GPS em movimento por padrão (parado, continua a bússola do celular);
  botão **Ir até o pouso**, que abre o app de navegação (Google Maps, Waze...) no pouso previsto ou na última
  posição; **Compartilhar sonda** (última posição, pouso previsto, endereço e link do SondeHub); aviso no APK do site
  convidando para o teste do Google Play ("Tornar-se testador", repetido a cada 3 dias até aceitar ou dispensar);
  MainActivity dividida em partes menores (rumo, detector, alarme, consulta ao SondeHub, endereços); testes da
  leitura das respostas do SondeHub; pequenas correções (comentários do limiar de rumo do GPS, do detector, de
  `showTitle` e da chave no `build-apk.yml`; User-Agent do SondeHub com a versão do app; raio inicial igual ao padrão).
  "Levar a 1.12.0 ao Google Play" deixou de valer: a chave de envio foi trocada em 19/12/2026 e o teste fechado
  recebeu a 1.13.1 e a 1.13.2.
  Pedidos feitos nos testes: nome curto "Sonde Finder" no ícone do celular; alarme de pouso ligado a 5 km e detector
  de proximidade ligado por padrão; filtro padrão de 25 km e 24 h; tela de abertura de 5 s; verificação de versão
  nova a cada abertura do app; toque no cartão de altitude alterna **altitude × altura** acima do solo (elevação do
  pouso previsto; sem previsão, a altitude do celular); velocidade horizontal em km/h, m/s ou nós nas
  Configurações; temperatura em °C e °F ao mesmo tempo.
- **v1.12.0** — Campo de pouso: não funcionava porque mostrava "—" quando a sonda não estava caindo ou estava sem
  sinal há mais de 10 min; agora mostra quanto falta enquanto cai e o horário estimado do pouso quando já caiu
  (previsão, senão altitude / velocidade de descida a partir do último pacote). Local do pouso com rua, bairro e
  cidade (Geocoder do Android, Nominatim como reserva; consulta só quando o ponto muda). Tipo de mapa (inclusive
  satélite) nas Configurações. Card do mapa recolhível pela alça. Bússola: sem o card de temperatura/pressão e
  sem a linha de rumo em texto, distância menor e bússola maior, balão/paraquedas no centro, endereço do alvo.
- **v1.11.0** — Tela de Configurações (⚙): altitude em metros ou pés (vale para todas as altitudes; distâncias e
  velocidades continuam métricas), temperatura em °C ou °F, e o alarme de pouso a X km (saiu do Filtro).
  Campos de temperatura (`temp`) e pressão (`pressure`, hPa) do último pacote no mapa e na bússola ("—" quando a
  sonda não envia). Nome e versão no topo: "PT2VHF Sonde Finder 1.11.0". OTA completo: APK do site pelo
  `update.php` (release assinada → `sync-sonde-release.yml` → aviso no app, download conferido por SHA-256 e
  certificado) e, na versão `play`, Google Play In-App Updates (flexível). Mapa de satélite de fundo
  (estilo "Satélite": Esri World Imagery + camada de fronteiras e nomes de lugares, com atribuição), pedido em 27/11/2026.
  Nova chave de assinatura (27/11/2026, SHA-256 `db5e19d5…121d`): a senha da chave da v1.9.0 se perdeu; quem tem o
  APK 1.9.0 do site precisa desinstalar uma vez antes de instalar a 1.11.0 (no Play, pedir a troca da chave de envio).

- **v1.10.0** — Ícone conforme a fase do voo: balão subindo, paraquedas descendo (ponto quando parada ou sem sinal
  há mais de 10 min). Alarme de pouso configurável (Filtro › 2–50 km): som, vibração e aviso quando o pouso
  previsto de uma sonda no ar (até 400 km) ficar a essa distância do usuário; verifica a cada minuto, com o app
  aberto. Conexão mais persistente: consulta a cada 5 s, uma por vez (a rodada é pulada se a anterior não
  respondeu, sem fila; causa do atraso de 25 min relatado em 26/11/2026), trajetória e previsão numa thread
  própria, tempos limite curtos e selo "Atualizado há X" quando não chega dado novo.
- **v1.9.0** — Contagem de usuários: o app envia ao site (`sonde_activity.php`), no máximo 2×/dia, um
  identificador aleatório da instalação (UUID guardado só no aparelho), a versão e a plataforma, nas versões do
  site e do Play; opção para desligar em ⓘ. Política própria em `/privacidade-sonde`. O item "Atualização
  automática pelo site" deixou de valer: a distribuição é só pelo Google Play (pedido do mantenedor).
- **v1.8.0** — Confirmar antes de fechar o app (Voltar no mapa pergunta; na bússola volta ao mapa; Android 8–16).
  Seta do selo de distância: estava certa, mas o ícone assimétrico girado parecia apontar para o outro lado;
  trocado por seta simétrica. Altitude/distância/idade sem quebra de linha na lista (espaço não separável).
  Versões `github` (APK do site, com OTA) e `play` (AAB, sem OTA nem `REQUEST_INSTALL_PACKAGES`).

- **Busca histórica retornava só ~8 sondas** (v1.7.0). O `GET /sondes` só enxerga ~3–4 dias.
  Janelas acima de 3 dias agora usam `GET /sondes/summary` (fatias de 30 dias, divididas quando
  batem o limite de 200), consultado numa área maior porque o servidor casa a área por outro ponto
  do voo; o app filtra pela última posição recebida ou pelo pouso previsto dentro do raio.
  Teste real (Brasília, 25 km, 1 ano): 13 consultas, ~8 s, 164 voos.
  Confirmado em campo pelo testador: passou a retornar mais sondas.
