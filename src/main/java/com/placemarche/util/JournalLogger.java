package com.placemarche.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/**
 * Journalisation des alertes (seuils de stock EF-15 et notifications hors périmètre e-mail/SMS).
 */
public final class JournalLogger {
    private static final Path FICHIER_JOURNAL = Path.of("placemarche.log");

    private JournalLogger() {}

    public static synchronized void journaliser(String niveau, String message) {
        String ligne = LocalDateTime.now() + " [" + niveau + "] " + message + System.lineSeparator();
        try {
            Files.writeString(FICHIER_JOURNAL, ligne,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }
}
