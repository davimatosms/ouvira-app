package app.ouvira.api.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Valida a sintaxe dos application*.yml de produção. Os testes de contexto usam o
 * application.yml de src/test/resources (que sobrepõe o principal no classpath), então um
 * erro de YAML no arquivo principal só apareceria na subida do container. Aqui os arquivos
 * são lidos direto de src/main/resources, sem contexto do Spring.
 */
class YamlSintaxeTest {

    private static final Path RECURSOS = Path.of("src", "main", "resources");

    @Test
    void arquivosYamlPrincipaisSaoValidos() throws IOException {
        List<Path> arquivos;
        try (Stream<Path> s = Files.list(RECURSOS)) {
            arquivos = s.filter(p -> p.getFileName().toString().matches("application.*\\.ya?ml"))
                    .sorted()
                    .toList();
        }
        assertFalse(arquivos.isEmpty(), "Nenhum application*.yml encontrado em " + RECURSOS.toAbsolutePath());

        List<String> erros = new ArrayList<>();
        for (Path arquivo : arquivos) {
            LoaderOptions opcoes = new LoaderOptions();
            opcoes.setAllowDuplicateKeys(false); // chave repetida também quebra a configuração
            try (Reader leitor = Files.newBufferedReader(arquivo, StandardCharsets.UTF_8)) {
                for (Object ignorado : new Yaml(new SafeConstructor(opcoes)).loadAll(leitor)) {
                    // só precisa percorrer os documentos
                }
            } catch (Exception e) {
                erros.add(arquivo.getFileName() + ": " + e.getMessage());
            }
        }
        assertTrue(erros.isEmpty(), "YAML inválido em src/main/resources:\n" + String.join("\n---\n", erros));
    }
}
