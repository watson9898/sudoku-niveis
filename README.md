# Sudoku Níveis

App Android nativo (Kotlin + Jetpack Compose) de sudoku com progressão por níveis.

## Baixar e instalar

O instalador pronto (APK) fica na página **Releases** deste repositório: abra a versão mais recente e baixe o arquivo `SudokuNiveis_v<versão>.apk` no celular Android (8.0 ou mais novo). Ao abrir, permita "instalar apps desconhecidos" para o navegador ou gerenciador de arquivos.

Para atualizar, instale o APK novo por cima: o progresso salvo é mantido.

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
- `index.html`, `style.css`, `game.js`: versão web original (primeira versão do jogo)
