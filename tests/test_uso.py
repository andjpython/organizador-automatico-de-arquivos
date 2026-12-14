import os
from pathlib import Path
import subprocess
import tempfile
import time
import unittest


PROJETO = Path(__file__).resolve().parents[1]


class TesteDeUso(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        compilacao = tempfile.TemporaryDirectory()
        cls.addClassCleanup(compilacao.cleanup)
        fontes = sorted((PROJETO / "src").rglob("*.java"))
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", compilacao.name, *fontes], check=True)
        cls.comando = ["java", "-Dstdin.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
                        "-Dstderr.encoding=UTF-8", "-cp", compilacao.name,
                        "br.com.anderson.organizador.Main"]

    def setUp(self):
        temporaria = tempfile.TemporaryDirectory()
        self.addCleanup(temporaria.cleanup)
        self.pasta = Path(temporaria.name) / "Pasta de organização"
        self.pasta.mkdir()

    def criar(self, nome, conteudo=b"amostra"):
        arquivo = self.pasta / nome
        arquivo.parent.mkdir(parents=True, exist_ok=True)
        arquivo.write_bytes(conteudo)
        return arquivo

    def executar(self, *args, entrada=None):
        return subprocess.run([*self.comando, *args], input=entrada, capture_output=True,
                              encoding="utf-8", timeout=10)

    def test_menu_interativo_e_todas_as_categorias(self):
        arquivos = {
            "foto.JPG": "Imagens", "relatório.pdf": "PDFs", "dados.csv": "Planilhas",
            "backup.zip": "Compactados", "notas.txt": "Documentos", "trilha.mp3": "Áudios",
            "aula.mp4": "Vídeos", "LEIAME": "Outros", "exemplo.xyz": "Outros",
        }
        for nome in arquivos:
            self.criar(nome, nome.encode())
        preservados = [self.criar(nome) for nome in
                       ("download.crdownload", "rascunho.tmp", "upload.part", "Outra/sub.pdf")]
        resultado = self.executar(entrada=f'"{self.pasta}"\n\n')
        self.assertEqual(resultado.returncode, 0, resultado.stderr)
        self.assertIn("Arquivos movidos: 9. Falhas: 0.", resultado.stdout)
        for nome, categoria in arquivos.items():
            self.assertFalse((self.pasta / nome).exists())
            self.assertEqual((self.pasta / categoria / nome).read_bytes(), nome.encode())
        for arquivo in preservados:
            self.assertEqual(arquivo.read_bytes(), b"amostra")

    def test_duplicados_e_segunda_execucao(self):
        original = self.criar("PDFs/relatorio.pdf", b"original")
        anterior = self.criar("PDFs/relatorio (1).pdf", b"anterior")
        self.criar("relatorio.pdf", b"novo")
        primeira = self.executar(self.pasta)
        self.assertEqual(primeira.returncode, 0, primeira.stderr)
        self.assertEqual(original.read_bytes(), b"original")
        self.assertEqual(anterior.read_bytes(), b"anterior")
        self.assertEqual((self.pasta / "PDFs/relatorio (2).pdf").read_bytes(), b"novo")
        segunda = self.executar(self.pasta)
        self.assertEqual(segunda.returncode, 0, segunda.stderr)
        self.assertIn("Arquivos movidos: 0. Falhas: 0.", segunda.stdout)

    def test_caminhos_invalidos_e_ajuda(self):
        arquivo = self.criar("arquivo.txt")
        for caminho in (arquivo, self.pasta / "inexistente"):
            with self.subTest(caminho=caminho):
                resultado = self.executar(caminho)
                self.assertNotEqual(resultado.returncode, 0)
                self.assertTrue(resultado.stderr)
        self.assertEqual(self.executar(self.pasta, "--incorreto").returncode, 2)
        self.assertIn("--vigiar", self.executar("--ajuda").stdout)
        self.assertEqual(arquivo.read_bytes(), b"amostra")

    @unittest.skipUnless(os.name == "nt", "O cenário usa a trava de arquivo do Windows.")
    def test_arquivo_em_uso_e_processamento_dos_demais(self):
        pdf = self.criar("relatorio.pdf", b"preservado")
        self.criar("foto.png")
        with pdf.open("rb"):
            resultado = self.executar(self.pasta)
        self.assertEqual(resultado.returncode, 1)
        self.assertIn("Falha ao organizar relatorio.pdf", resultado.stderr)
        self.assertIn("Falhas: 1.", resultado.stdout)
        self.assertEqual(pdf.read_bytes(), b"preservado")
        self.assertTrue((self.pasta / "Imagens/foto.png").is_file())
        self.assertEqual(self.executar(self.pasta).returncode, 0)
        self.assertEqual((self.pasta / "PDFs/relatorio.pdf").read_bytes(), b"preservado")

    def aguardar_arquivo(self, nome):
        caminho = self.pasta / nome
        limite = time.monotonic() + 12
        while not caminho.is_file() and time.monotonic() < limite:
            time.sleep(0.1)
        self.assertTrue(caminho.is_file(), f"Arquivo não localizado: {caminho}")
        return caminho

    def test_monitoramento_de_arquivos_existentes_novos_e_download_finalizado(self):
        self.criar("inicial.txt")
        temporario = self.criar("download.crdownload", b"finalizado")
        with subprocess.Popen([*self.comando, self.pasta, "--vigiar"],
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                              encoding="utf-8") as processo:
            try:
                self.aguardar_arquivo("Documentos/inicial.txt")
                self.assertTrue(temporario.is_file())
                temporario.rename(self.pasta / "download.pdf")
                self.criar("nova.png")
                self.assertEqual(self.aguardar_arquivo("PDFs/download.pdf").read_bytes(), b"finalizado")
                self.aguardar_arquivo("Imagens/nova.png")
            finally:
                processo.terminate()
                saida, _ = processo.communicate(timeout=5)
            self.assertIn("Vigiando", saida)


if __name__ == "__main__":
    unittest.main(verbosity=2)
