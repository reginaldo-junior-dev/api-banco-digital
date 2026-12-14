package br.com.nexobank.api.shared.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Moeda {

	private static final DecimalFormatSymbols SIMBOLOS = DecimalFormatSymbols.getInstance(Locale.of("pt", "BR"));

	private Moeda() {
	}

	/** Ex.: 50000.00 → "R$ 50.000,00". */
	public static String formatar(BigDecimal valor) {
		return "R$ " + new DecimalFormat("#,##0.00", SIMBOLOS).format(valor);
	}

}
