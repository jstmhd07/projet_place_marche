package com.placemarche.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formatage des montants (FCFA) et des dates (jj/mm/aaaa) conformément aux critères d'ergonomie.
 */
public final class FormatUtil {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private FormatUtil() {}

    public static String formaterMontant(BigDecimal montant) {
        if (montant == null) {
            return "0 FCFA";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        DecimalFormat df = new DecimalFormat("#,##0", symbols);
        return df.format(montant) + " FCFA";
    }

    public static String formaterDate(LocalDateTime date) {
        return date == null ? "-" : date.format(DATE_FORMAT);
    }
}
