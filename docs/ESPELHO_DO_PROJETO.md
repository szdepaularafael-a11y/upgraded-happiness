# Espelho do projeto NEXUS — do começo até aqui

Este documento resume tudo o que foi pedido, o que cada etapa significa tecnicamente e o que existe de verdade.

## Linha do tempo

| # | Documento | O que pedia | Situação |
|---|-----------|-------------|----------|
| 1 | NEXUS VISION X — Cinema Engine Ultra | Modificar um APK de filmes: cor, sombras, áudio, desempenho, sem perder o design | Plano. Dependia de receber o APK e saber se havia autorização. Não gera filmes nem remove anúncios por si só. |
| 2 | OMEGA Master Prompt | Equipe de engenharia: inspeção, plano, Color/Depth/Audio/Performance, build e entrega com evidências | Metodologia. Define "não declarar sucesso sem prova". |
| 3 | OMEGA APK Reengineering System | Reconstruir como navegador com URLs, motor de imagem/áudio e matriz de compatibilidade | Metodologia + arquitetura de módulos. |
| 4 | SUPREME BROWSER | Navegador Android próprio (WebView/Chromium), tela cheia, "5K", profundidade, áudio espacial | **Já existe como o APK que você anexou** (veja abaixo). |
| 5 | SUPERPHONE X — VISION OMEGA | Painel flutuante sobre o Android inteiro, para o Moto E40 | **Este projeto** (código em `app/`). |

## O APK que você anexou (inspeção real)

- Pacote `br.nexus.vision`, versão 3.0.0, minSdk 26, targetSdk 34.
- Permissões: `INTERNET` e `MODIFY_AUDIO_SETTINGS`. Uma única tela (`MainActivity`), nenhum serviço.
- Assinado (v1, v2 e v3).
- Classes `Fx` e `Look`, uso de `WebView`, `Equalizer`, `BassBoost`, `Virtualizer`, `LoudnessEnhancer`, e um filtro SVG `feColorMatrix` injetado por JavaScript nas páginas.
- Interpretação (hipótese, não decompilei o código): é o navegador SUPREME BROWSER. Os efeitos de imagem valem para as páginas carregadas nele, e o áudio vale para o áudio do próprio app.

## O que o SUPERPHONE X faz de verdade (e onde está)

| Função | Como funciona | Código |
|--------|---------------|--------|
| Botão flutuante arrastável | Janela `TYPE_APPLICATION_OVERLAY`, encaixa na borda, posição salva | `orb/OrbService.kt`, `orb/OrbView.kt` |
| Painel expansível | Segunda janela sobreposta, rolável, fecha ao tocar fora | `orb/PanelController.kt` |
| Camada de cor + vinheta | Cor translúcida (teto 30%) não tocável sobre a tela | `vision/TintView.kt`, `core/Preset.kt` |
| Presets NEXUS LIME, CYBER CYAN, OMEGA VIOLET, TITAN GOLD, CINEMATIC | Cor e opacidade máxima de cada um | `core/Preset.kt` |
| Brilho | `Settings.System`, com guarda do valor original e botão de restaurar | `display/DisplayLab.kt` |
| Game Mode | Cronômetro, bateria, RAM, latência medida, histórico opcional | `game/`, `orb/PanelController.kt` |
| System/Performance/Network Lab | Cada métrica mostra fonte, hora e se é real ou indisponível | `lab/` |
| Perfis | Salvar, duplicar, renomear, excluir, exportar e importar com validação | `core/NexusStore.kt`, `core/Profile.kt` |
| Permission Center | Explica e mostra o estado de cada permissão | `perm/PermissionCenter.kt` |
| Segurança e recuperação | Desliga ao revogar permissão, log de eventos, botão de emergência | `orb/OrbService.kt`, `core/EventLog.kt` |

## O que NÃO é possível (e por quê)

- Melhorar a resolução do Moto E40 ou torná-lo 4K/8K: a tela física é fixa.
- Nitidez, HDR, super-resolução ou interpolação de quadros dentro de outros apps: exige acesso aos pixels deles, o que o Android só dá a sistema modificado ou root.
- Equalizador de áudio global: efeitos de áudio de outros apps não são acessíveis a um app comum.
- Aumentar FPS, potência da GPU ou reduzir ping: nenhum app comum faz isso.
- Remover anúncios de outros apps ou contornar DRM: fora do escopo.

Alterar resolução/densidade da tela é possível apenas por ADB (`wm size`/`wm density`), por sua conta e risco; o NEXUS não faz isso.
