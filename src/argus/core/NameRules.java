package argus.core;

import java.util.regex.Pattern;

// Nome de aluno e de prova: letras (com acento), números, espaço e . ' _ - (até 80 caracteres).
public final class NameRules {

	private static final Pattern VALID = Pattern.compile("[\\p{L}\\p{M}\\p{N} .'_-]{1,80}");

	public static final String MESSAGE = "Use apenas letras, números, espaço e . ' _ - (até 80 caracteres).";

	private NameRules() {}

	public static boolean isValid(String value) {
		return value != null && VALID.matcher(value.trim()).matches();
	}
}
