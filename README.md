# Sudoku Níveis

Sudoku com progressão por níveis: app Android nativo (Kotlin + Jetpack Compose) e versão web instalável no iPhone.

## Baixar e instalar

O instalador pronto (APK) fica na página **Releases** deste repositório: abra a versão mais recente e baixe o arquivo `SudokuNiveis_v<versão>.apk` no celular Android (8.0 ou mais novo). Ao abrir, permita "instalar apps desconhecidos" para o navegador ou gerenciador de arquivos.

Para atualizar, instale o APK novo por cima: o progresso salvo é mantido.

## Versão web (iPhone, Android e computador)

Link: https://sudoku-niveis.app-rotina.workers.dev

- **iPhone (Safari):** abrir o link → Compartilhar → Adicionar à Tela de Início.
- **Android (Chrome):** abrir o link → 3 pontinhos → Instalar aplicativo (ou usar o APK).
- Mesmos modos, níveis, pontuação, histórico, sequência e sugestões. Funciona sem internet e salva o progresso no aparelho.
- Diferenças: sem lembrete diário (o navegador do iPhone não agenda notificações) e os tabuleiros não são idênticos aos do APK (mesmas regras, outro gerador de números).
- Publicar: `npx wrangler deploy` (publica `web/`; subir `VERSION` em `web/sw.js` a cada mudança).

## Modos

- **Clássico 9×9**: 100 níveis × 10 jogos = 1000 jogos. Começa com 45 pistas e chega a 23 no nível 100.
- **Crescente 4×4 → 9×9**: 40 níveis × 10 jogos = 400 jogos. Níveis 1–10 em 4×4, 11–20 em 6×6, 21–30 em 8×8 e 31–40 em 9×9.

Em ambos, o próximo nível só abre quando os 10 jogos do nível atual são concluídos.
Todos os tabuleiros são gerados no aparelho de forma determinística (o mesmo nível/jogo é sempre o mesmo tabuleiro) e têm solução única.

## Recursos

- Tema claro, escuro ou do sistema; grade desenhada com linhas alinhadas ao pixel (finas entre células, grossas entre blocos).
- Notas, dica, desfazer, apagar, limite de 3 erros, cronômetro com pausa automática.
- Pontuação e 1–3 estrelas por jogo, histórico de partidas, sequência de dias jogados.
- Lembrete diário por notificação (só avisa se ainda não jogou no dia).
- Progresso salvo automaticamente no aparelho, inclusive o jogo em andamento.
- Área de sugestões (salvas localmente, com opção de compartilhar).

## Compilar

Requer JDK 17+ e Android SDK 36.

```powershell
cd android
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease
```

O APK sai em `android/app/build/outputs/apk/release/`.

Os testes (`AllGamesTest`) geram e jogam até a vitória todos os 1400 tabuleiros, conferindo solução única e que nenhum se repete.

## Estrutura

- `android/app/src/main/java/br/com/sudokuniveis/core/`: motor (gerador/resolvedor genérico, partida, progresso, lembrete)
- `android/app/src/main/java/br/com/sudokuniveis/ui/`: telas em Compose
- `web/`: versão web (HTML/JS puro): `engine.js` (gerador, resolvedor, partida) e `app.js` (telas)
