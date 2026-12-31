# PT2VHF Sonde Finder

www.PT2VHF.com

App Android para localizar e resgatar radiossondas usando os dados abertos do [SondeHub](https://sondehub.org).
Funciona como um "detector de metais": mostra no mapa as sondas que caíram perto de você — inclusive há meses — e
uma bússola com agulha estilo ADF aponta para a escolhida, com a distância embaixo.

## Funções

- **Mapa** (MapLibre + OpenFreeMap/OpenStreetMap, tema escuro, ou **satélite** Esri World Imagery com nomes de lugares; nomes sempre de pé ao girar) com todas as sondas do filtro, sua posição, a trajetória e o pouso previsto da sonda selecionada.
- **Fase do voo no mapa**: balão enquanto a sonda sobe, paraquedas enquanto desce (ponto quando parada ou sem sinal há mais de 10 min).
- **Configurações** (⚙ no topo): altitude em metros ou pés, temperatura em °C ou °F, velocidade horizontal em km/h, m/s ou nós (kt), velocidade vertical em m/s ou nós (kt), tipo de mapa (inclusive satélite) e o alarme de pouso. Nome e versão no topo ("PT2VHF Sonde Finder 1.13.6").
- **Altitude × altura**: toque no cartão de altitude (mapa ou bússola) para alternar entre a altitude acima do nível do mar e a altura acima do solo (elevação do pouso previsto; sem previsão, a altitude do celular).
- **Temperatura e pressão** do último pacote da sonda selecionada, no card do mapa ("—" quando a sonda não envia o dado); a temperatura aparece na unidade escolhida em Configurações.
- **Extremos do voo**: em letra menor, abaixo da altitude e da velocidade horizontal, o máximo do voo; abaixo da temperatura, a mínima. Vêm da trilha da sonda: sem trilha, a linha não aparece, e num voo antigo (sem trilha no SondeHub) só a altitude máxima é conhecida.
- **Pouso**: enquanto a sonda cai, quanto falta ("~12 min"); depois de cair, o horário estimado do pouso ("~14:32"). **Local do pouso** com rua, bairro e cidade (Geocoder do Android; Nominatim/OpenStreetMap como reserva).
- **Card do mapa recolhível**: toque na alça do card para ver mais mapa.
- **Bússola**: grande, com o ícone de balão (subindo) ou paraquedas (descendo) no centro e o endereço do alvo embaixo da distância.
- **Filtro** de raio (1–200 km) e janela de tempo (1 h a 1 ano), salvo no aparelho; padrão de 100 km e 24 h.
- **Seleção** automática (a que transmitiu mais recentemente) ou manual (toque no mapa ou pela lista).
- **Bússola** com agulha ADF apontando para a última posição recebida ou para o pouso previsto; rumo, "vire X°", elevação para a antena e tempo até o pouso.
- **Idade do dado**: "há X s/min/d" com cor (verde < 30 s, âmbar < 2 min, vermelho acima).
- **Resgates**: relatos do SondeHub (`/recovered`) marcam sondas já recuperadas (verde) ou não achadas; opção de escondê-las.
- **Aviso** quando o último pacote foi recebido muito acima do solo (a sonda pode ter caído adiante, no rumo indicado).
- **Detector de proximidade**: bipe e vibração cada vez mais rápidos a partir de 5 km; som diferente abaixo de 50 m. Ligado por padrão; o app lembra se você desligar.
- **Alarme de pouso** (Configurações › Alarme de pouso: 2, 5, 10, 20 ou 50 km): som e vibração quando o pouso previsto de uma sonda no ar, a até 400 km, ficar a essa distância de você. Ligado a 5 km por padrão. Verifica a cada minuto, com o app aberto.
- **Ir até o pouso**: abre o app de navegação (Google Maps, Waze...) no pouso previsto ou, sem previsão, na última posição.
- **Compartilhar sonda**: envia por WhatsApp e outros apps a última posição, o pouso previsto, o endereço e o link do SondeHub; também copia as coordenadas.
- **Rumo**: em movimento usa o rumo do GPS (padrão); parado, a bússola do celular.
- **APK do site**: convida para o teste fechado do Google Play (cadastro no site, desinstalar o APK e instalar pela loja).
- **Idiomas**: inglês (padrão para idiomas sem tradução), português, espanhol, alemão, francês, italiano e polonês. No Android 13+ dá para escolher o idioma só do app em Configurações › Apps.

## Dados (SondeHub v2)

| Uso | Endpoint |
| --- | --- |
| Sondas na área (último pacote de cada) | `GET /sondes?lat&lon&distance&last` |
| Posição da sonda na tela (no ar) | canal ao vivo do SondeHub: MQTT sobre WebSocket, tópico `sondes/<serial>` |
| Trajetória | `GET /sondes/telemetry?duration&serial` |
| Previsão de pouso (sonda no ar) | canal ao vivo do SondeHub: MQTT sobre WebSocket, tópico `prediction/<serial>` |
| Último pouso previsto (voo encerrado) | `GET /sondes/summary`, uma vez por sonda |
| Relatos de resgate | `GET /recovered?lat&lon&distance&last` |

O SondeHub pede que os aplicativos não consultem por tempo: uma consulta, depois o canal ao vivo. A sonda na tela segue pelo canal ao vivo (posição a cada poucos segundos). A lista é consultada a cada 1 min com sonda no ar e a cada 2 min sem, uma requisição por vez: se a anterior ainda não respondeu, a rodada é pulada, sem fila. A trajetória é pedida uma vez e cresce com as posições que chegam, com uma conferência a cada 5 min durante o voo. Relatos de resgate a cada 10 min. Se o SondeHub recusar as consultas (HTTP 429 ou 403), nada é pedido por 10 min e o selo mostra "Pausa até HH:MM". A previsão de pouso não é mais pedida: chega pelo canal ao vivo do SondeHub, cerca de uma por minuto para cada sonda no ar (desde 22/12/2026 o SondeHub responde 403 a `GET /predictions` para aplicativos de terceiros). Sem lista nova 30 s depois do prazo da consulta seguinte, o selo "ao vivo" vira "Atualizado há X".

## Compilar

Requer JDK 17+ e Android SDK (compileSdk 36).

```bash
./gradlew assembleRelease
```

O APK sai em `app/build/outputs/apk/release/` (assinado com a chave de debug, para instalação direta).
### Assinatura e atualizações

A versão do Google Play usa o aviso de atualização do próprio Play (In-App Updates, flexível: baixa em segundo plano e pede para reiniciar). A versão do site (APK)
verifica a cada abertura do app (e pelo botão ⓘ › Verificar atualizações) o catálogo
`https://www.pt2vhf.com/update.php?product=sonde&platform=android&kind=apk`, no mesmo formato do
PT2VHF Speed Alert (versão, notas, link `download.php?product=sonde&file=PT2VHF-Sonde-Finder-vX.Y.Z.apk`,
tamanho e SHA-256). O APK baixado é conferido e entregue ao instalador do Android.

Para atualizar por cima, todas as versões publicadas precisam da **mesma chave permanente**. Configure os
secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` e `ANDROID_KEY_PASSWORD`
no repositório; sem eles o workflow gera um APK com chave de debug (sufixo `-DEBUG-KEY`), que não deve ser publicado.

O workflow **Build APK** do GitHub Actions roda os testes e gera o APK e o AAB a cada push em `main` (aba Actions →
artefato). Com os secrets, confere que o certificado é o da chave permanente (SHA-256 `db5e19d5…121d`, chave criada em 27/11/2026; a chave da v1.9.0 foi substituída porque a senha se perdeu) e cria a GitHub Release `vX.Y.Z` com o APK e o AAB. O workflow `sync-sonde-release.yml` do repositório do
site pega essa release (a cada hora ou sob demanda), confere hash e assinatura e publica o APK em
`downloads/sonde-finder/`, o `updates.json` (OTA) e o link do APK dos e-mails. O AAB vai para a Play Console.

Requer Android 8.0+ e permissão de localização.
