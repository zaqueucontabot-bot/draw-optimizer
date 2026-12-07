# Draw Optimizer

App Android de otimização via **Shizuku**, com **ativar e desativar por módulo**.
Todos os créditos de terceiros foram trocados por **Draw Optimizer**.

## O que faz

Cada módulo tem um botão **Ativar** e um botão **Desativar**. Desativar reverte
o que Ativar fez. Os scripts ficam em `scripts/` (e dentro do app, em
`app/src/main/assets/scripts/`).

Módulos:

| Módulo | Ativar | Desativar |
|---|---|---|
| Apps do sistema | `scripts/apps/ativar.sh` | `scripts/apps/desativar.sh` |
| Performance Brevent | `scripts/brevent/ativar.txt` | `scripts/brevent/excluir.txt` |
| Ghost — RAM / sistema | `scripts/ghost/adicionar.txt` | `scripts/ghost/remover.txt` |
| Ghost — build.prop | `scripts/ghost/script_ram.sh` | — (reverter é manual, ver abaixo) |
| Xzen Performance | `scripts/xzen/on.sh` | `scripts/xzen/off.sh` |
| Gaming | `scripts/gaming/gaming.sh` | reiniciar o celular |
| Chipset Exynos / Kirin / Mediatek / Octacore / Snapdragon / Unisoc | `scripts/chipset/*_boost.sh` | `scripts/chipset/*_remove.sh` |

## Interface (v2)

Ecrã principal organizado por categorias: **Otimização, Jogos, Sistema,
Bateria, Ecrã, Toque e Rede**. Cada categoria abre a sua secção; todos os
módulos mantêm Ativar / Desativar reversível.

- **Sistema → Debloat**: lista completa de pacotes com busca e filtros
  (todos, sistema, utilizador, desativados, removidos), etiquetas
  **Safe / Caution / Core**, revisão antes de aplicar, snapshot antes de
  mudanças arriscadas e desfazer por pacote. Pacotes protegidos (framework,
  System UI, Settings, telefone, instaladores, Shizuku, launcher e teclado
  atuais) são recusados. Toque num app para: desativar/ativar, suspender,
  parar, limpar dados, notificações, 2º plano, abrir definições.
- **Sistema → Limpar caches**: apara caches de todos os apps
  (`pm trim-caches`) medindo o espaço livre antes/depois, e limpa o cache
  de apps selecionados (`pm clear-cache`).
- **Ecrã → Resolução**: mudar resolução/DPI (`wm size` / `wm density`) com
  valores predefinidos, personalizado e restaurar padrão.
- **Toque**: velocidade do ponteiro, atraso de toque longo e animações de
  janela, com reversão dos valores originais.
- **Bateria**: bateria adaptável e restrição de apps em 2º plano (AppOps).
- **Rede**: dados móveis, Wi-Fi e bloqueio de dados em 2º plano por app.
- **Idiomas**: português (padrão) e inglês, com seletor no ecrã principal.
- **Registo de comandos**: cada comando executado mostra o comando exato,
  a saída e o veredito (aplicado / não aplicado / recusado / falhou),
  com copiar/partilhar a um toque.

## Requisitos

- Android 8.0 ou superior.
- **Shizuku** instalado e pareado (via ADB ou pareamento sem fio). É o Shizuku
  que permite rodar `settings put`, `cmd` e `pm` sem root.
- Sem root, só `settings put` e `cmd` têm efeito comprovável. A maioria dos
  `setprop` (`ro.*`, `persist.*`) **não é alterada sem root**, e muitas
  propriedades `debug.*` não correspondem a nenhuma configuração real.
- O script de build.prop (`scripts/ghost/script_ram.sh`) **exige root** e
  escreve em `/system/build.prop`, que é somente leitura no Android moderno.

## Como usar

1. Instale o APK (gerado pelo GitHub Actions, ver abaixo).
2. Instale o app **Shizuku**, pareie via ADB e autorize o Draw Optimizer nele.
3. Abra o Draw Optimizer, toque em "Verificar Shizuku" e depois em
   "Autorizar no Shizuku".
