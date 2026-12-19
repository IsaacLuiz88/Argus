package argus.core;

import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Procura no computador (fora do Eclipse) ferramentas de uma lista: programas abertos agora
// e programas instalados. Só o que está na lista é informado; o resto é ignorado.
// Não enxerga sites abertos no navegador.
public class ToolScanner {

	public static final String DEFAULT_WATCH = "ChatGPT,Claude,Copilot,Cursor,Windsurf,Ollama,LM Studio,Jan,GPT4All,"
			+ "Tabnine,AnyDesk,TeamViewer,RustDesk,Discord,WhatsApp,Telegram";

	// chave normalizada ("lmstudio") -> nome como aparece para o professor ("LM Studio")
	private final Map<String, String> watch = new LinkedHashMap<>();

	public ToolScanner(String commaSeparated) {
		for (String name : commaSeparated.split(",")) {
			if (!name.isBlank()) watch.put(normalize(name), name.trim());
		}
	}

	// Compara o nome inteiro (sem ".exe", espaços, "-" e "_"): "cursor" não pega "CursorService".
	private static String normalize(String name) {
		return name.trim().toLowerCase().replaceAll("\\.exe$", "").replaceAll("[ _-]", "");
	}

	public List<String> running() {
		List<String> found = new ArrayList<>();
		ProcessHandle.allProcesses().forEach(p -> p.info().command().ifPresent(command -> {
			Path file = Paths.get(command).getFileName();
			if (file != null) add(found, file.toString());
		}));
		return found;
	}

	// Pastas onde os programas costumam ser instalados no Windows (só o primeiro nível).
	public List<String> installed() {
		List<String> found = new ArrayList<>();
		String local = System.getenv("LOCALAPPDATA");
		String[] roots = { local, local == null ? null : local + "/Programs",
				System.getenv("ProgramFiles"), System.getenv("ProgramFiles(x86)") };
		for (String root : roots) {
			if (root == null) continue;
			try (DirectoryStream<Path> folders = Files.newDirectoryStream(Paths.get(root), Files::isDirectory)) {
				for (Path folder : folders) add(found, folder.getFileName().toString());
			} catch (Exception e) {
				// pasta inexistente ou sem permissão: segue para a próxima
			}
		}
		return found;
	}

	private void add(List<String> found, String candidate) {
		String name = watch.get(normalize(candidate));
		if (name != null && !found.contains(name)) found.add(name);
	}
}
