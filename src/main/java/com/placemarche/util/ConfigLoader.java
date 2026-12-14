package com.placemarche.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lecture de la configuration depuis un fichier externe ou le classpath.
 */
public final class ConfigLoader {
    private static final Properties PROPERTIES = new Properties();

    static {
        charger();
    }

    private ConfigLoader() {}

    private static void charger() {
        Path externe = Path.of("config.properties");
        if (Files.exists(externe)) {
            try (InputStream in = new FileInputStream(externe.toFile())) {
                PROPERTIES.load(in);
                return;
            } catch (IOException ignored) {
            }
        }
        try (InputStream in = ConfigLoader.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (in != null) {
                PROPERTIES.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de charger config.properties", e);
        }
    }

    public static String get(String cle, String defaut) {
        return PROPERTIES.getProperty(cle, defaut);
    }

    public static int getInt(String cle, int defaut) {
        String valeur = PROPERTIES.getProperty(cle);
        if (valeur == null || valeur.isBlank()) {
            return defaut;
        }
        return Integer.parseInt(valeur.trim());
    }
}
