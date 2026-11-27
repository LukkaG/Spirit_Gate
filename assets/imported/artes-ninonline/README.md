# Biblioteca Artes-NinOnline

Cópia local dos 8.795 PNGs da pasta `Artes-NinOnline` fornecida pelo desenvolvedor em 26/11/2026. Os nomes e as subpastas foram preservados. O arquivo `import-manifest.json` registra tamanho, dimensões e SHA-256 de cada imagem, além dos arquivos incompatíveis com os limites do catálogo.

Abra `world-studio.cmd` na raiz do projeto e reindexe a biblioteca caso o editor já esteja aberto. Busque `artes-ninonline/tilesets` para terrenos e `artes-ninonline/PlaceableObjects` ou `artes-ninonline/objects` para objetos. Escolha a grade e o recorte conforme cada folha; a importação não presume tiles de 32 ou 64 pixels.

As demais pastas também podem ser encontradas pelo nome na biblioteca. Importar uma imagem não configura animação, equipamento ou colisão. Esses dados precisam ser definidos no editor ou no pipeline correspondente.

Quatro imagens excedem os limites de dimensão do catálogo e ficam preservadas em disco, com aviso no editor: `animations/393.png`, `characters/169.png`, `characters/170.png` e `characters/561.png`. As outras 8.791 imagens podem ser indexadas.

Os PNGs foram copiados sem redimensionamento, recorte ou alteração de transparência. Nenhum sprite ativo, mapa ou save existente foi substituído. A origem foi registrada pelo nome da pasta; ela não continha arquivo de licença. A importação local não estabelece permissão de redistribuição.

Para desfazer, remova somente esta pasta e reindexe o editor. Mapas que já façam referência a estas imagens precisarão delas para abrir e exportar sem avisos.

## Verificação local em 26/11/2026

Os 8.795 arquivos copiados coincidiram com a origem por SHA-256 e passaram pela verificação estrutural PNG do Pillow. O leitor real `AssetCatalog.scan` indexou 9.649 imagens no projeto, sendo 8.791 desta biblioteca, em aproximadamente 28 segundos. Emite quatro avisos de dimensão, correspondentes aos arquivos listados acima. A indexação inicial pode demorar e usa mais memória pelas miniaturas.

Comando de regressão: `mvn -o -Dmaven.repo.local=.maven-repository -f server/pom.xml -Dtest=AssetCatalogTest test`. Resultado: três testes aprovados, incluindo biblioteca acima do antigo limite de 4.096 imagens e preservação das validações existentes. O comando deve receber `-Dmaven.repo.local=.maven-repository` e `-Dtest=AssetCatalogTest` entre aspas no PowerShell.

`AssetCatalog.java` compilou com `javac -Xlint:all --release 17` sem avisos. A revisão do texto não encontrou ocorrências que exigissem correção. A inspeção visual no editor e o teste físico em outro computador permanecem pendentes. Esta importação não atualizou pacotes portáteis nem enviou arquivos ao GitHub.
