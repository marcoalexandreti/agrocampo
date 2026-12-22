# AgroCampo — edição de código aberto (3.2)

Aplicativo Android de medição e planejamento agrícola, com interface em português do Brasil. Funciona localmente com GPS e arquivos de mapas. Não depende de bibliotecas proprietárias externas.

## Funções
- Área horizontal e perímetro por GPS, coordenadas ou desenho no mapa; edição de até 1.500 vértices por talhão.
- Mapa interativo ampliável na tela Área / GPS e na aba Mapa / Plantio; controles não sobrepostos.
- Importação KML, GPX, GeoJSON, CSV, imagens georreferenciadas PNG/JPEG, pacote de satélite JSON e MBTiles raster (PNG/JPEG/WebP, até 1 GB).
- Limites administrativos públicos do Brasil incorporados (Overture Maps / ODbL).
- 116 opções de culturas; fórmulas de dose, populações, espaçamento e taxa comercial; estimativa de sementes, embalagens e custos.
- Apoio à medição de cobertura por deslocamento em operação agrícola, sem detectar fluxo real de sementes.
- Projetos locais, exportações, backups e restauração. GPS apenas em primeiro plano.

## Como compilar
Pré-requisitos: JDK 17, Android SDK Platform 35 e Gradle 8.9. O Android Gradle Plugin é fixado em 8.7.3. A primeira compilação requer rede para resolver as dependências da ferramenta.

```sh
gradle --no-daemon :app:assembleDebug
```

APK de teste: `app/build/outputs/apk/debug/app-debug.apk`. O projeto não inclui chave privada, APK precompilado ou Gradle Wrapper binário. Também pode ser aberto no Android Studio. A configuração CI em `.github/workflows/android.yml` compila um APK de teste e executa os testes de lógica. A [compilação da edição 3.2 no GitHub Actions](https://github.com/marcoalexandreti/agrocampo/actions/runs/51148626221) foi concluída com sucesso no commit `0010c9407a229abcd9ebd32ee777af4903ed4886`. Para o F-Droid, a compilação e assinatura de distribuição seguem o processo do repositório.

## Como utilizar
O primeiro projeto agora começa vazio. Ative o GPS com precisão em primeiro plano ou importe coordenadas. Use o botão Enquadrar para centralizar o talhão e Ampliar mapa para aumentar a janela. Defina os vértices, confirme o contorno e use Usar área no cálculo.

Importe as próprias imagens licenciadas, se quiser fundo de satélite offline. Para MBTiles, selecione um arquivo raster em Mapa / Plantio → Camadas offline; execute Enquadrar pacote. O conversor de GeoTIFF pode ser executado no computador com Python 3.9+ e GDAL:
```sh
python ferramentas/preparar_satelite.py entrada.tif imagem_agrocampo.json --credito "Fonte e licença"
```

O modo **Esri online é opcional**, sem SDK proprietário e não necessário ao funcionamento do aplicativo. Requer internet e uma chave própria autorizada. O serviço recebe solicitações de azulejos visíveis (localização da região exibida), IP e chave; o aplicativo não exporta nem armazena permanentemente os azulejos Esri. Consulte [PRIVACIDADE.md](PRIVACIDADE.md).

## Testes
```sh
node tests/test.js
node tests/test-map.js
node tests/test-hybrid.js
python3 tests/test-public.py
```
Teste de interface opcional: depois de instalar o Playwright e Chromium, execute `node tests/browser.js` (ou informe `CHROMIUM_PATH`). Os testes usam coordenadas sintéticas.
Os testes de lógica, estrutura, compilação Android e análise estática (lintDebug) passaram no GitHub Actions. O teste visual e a instalação em dispositivo físico, incluindo GPS e mapas reais, ainda precisam ser realizados.

## Licenças
O código original e o ícone criado para este projeto são disponibilizados sob [Apache-2.0](LICENSE). Dados de limites administrativos são separados e permanecem sujeitos à [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/), com créditos em [FONTES_MAPAS.txt](FONTES_MAPAS.txt). Não há imagem nem geometria de propriedade particular distribuída de fábrica.

## Limites técnicos
Área horizontal aproximada, não área de superfície de encosta; não constitui levantamento cadastral/georreferenciamento oficial. Não calcula polígonos com buracos ou múltiplos talhões em um único contorno. A qualidade depende do GPS, da ordem dos vértices e dos dados fornecidos. As estimativas agronômicas precisam de validação técnica. Os limites cartográficos são referência visual, não limites oficiais do IBGE.

## Publicação
Versão: 3.2, código 5. Application ID: `br.com.agrocampo.offline`. Consulte [SUBMISSAO_FDROID.md](SUBMISSAO_FDROID.md) para validar e enviar ao F-Droid. A listagem ainda não foi submetida nem aprovada. O uso opcional do Esri poderá receber a indicação de serviço de rede não livre, a depender da análise dos mantenedores. A assinatura de distribuição deve ser preservada; faça backup se migrar de um APK assinado por certificado diferente.
