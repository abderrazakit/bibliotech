package com.bibliotech.security;

import javax.security.auth.login.Configuration;
import java.net.URL;

/** Charge jaas.conf (depuis le classpath) et vérifie qu'il contient nos deux scénarios. */
public final class JaasConfig {

    public static final String PROPRIETE = "java.security.auth.login.config";
    public static final String LOGIN = "BiblioTechLogin";
    public static final String TOKEN = "BiblioTechToken";

    private JaasConfig() {}

    /** Charge la configuration JAAS ; renvoie l'emplacement du fichier chargé. */
    public static synchronized String charger() {
        URL url = JaasConfig.class.getResource("/jaas.conf");
        if (url == null) {
            throw new IllegalStateException("jaas.conf introuvable dans le classpath");
        }
        System.setProperty(PROPRIETE, url.toExternalForm());
        Configuration.setConfiguration(null);              // force Java à relire le fichier

        Configuration conf = Configuration.getConfiguration();
        if (conf.getAppConfigurationEntry(LOGIN) == null || conf.getAppConfigurationEntry(TOKEN) == null) {
            throw new IllegalStateException("jaas.conf ne contient pas " + LOGIN + " et " + TOKEN);
        }
        return url.toExternalForm();
    }
}