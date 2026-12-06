# NEXUS SUPERPHONE X — VISION OMEGA

Aplicativo Android nativo (Kotlin, sem bibliotecas externas) com botão flutuante e painel sobre os outros apps. Alvo principal: Motorola Moto E40. minSdk 26, targetSdk 34.

## Estado honesto (leia primeiro)

| Item | Estado |
|------|--------|
| Lógica pura (perfis, validação, presets, formatação) | **Testada**: 12 testes JUnit executados e aprovados (com um substituto de teste para `org.json`) |
| Código Android (serviço, janelas, painel, telas) | **Escrito, NÃO compilado e NÃO testado em aparelho**. O ambiente onde foi gerado não tem Android SDK |
| Build do APK | **Não executado**. O workflow do GitHub Actions faz isso (abaixo) |
| Versões Gradle 8.7 / AGP 8.5.2 / Kotlin 1.9.24 / SDK 34 | Combinação conhecida, **não verificada** neste ambiente |

Se o build acusar erro de compilação, o log do Actions mostra a linha exata; é o próximo passo natural.

## Gerar o APK pelo celular (sem computador)

1. Crie um repositório no GitHub (pode ser privado) e envie o conteúdo desta pasta (no site: *Add file → Upload files*, arrastando tudo, incluindo a pasta `.github`).
2. Abra a aba **Actions → Build NEXUS SUPERPHONE X → Run workflow**.
3. Ao terminar, baixe o artefato **NexusSuperphoneX-debug-apk** (um ZIP com `app-debug.apk`).
4. Instale o APK (permita "instalar apps desconhecidos" para o navegador/gerenciador de arquivos).

No computador: `./gradlew testDebugUnitTest assembleDebug` e o APK fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Primeiro uso

1. Abra o NEXUS e toque em **ATIVAR PAINEL FLUTUANTE**.
2. Conceda **Exibir sobre outros apps** (e Notificações, se o Android pedir).
3. O botão **N** aparece. Toque para abrir o painel, arraste para mover, **segure para desligar os efeitos na hora**.
4. O brilho só funciona se você conceder "Modificar configurações do sistema" (opcional).
5. Para encerrar: botão ✕ no painel, "Encerrar" na notificação ou o botão na tela principal.

Se o Android matar o serviço do painel em segundo plano (comum em alguns celulares), exclua o NEXUS da otimização de bateria nas configurações do aparelho.

## Arquitetura

```
br.nexus.superphone
├── MainActivity.kt         tela principal (ativação, permissões, perfis, diagnóstico, matriz A–D)
├── core/                   NEXUS CORE, PROFILE ENGINE, SAFETY ENGINE
│   ├── NexusStore.kt       preferências, perfis, histórico (SharedPreferences)
│   ├── Profile.kt          Profile + ProfileValidator (lista de campos permitidos)
│   ├── Preset.kt           presets e teto de opacidade
│   ├── EventLog.kt         log de eventos em memória + guard()
│   └── Fmt.kt              formatação e mediana (puro)
├── orb/                    NEXUS ORB
│   ├── OrbService.kt       serviço em primeiro plano, janelas, camada de cor, vigia da permissão
│   ├── OrbView.kt          botão N
│   └── PanelController.kt  painel (Vision, Display, Game, atalhos)
├── vision/TintView.kt      VISION CONTROL
├── display/DisplayLab.kt   DISPLAY LAB (brilho, atalhos)
├── lab/                    SYSTEM LAB, PERFORMANCE LAB, NETWORK LAB
├── game/GameSession.kt     GAME MODE
├── perm/PermissionCenter.kt
└── ui/Ui.kt                identidade visual
```

## Classificação das capacidades

- **A. Sem root, sem permissão especial**: perfis, diagnóstico (RAM, armazenamento, bateria, conexão), latência TCP medida, atalhos, histórico local.
- **B. Permissão especial + consentimento**: botão flutuante e painel, camada de cor/vinheta, brilho, serviço em primeiro plano.
- **C. Root / API privilegiada (não implementado)**: nitidez global, super-resolução, HDR universal, equalizador global, mudar resolução/densidade, temperatura da GPU.
- **D. Impossível ou não garantido**: tela 4K/8K, mais potência de GPU, garantir FPS, interpolação de quadros, reduzir ping, mexer em jogos de terceiros ou antitrapaça.

## Segurança e privacidade

- Nenhuma captura de tela, áudio, notificações ou conteúdo de outros apps. Nenhum serviço de acessibilidade.
- Nenhum dado sai do aparelho; a única conexão é a medição de latência (TCP para 1.1.1.1:443), iniciada por você.
- Perfis importados só podem alterar preset, intensidade, vinheta e botão; campo desconhecido ou valor fora da faixa é recusado.
- A camada de cor tem teto de 30% de opacidade e não é tocável.
- Nenhuma chave ou senha no repositório. Release assinada: defina as variáveis `NEXUS_KEYSTORE_FILE`, `NEXUS_KEYSTORE_PASSWORD`, `NEXUS_KEY_ALIAS` e `NEXUS_KEY_PASSWORD` no ambiente de build e rode `./gradlew assembleRelease`.
- A permissão de serviço em primeiro plano do tipo `specialUse` serve para instalação direta. A Google Play exigiria uma declaração própria.

## Testes

Executados: `ProfileValidatorTest` (7) e `PresetAndFmtTest` (5), na JVM.
Propostos e ainda não existentes: testes instrumentados do serviço (revogação de permissão, rotação, pouca memória), medição de bateria e fluidez em hardware real.

## Documentos

`docs/ESPELHO_DO_PROJETO.md` reúne o histórico dos cinco documentos, a inspeção do APK anexo e o que é e não é possível.