4. Toque em **Ativar** no módulo que quiser. Para reverter, toque em
   **Desativar** no mesmo módulo. Reiniciar o celular também desfaz os
   ajustes que não são persistentes.

## Avisos de risco — leia antes de ativar

- **Desativar proteção térmica é arriscado** para a bateria e o hardware.
  Os módulos Xzen, Gaming e de chipset mexem em limites térmicos.
- **Desativar apps desativa Play Store, Chrome e YouTube**, entre outros.
  O app pede confirmação antes e oferece "Ativar apps" para reverter.
- **O módulo Xzen desliga a localização** (`location_providers_allowed` e
  `location_mode 0`) ao ativar. Para voltar, desative o módulo ou reative a
  localização nas configurações do celular.
- Os arquivos `docs/heapsize.xml` e `docs/ram_settings.xml` **não são
  arquivos reais do Android** e não fazem nada — estão em `docs/` só como
  referência, com esse aviso. Não são executados pelo app.
- Os comandos originais foram corrigidos onde estavam quebrados (ver
  `docs/known-issues.md`). Nenhum script baixa nada da internet, nem apaga
  arquivos.

## APK

O APK é gerado pelo GitHub Actions (`.github/workflows/build-apk.yml`) a cada
push na branch `main`. Baixe o artefato `draw-optimizer-debug-apk` na aba
**Actions** do repositório. O APK de debug não é assinado para a Play Store.

## Interface (v3)

Tela principal estilo VOID ADB (modelo recriado com conteúdo próprio do
Draw Optimizer), em vermelho e branco, com splash, animações e fundo de
meteoros (desligável nas definições):

- **Splash**: "Bem-vindo" + "criado por Draw", barra fina de progresso.
- **Cartão do aparelho**: modelo, GPU, Hz do ecrã, Android, RAM e estado
  do Shizuku.
- **Botão grande LIGAR/DESLIGAR** + **perfis EXTREMO / EQUILIBRADO /
  BATERIA / PERSONALIZADO**.
- **Favoritos**: fixa módulos e ajustes com a estrela ★.
- **Abas JOGOS / BOOST / GPU / CPU / ÁUDIO**: 22 ajustes com
  Ativar/Desativar (animações, taxa de atualização, modo jogo por app,
  turbo, ART, guardas de 2º plano, Doze, bateria, rede, DNS, áudio,
  fstrim, temperatura).
- **Plugins**: APO Performance, Frost Guard e G-Phantom (conteúdo próprio).
- **Root separado**: só o Ghost build.prop vive na secção Root, com backup
  automático e restauro; nada do resto do app usa root.
- **Ícone**: olho roxo original (Draw Optimizer), em `icon-v3/`.

## Como reverter tudo

Toque em **Desativar** em cada módulo ativado. Para o Gaming, reinicie o
celular. Para o build.prop, a reversão é manual (remover as linhas
adicionadas em `/system/build.prop`, com root).

## v4 — versão final

- Logo da borboleta (foto P&B), tema preto AMOLED puro (#000000), Liquid Glass.
- Vídeo da borboleta em loop como splash e fundo animado de todas as telas.
- Processador exato (ex.: Snapdragon 778G), gráficos de desempenho ao vivo
  (CPU/RAM/bateria/temperatura), detalhes completos do aparelho e da bateria.
- Login opcional (Google / Apple ID) — o app funciona sempre sem conta.
- Debloat refeito: estado real de cada app, busca, categorias Safe/Médio/Risky.
- **Animações estilo Apple:** entrada de cartões em cascata com overshoot de
  mola, botões e cartões com escala ao toque (encolhem e voltam com mola),
  troca de categoria/aba/filtro com deslize + crossfade, transições entre
  telas com slide + fade (300 ms, FastOutSlowIn), pop de mola no chip
  selecionado, expansão/colapso animado de secções. Tudo a 60 fps, sem
  dependências novas (interpolador de mola próprio em `AnimHelper.kt`).
- Shizuku: provider corrigido para `${applicationId}.shizuku` (o app debug
  usa `com.drawoptimizer.debug`, era por isso que o Shizuku não reconhecia).
