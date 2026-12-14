package br.com.anderson.organizador;

import java.io.Console;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        int codigo = executar(args);
        if (codigo != 0) {
            System.exit(codigo);
        }
    }

    private static int executar(String[] args) {
        if (args.length == 1 && args[0].equals("--ajuda")) {
            exibirUso();
            return 0;
        }
        if (args.length > 2 || (args.length == 2 && !args[1].equals("--vigiar"))) {
            exibirUso();
            return 2;
        }

        String entrada;
        boolean vigiar;
        if (args.length == 0) {
            Console console = System.console();
            Scanner teclado = console == null ? new Scanner(System.in) : new Scanner(console.reader());
            System.out.print("Caminho da pasta: ");
            entrada = teclado.hasNextLine() ? teclado.nextLine().strip() : "";
            if (entrada.length() >= 2 && entrada.startsWith("\"") && entrada.endsWith("\"")) {
                entrada = entrada.substring(1, entrada.length() - 1);
            }
            System.out.print("Pressione Enter para organizar uma vez ou digite V para vigiar: ");
            String modo = teclado.hasNextLine() ? teclado.nextLine().strip() : "";
            if (!modo.isEmpty() && !modo.equalsIgnoreCase("v")) {
                return erro("Modo inválido. Use Enter ou V.", 2);
            }
            vigiar = modo.equalsIgnoreCase("v");
        } else {
            entrada = args[0];
            vigiar = args.length == 2;
        }

        if (entrada.isBlank()) {
            return erro("Informe o caminho da pasta.", 2);
        }
        try {
            Path pasta = Path.of(entrada).toRealPath();
            if (!Files.isDirectory(pasta)) {
                return erro("O caminho precisa apontar para uma pasta.", 2);
            }
            Organizador organizador = new Organizador(pasta);
            if (vigiar) {
                organizador.vigiar();
            } else {
                return organizador.organizarTudo() ? 0 : 1;
            }
        } catch (InvalidPathException e) {
            return erro("Caminho inválido. " + e.getReason(), 2);
        } catch (IOException e) {
            return erro("Falha ao acessar a pasta ou ler seu conteúdo. " + e.getMessage(), 1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return 0;
    }

    private static int erro(String mensagem, int codigo) {
        System.err.println(mensagem);
        return codigo;
    }

    private static void exibirUso() {
        System.out.println("Uso: Main [\"caminho da pasta\" [--vigiar]]");
        System.out.println("Sem argumentos, o programa pede o caminho e o modo.");
    }
}
