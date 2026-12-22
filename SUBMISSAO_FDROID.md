# Checklist e rascunho de submissão ao F-Droid
**Situação:** pacote de código-fonte preparado para revisão. Repositório público: https://github.com/marcoalexandreti/agrocampo. A solicitação ao F-Droid ainda não foi submetida.

## Etapa 1 — publicar o código
1. Criar um repositório público no GitHub com o nome AgroCampo.
2. Extrair este ZIP e enviar o conteúdo da pasta AgroCampo, inclusive LICENSE, NOTICE, fastlane, app, mapas e .github.
3. Executar o workflow Build Android ou compilar localmente. Revisar os resultados e instalar/testar o APK de debug, incluindo permissões e GPS real, mapa interativo, MBTiles, importação/exportação, cores/legibilidade e Esri opcional.
4. Corrigir eventuais falhas e identificar o commit confirmado com a tag `v3.2`. Publicar somente os arquivos que pertencem a este projeto; nunca chaves privadas, tokens, backups de propriedades ou imagens particulares.
5. Capturar pelo menos duas imagens reais da interface Android, sem dados pessoais, e adicionar em `fastlane/metadata/android/pt-BR/images/phoneScreenshots/` (PNG); repetir em en-US se adequado. O ícone e os textos já estão preparados.

## Etapa 2 — solicitar inclusão
Guia: https://f-droid.org/pt_BR/docs/Submitting_to_F-Droid_Quick_Start_Guide/
Política: https://f-droid.org/pt_BR/docs/Inclusion_Policy/
Solicitações: https://gitlab.com/fdroid/rfp/-/issues
Alternativa: merge request à base de metadados https://gitlab.com/fdroid/fdroiddata.
A decisão de inclusão, eventuais alterações exigidas e o prazo são dos mantenedores.

### Rascunho da solicitação (em inglês)
**App name:** AgroCampo

**Package:** br.com.agrocampo.offline

**Source code:** https://github.com/marcoalexandreti/agrocampo

**License:** Apache-2.0 (original code); bundled public administrative database under ODbL-1.0 with attribution.

**Description:** Offline-first agricultural field area and perimeter measurement with GPS, map drawing, import/export, seed calculations, local projects and raster MBTiles support. The developer authorizes open-source distribution. There are no ads or analytics. Esri online imagery is optional, opt-in, and uses the user's own authorized key; the application remains useful without the external service. No private sample farm or imagery is bundled.

**Build:** Gradle Android application (AGP 8.7.3, Gradle 8.9, JDK 17, SDK 35). A verified release tag must be created after successful testing.

**Potential Anti-Feature:** NonFreeNet, for the optional Esri World Imagery service; final determination by the F-Droid reviewers.

### Metadados F-Droid — modelo não submetido
Depois de confirmar a URL pública e a tag, adaptar o seguinte YAML na pasta metadata/ do repositório fdroiddata. Validar com as ferramentas oficiais fdroidserver. Não usar o marcador de URL como valor real.

```yaml
Categories:
  - Navigation
License: Apache-2.0
SourceCode: https://github.com/marcoalexandreti/agrocampo
IssueTracker: https://github.com/marcoalexandreti/agrocampo/issues
RepoType: git
Repo: https://github.com/marcoalexandreti/agrocampo.git
AntiFeatures:
  NonFreeNet:
    en-US: Optional Esri World Imagery requires a user-supplied key; offline functions remain available.
Builds:
  - versionName: '3.2'
    versionCode: 5
    commit: v3.2
    subdir: app
    gradle:
      - yes
AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: '3.2'
CurrentVersionCode: 5
```

O serviço Esri é opcional, mas poderá receber marcação NonFreeNet. Se os mantenedores solicitarem versão exclusivamente offline, preparar uma variante sem Esri e sem permissão INTERNET. Não confundir a assinatura de debug ou de um APK anterior com a assinatura oferecida pelo F-Droid.
