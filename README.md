# Organizador automático de arquivos

Aplicativo de terminal em Java 21 que move os arquivos da pasta escolhida para subpastas por extensão. As categorias são Imagens, PDFs, Planilhas, Compactados, Documentos, Áudios, Vídeos e Outros.

## Executar no Windows

Abra o terminal PowerShell na pasta `organizador`. Compile e inicie o menu interativo.

```powershell
javac -encoding UTF-8 -d bin src/br/com/anderson/organizador/*.java
java -cp bin br.com.anderson.organizador.Main
```

Informe o caminho de uma pasta existente. Pressione Enter para organizar uma vez ou digite `V` para manter o monitoramento ativo. Para encerrar o monitoramento, pressione Ctrl+C.

Você também pode passar os argumentos diretamente.

```powershell
java -cp bin br.com.anderson.organizador.Main "D:\Minha pasta"
java -cp bin br.com.anderson.organizador.Main "D:\Minha pasta" --vigiar
```

O programa move arquivos diretamente da pasta selecionada e preserva o conteúdo das subpastas. Se o destino já contiver um arquivo com o mesmo nome, o novo recebe um sufixo, como `relatorio (1).pdf`. Arquivos com extensões temporárias conhecidas, como `.crdownload`, `.part` e `.tmp`, são ignorados.

No monitoramento, o programa verifica a pasta a cada dois segundos. Só tenta mover um arquivo quando duas leituras consecutivas registram o mesmo tamanho e data de modificação. Uma cópia pausada por tempo suficiente pode parecer estável. O modo de execução única é imediato, então use-o quando as cópias em andamento já tiverem terminado.

## Testes de aceitação

Com Java 21 e Python 3 instalados, execute os testes abaixo na pasta `organizador`. Eles compilam o projeto e usam pastas temporárias com arquivos de teste.

```powershell
python tests/test_uso.py
```
