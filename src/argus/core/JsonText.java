package argus.core;

// Escape de texto para os JSON montados à mão (sem bibliotecas externas).
// Sem isto, aspas ou barra invertida num nome geram JSON inválido e o servidor recusa o envio.
public final class JsonText {

	private JsonText() {}

	public static String escape(String value) {
		if (value == null) return "";
		StringBuilder out = new StringBuilder(value.length());
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c == '"' || c == '\\') {
				out.append('\\').append(c);
			} else if (c < 0x20) {
				out.append(String.format("\\u%04x", (int) c));
			} else {
				out.append(c);
			}
		}
		return out.toString();
	}
}
