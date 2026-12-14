package br.com.anderson.organizador;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public class Organizador {

    private static final Set<String> TEMPORARIOS = Set.of("crdownload", "tmp", "part", "partial", "download");
    private final Path pasta;

    private record Estado(long tamanho, FileTime modificacao, Object identidade) {}

    public Organizador(Path pasta) {
        this.pasta = pasta;
    }

    public boolean organizarTudo() throws IOException {
        int movidos = 0;
        int falhas = 0;
        for (Path item : listarItens()) {
            try {
                if (lerEstado(item) != null) {
                    mover(item);
                    movidos++;
                }
            } catch (IOException e) {
                if (!Files.notExists(item, LinkOption.NOFOLLOW_LINKS)) {
                    informarFalha(item, e);
                    falhas++;
                }
            }
        }
        System.out.printf("Concluído. Arquivos movidos: %d. Falhas: %d.%n", movidos, falhas);
        return falhas == 0;
    }

    public void vigiar() throws IOException, InterruptedException {
        System.out.println("Vigiando " + pasta + ". Pressione Ctrl+C para sair.");
        Map<Path, Estado> anterior = Map.of();
        Map<Path, String> falhas = new HashMap<>();
        while (true) {
            Map<Path, Estado> atual = new HashMap<>();
            List<Path> itens = listarItens();
            falhas.keySet().retainAll(itens);
            for (Path item : itens) {
                try {
                    Estado estado = lerEstado(item);
                    if (estado == null) {
                        falhas.remove(item);
                        continue;
                    }
                    atual.put(item, estado);
                    if (estado.equals(anterior.get(item))) {
                        mover(item);
                        atual.remove(item);
                        falhas.remove(item);
                    }
                } catch (IOException e) {
                    String erro = e.toString();
                    if (!Files.notExists(item, LinkOption.NOFOLLOW_LINKS)
                            && !erro.equals(falhas.put(item, erro))) {
                        informarFalha(item, e);
                    }
                }
            }
            anterior = atual;
            Thread.sleep(2000);
        }
    }

    private List<Path> listarItens() throws IOException {
        try (Stream<Path> itens = Files.list(pasta)) {
            return itens.toList();
        } catch (java.io.UncheckedIOException e) {
            throw e.getCause();
        }
    }

    private Estado lerEstado(Path item) throws IOException {
        if (TEMPORARIOS.contains(extrairExtensao(item.getFileName().toString()))) {
            return null;
        }
        BasicFileAttributes dados = Files.readAttributes(
                item, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        return dados.isRegularFile() ? new Estado(dados.size(), dados.lastModifiedTime(), dados.fileKey()) : null;
    }

    private void mover(Path arquivo) throws IOException {
        String nome = arquivo.getFileName().toString();
        Path pastaDestino = pasta.resolve(pastaPara(extrairExtensao(nome)));
        Files.createDirectories(pastaDestino);
        if (!Files.isDirectory(pastaDestino, LinkOption.NOFOLLOW_LINKS)
                || !pastaDestino.toRealPath().equals(pastaDestino)) {
            throw new IOException("A pasta de destino aponta para outro local: " + pastaDestino);
        }
        int ponto = nome.lastIndexOf('.');
        String base = ponto > 0 ? nome.substring(0, ponto) : nome;
        String sufixo = ponto > 0 ? nome.substring(ponto) : "";
        for (int contador = 0; ; contador++) {
            String candidato = contador == 0 ? nome : base + " (" + contador + ")" + sufixo;
            Path destino = pastaDestino.resolve(candidato);
            try {
                Files.move(arquivo, destino);
                System.out.println(nome + " -> " + pasta.relativize(destino));
                return;
            } catch (FileAlreadyExistsException e) {
                // Tenta o próximo sufixo e preserva o arquivo existente.
            }
        }
    }

    private static void informarFalha(Path item, IOException e) {
        System.err.println("Falha ao organizar " + item.getFileName() + " (" + e.getMessage() + ").");
    }

    static String extrairExtensao(String nomeArquivo) {
        int posicaoDoPonto = nomeArquivo.lastIndexOf('.');
        if (posicaoDoPonto <= 0) {
            return "";
        }
        return nomeArquivo.substring(posicaoDoPonto + 1).toLowerCase(Locale.ROOT);
    }

    static String pastaPara(String extensao) {
        return switch (extensao) {
            case "jpg", "jpeg", "png", "gif" -> "Imagens";
            case "pdf" -> "PDFs";
            case "xlsx", "xls", "csv" -> "Planilhas";
            case "zip", "rar", "7z" -> "Compactados";
            case "txt", "docx" -> "Documentos";
            case "mp3", "wav", "flac", "m4a", "ogg" -> "Áudios";
            case "mp4", "mkv", "avi", "mov", "webm" -> "Vídeos";
            default -> "Outros";
        };
    }

}
